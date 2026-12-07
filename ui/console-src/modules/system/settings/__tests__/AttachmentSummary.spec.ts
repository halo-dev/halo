import messages from "@intlify/unplugin-vue-i18n/messages";
import { mount } from "@vue/test-utils";
import { beforeEach, describe, expect, it, vi } from "vite-plus/test";
import { createI18n } from "vue-i18n";
import AttachmentSummary from "../sections/AttachmentSummary.vue";

const mocks = vi.hoisted(() => ({
  hasDataPermission: vi.fn(() => true),
  useFetchAttachmentPolicy: vi.fn(),
  useFetchAttachmentGroup: vi.fn(),
}));

vi.mock("@/formkit/utils/permission", () => ({
  hasDataPermission: mocks.hasDataPermission,
}));

vi.mock(
  "@console/modules/contents/attachments/composables/use-attachment-policy",
  () => ({ useFetchAttachmentPolicy: mocks.useFetchAttachmentPolicy })
);

vi.mock(
  "@console/modules/contents/attachments/composables/use-attachment-group",
  () => ({ useFetchAttachmentGroup: mocks.useFetchAttachmentGroup })
);

const schema = [
  { $formkit: "group", name: "console", label: "Console", children: [] },
];

function mountSummary(data: Record<string, unknown>) {
  return mount(AttachmentSummary, {
    props: { data, schema },
    global: {
      plugins: [createI18n({ legacy: false, locale: "en", messages })],
    },
  });
}

describe("AttachmentSummary", () => {
  beforeEach(() => {
    vi.clearAllMocks();
    mocks.hasDataPermission.mockReturnValue(true);
    mocks.useFetchAttachmentPolicy.mockReturnValue({
      data: { value: undefined },
    });
    mocks.useFetchAttachmentGroup.mockReturnValue({
      groups: { value: undefined },
    });
  });

  it("does not query attachments without permission", () => {
    mocks.hasDataPermission.mockReturnValue(false);

    mountSummary({ console: { policyName: "policy-a" } });

    expect(mocks.hasDataPermission).toHaveBeenCalledWith([
      "system:attachments:view",
      "system:attachments:manage",
    ]);
    expect(mocks.useFetchAttachmentPolicy).toHaveBeenCalledWith({
      enabled: false,
    });
    expect(mocks.useFetchAttachmentGroup).toHaveBeenCalledWith({
      enabled: false,
    });
  });

  it("falls back to the configured names while the data is unavailable", () => {
    const wrapper = mountSummary({
      console: { policyName: "policy-a", groupName: "group-a" },
    });

    expect(wrapper.text()).toContain("policy-a");
    expect(wrapper.text()).toContain("group-a");
  });

  it("shows display names once the referenced resources load", () => {
    mocks.useFetchAttachmentPolicy.mockReturnValue({
      data: {
        value: [
          {
            metadata: { name: "policy-a" },
            spec: { displayName: "Policy A" },
          },
        ],
      },
    });
    mocks.useFetchAttachmentGroup.mockReturnValue({
      groups: {
        value: [
          {
            metadata: { name: "group-a" },
            spec: { displayName: "Group A" },
          },
        ],
      },
    });

    const wrapper = mountSummary({
      console: { policyName: "policy-a", groupName: "group-a" },
    });

    expect(wrapper.text()).toContain("Policy A");
    expect(wrapper.text()).toContain("Group A");
  });
});
