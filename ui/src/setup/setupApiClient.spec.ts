import { axiosInstance } from "@halo-dev/api-client";
import { AxiosError } from "axios";
import { beforeEach, describe, expect, it, vi } from "vite-plus/test";
import { setupApiClient } from "./setupApiClient";

const mocks = vi.hoisted(() => ({
  waitForLanguageReady: vi.fn(),
  translate: vi.fn((key: string) => `translated:${key}`),
  toastError: vi.fn(),
  dialogWarning: vi.fn(),
}));

vi.mock("@/locales", () => ({
  i18n: {
    global: {
      t: mocks.translate,
    },
  },
  waitForLanguageReady: mocks.waitForLanguageReady,
}));

vi.mock("@halo-dev/components", () => ({
  Toast: {
    error: mocks.toastError,
  },
  Dialog: {
    warning: mocks.dialogWarning,
  },
}));

vi.mock("@/composables/use-sudo-confirm", () => ({
  isSudoRequiredError: () => false,
  markSudoRetried: (config: unknown) => config,
  requestSudoConfirm: vi.fn(),
  wasSudoRetried: () => false,
}));

vi.mock("@/utils/modal", () => ({
  createHTMLContentModal: vi.fn(),
}));

function deferred() {
  let resolve!: () => void;
  const promise = new Promise<void>((resolvePromise) => {
    resolve = resolvePromise;
  });
  return { promise, resolve };
}

describe("setupApiClient error messages", () => {
  beforeEach(() => {
    vi.clearAllMocks();
  });

  it("waits for language before showing a translated network error", async () => {
    const language = deferred();
    mocks.waitForLanguageReady.mockReturnValue(language.promise);
    setupApiClient();

    const request = axiosInstance
      .get("/probe", {
        adapter: () => Promise.reject(new AxiosError("Network Error")),
      })
      .catch((error) => error);

    await vi.waitFor(() =>
      expect(mocks.waitForLanguageReady).toHaveBeenCalledOnce()
    );
    expect(mocks.toastError).not.toHaveBeenCalled();

    language.resolve();
    await expect(request).resolves.toBeInstanceOf(AxiosError);
    expect(mocks.toastError).toHaveBeenCalledWith(
      "translated:core.common.toast.network_error"
    );
  });
});
