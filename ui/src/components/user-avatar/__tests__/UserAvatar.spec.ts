import { QueryClient, VueQueryPlugin } from "@tanstack/vue-query";
import { flushPromises, mount } from "@vue/test-utils";
import { createPinia } from "pinia";
import {
  afterEach,
  beforeEach,
  describe,
  expect,
  it,
  vi,
} from "vite-plus/test";
import { nextTick } from "vue";
import { createI18n } from "vue-i18n";
import UserAvatar from "../UserAvatar.vue";

vi.mock("@halo-dev/api-client", async (importOriginal) => {
  const actual = await importOriginal<typeof import("@halo-dev/api-client")>();

  return {
    ...actual,
    ucApiClient: {
      user: {
        currentUser: {
          getMyUserDetail: vi.fn().mockResolvedValue({
            data: {
              user: {
                metadata: {
                  name: "admin",
                  annotations: {},
                },
                spec: {
                  avatar: "/avatar.png",
                },
              },
            },
          }),
        },
      },
    },
  };
});

vi.mock("@halo-dev/ui-shared", () => ({
  stores: {
    currentUser: () => ({
      fetchCurrentUser: vi.fn(),
    }),
  },
  utils: {
    permission: {
      has: () => true,
    },
  },
}));

async function settle() {
  await flushPromises();
  await nextTick();
  await flushPromises();
}

function mountAvatar() {
  return mount(UserAvatar, {
    props: {
      name: "admin",
      isCurrentUser: true,
    },
    attachTo: document.body,
    global: {
      plugins: [
        createPinia(),
        [
          VueQueryPlugin,
          {
            queryClient: new QueryClient({
              defaultOptions: {
                queries: {
                  retry: false,
                },
              },
            }),
          },
        ],
        createI18n({
          legacy: false,
          locale: "en",
          messages: {
            en: {
              "core.common.buttons.cancel": "Cancel",
              "core.common.buttons.upload": "Upload",
              "core.common.buttons.delete": "Delete",
              "core.components.user_avatar.actions.change_avatar":
                "Change avatar",
              "core.components.user_avatar.cropper_modal.title": "Crop Avatar",
            },
          },
        }),
      ],
    },
  });
}

beforeEach(() => {
  vi.stubGlobal(
    "ResizeObserver",
    class {
      observe() {}
      unobserve() {}
      disconnect() {}
    }
  );
  Element.prototype.scrollIntoView = vi.fn();
});

afterEach(() => {
  document.body.innerHTML = "";
  vi.unstubAllGlobals();
  vi.restoreAllMocks();
});

describe("UserAvatar", () => {
  it("keeps an accessible avatar trigger mounted after the avatar loads", async () => {
    const wrapper = mountAvatar();

    await settle();

    const trigger = wrapper.get('button[aria-haspopup="menu"]');

    expect(trigger.attributes("aria-label")).toBe("Change avatar");
    expect(trigger.classes()).toContain("flex");
    expect(trigger.classes()).not.toContain("hidden");

    await trigger.trigger("click");
    await settle();

    expect(document.body.querySelector('[role="menu"]')).not.toBeNull();

    wrapper.unmount();
  });
});
