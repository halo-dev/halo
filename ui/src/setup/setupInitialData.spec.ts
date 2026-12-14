import { beforeEach, describe, expect, it, vi } from "vite-plus/test";
import { setupInitialData } from "./setupInitialData";

const mocks = vi.hoisted(() => ({
  setLanguage: vi.fn(),
  waitForLanguageReady: vi.fn(),
  currentUserStore: {
    fetchCurrentUser: vi.fn(),
  },
  globalInfoStore: {
    fetchGlobalInfo: vi.fn(),
  },
}));

vi.mock("@/locales", () => ({
  setLanguage: mocks.setLanguage,
  waitForLanguageReady: mocks.waitForLanguageReady,
}));

vi.mock("@halo-dev/ui-shared", () => ({
  stores: {
    currentUser: () => mocks.currentUserStore,
    globalInfo: () => mocks.globalInfoStore,
  },
}));

function deferred<T = void>() {
  let resolve!: (value: T) => void;
  let reject!: (reason?: unknown) => void;
  const promise = new Promise<T>((resolvePromise, rejectPromise) => {
    resolve = resolvePromise;
    reject = rejectPromise;
  });
  return { promise, resolve, reject };
}

describe("setupInitialData", () => {
  beforeEach(() => {
    vi.clearAllMocks();
  });

  it("starts the language, current user and global info requests together", async () => {
    const language = deferred();
    const currentUser = deferred();
    const globalInfo = deferred();
    mocks.setLanguage.mockReturnValue(language.promise);
    mocks.waitForLanguageReady.mockReturnValue(language.promise);
    mocks.currentUserStore.fetchCurrentUser.mockReturnValue(
      currentUser.promise
    );
    mocks.globalInfoStore.fetchGlobalInfo.mockReturnValue(globalInfo.promise);

    const setup = setupInitialData();

    expect(mocks.setLanguage).toHaveBeenCalledOnce();
    expect(mocks.currentUserStore.fetchCurrentUser).toHaveBeenCalledOnce();
    expect(mocks.globalInfoStore.fetchGlobalInfo).toHaveBeenCalledOnce();

    language.resolve();
    currentUser.resolve();
    globalInfo.resolve();

    await expect(setup).resolves.toBe(mocks.currentUserStore);
  });

  it("waits for the initial language load before rejecting", async () => {
    const language = deferred();
    const currentUser = deferred();
    mocks.setLanguage.mockReturnValue(language.promise);
    mocks.waitForLanguageReady.mockReturnValue(language.promise);
    mocks.currentUserStore.fetchCurrentUser.mockReturnValue(
      currentUser.promise
    );
    mocks.globalInfoStore.fetchGlobalInfo.mockReturnValue(
      new Promise(() => {})
    );

    const setup = setupInitialData();
    const outcome = setup.then(
      () => "resolved",
      () => "rejected"
    );

    currentUser.reject(new Error("Failed to load current user"));

    await vi.waitFor(() =>
      expect(mocks.waitForLanguageReady).toHaveBeenCalledOnce()
    );
    let settled = false;
    void outcome.then(() => (settled = true));
    await Promise.resolve();
    expect(settled).toBe(false);

    language.resolve();
    await expect(outcome).resolves.toBe("rejected");
  });

  it("propagates a global info failure after all requests settle", async () => {
    const language = deferred();
    const currentUser = deferred();
    const globalInfo = deferred();
    mocks.setLanguage.mockReturnValue(language.promise);
    mocks.waitForLanguageReady.mockReturnValue(language.promise);
    mocks.currentUserStore.fetchCurrentUser.mockReturnValue(
      currentUser.promise
    );
    mocks.globalInfoStore.fetchGlobalInfo.mockReturnValue(globalInfo.promise);

    const setup = setupInitialData();
    currentUser.resolve();
    globalInfo.reject(new Error("Failed to load global info"));
    language.resolve();

    await expect(setup).rejects.toThrow("Failed to load global info");
  });

  it("waits for current user before rejecting when global info fails first", async () => {
    const language = deferred();
    const currentUser = deferred();
    const globalInfo = deferred();
    mocks.setLanguage.mockReturnValue(language.promise);
    mocks.waitForLanguageReady.mockReturnValue(language.promise);
    mocks.currentUserStore.fetchCurrentUser.mockReturnValue(
      currentUser.promise
    );
    mocks.globalInfoStore.fetchGlobalInfo.mockReturnValue(globalInfo.promise);

    const setup = setupInitialData();
    const outcome = setup.then(
      () => "resolved",
      () => "rejected"
    );

    globalInfo.reject(new Error("Failed to load global info"));
    language.resolve();

    let settled = false;
    void outcome.then(() => (settled = true));
    await new Promise((resolve) => setTimeout(resolve, 0));
    expect(settled).toBe(false);

    currentUser.resolve();
    await expect(outcome).resolves.toBe("rejected");
    expect(mocks.currentUserStore.fetchCurrentUser).toHaveBeenCalledOnce();
  });

  it("still waits for language when language loading fails", async () => {
    const language = deferred();
    mocks.setLanguage.mockReturnValue(language.promise);
    mocks.waitForLanguageReady.mockResolvedValue(undefined);
    mocks.currentUserStore.fetchCurrentUser.mockResolvedValue(undefined);
    mocks.globalInfoStore.fetchGlobalInfo.mockResolvedValue(undefined);

    const setup = setupInitialData();
    language.reject(new Error("Failed to load locale"));

    await expect(setup).rejects.toThrow("Failed to load locale");
    expect(mocks.waitForLanguageReady).toHaveBeenCalledOnce();
  });
});
