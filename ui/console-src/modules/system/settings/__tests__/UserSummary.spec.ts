import messages from "@intlify/unplugin-vue-i18n/messages";
import { mount } from "@vue/test-utils";
import { beforeEach, describe, expect, it, vi } from "vite-plus/test";
import { createI18n } from "vue-i18n";
import UserSummary from "../sections/UserSummary.vue";

const mocks = vi.hoisted(() => ({
  hasDataPermission: vi.fn(() => true),
  useQuery: vi.fn(),
  useNotifierConfig: vi.fn(() => ({ data: { value: undefined } })),
}));

vi.mock("@/formkit/utils/permission", () => ({
  hasDataPermission: mocks.hasDataPermission,
}));

vi.mock("@tanstack/vue-query", () => ({ useQuery: mocks.useQuery }));

vi.mock("@halo-dev/ui-shared", () => ({
  utils: { permission: { has: () => true } },
}));

vi.mock("../composables/use-notifier", () => ({
  EMAIL_NOTIFIER_NAME: "default-email-notifier",
  useNotifierConfig: mocks.useNotifierConfig,
}));

function mountSummary(
  data: Record<string, unknown>,
  options?: {
    emailPolicyFallback?: boolean;
    slots?: Record<string, string>;
  }
) {
  return mount(UserSummary, {
    props: {
      data,
      schema: [],
      emailPolicyFallback: options?.emailPolicyFallback,
    },
    slots: options?.slots,
    global: {
      plugins: [createI18n({ legacy: false, locale: "en", messages })],
    },
  });
}

describe("UserSummary", () => {
  beforeEach(() => {
    vi.clearAllMocks();
    mocks.hasDataPermission.mockReturnValue(true);
    mocks.useQuery.mockReturnValue({ data: { value: undefined } });
  });

  it("falls back to the configured role name when the role cannot be read", () => {
    const wrapper = mountSummary({
      allowRegistration: true,
      defaultRole: "guest",
    });

    expect(wrapper.text()).toContain("guest");
  });

  it("does not query roles without permission", () => {
    mocks.hasDataPermission.mockReturnValue(false);

    mountSummary({ allowRegistration: true, defaultRole: "guest" });

    const options = mocks.useQuery.mock.calls[0][0] as {
      enabled: { value: boolean };
    };
    expect(options.enabled.value).toBe(false);
  });

  it("queries roles when registration is on, a role is set and permission is granted", () => {
    mountSummary({ allowRegistration: true, defaultRole: "guest" });

    const options = mocks.useQuery.mock.calls[0][0] as {
      enabled: { value: boolean };
    };
    expect(options.enabled.value).toBe(true);
  });

  it("prefers the role display name when it loads", () => {
    mocks.useQuery.mockReturnValue({
      data: {
        value: {
          metadata: {
            name: "guest",
            annotations: {
              "rbac.authorization.halo.run/display-name": "Guest",
            },
          },
        },
      },
    });

    const wrapper = mountSummary({
      allowRegistration: true,
      defaultRole: "guest",
    });

    expect(wrapper.text()).toContain("Guest");
  });

  it("falls back to not restricted for an unknown stored policy", () => {
    const wrapper = mountSummary({ incompleteUserPolicy: "bogus" });

    expect(wrapper.text()).toContain("Not restricted");
    const [, enabled] = mocks.useNotifierConfig.mock.calls[0] as [
      string,
      { value: boolean },
    ];
    expect(enabled.value).toBe(false);
  });

  it("normalizes a known policy the way the backend does", () => {
    const wrapper = mountSummary({ incompleteUserPolicy: " ReadOnly " });

    expect(wrapper.text()).toContain("Read-only");
    const [, enabled] = mocks.useNotifierConfig.mock.calls[0] as [
      string,
      { value: boolean },
    ];
    expect(enabled.value).toBe(true);
  });

  it("skips email policy fallback when emailPolicyFallback is false and renders verification slot", () => {
    const wrapper = mountSummary(
      {
        mustVerifyEmailOnRegistration: false,
        incompleteUserPolicy: "readonly",
      },
      {
        emailPolicyFallback: false,
        slots: {
          verification: "<div>Extra verification item</div>",
        },
      }
    );

    expect(wrapper.text()).toContain("Extra verification item");
    const [, enabled] = mocks.useNotifierConfig.mock.calls[0] as [
      string,
      { value: boolean },
    ];
    expect(enabled.value).toBe(false);
  });

  it("still enforces email notifier check when email verification is explicitly enabled", () => {
    mountSummary(
      {
        mustVerifyEmailOnRegistration: true,
        incompleteUserPolicy: "readonly",
      },
      {
        emailPolicyFallback: false,
      }
    );

    const [, enabled] = mocks.useNotifierConfig.mock.calls[0] as [
      string,
      { value: boolean },
    ];
    expect(enabled.value).toBe(true);
  });
});
