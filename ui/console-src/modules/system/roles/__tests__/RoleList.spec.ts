import type { Role } from "@halo-dev/api-client";
import { coreApiClient } from "@halo-dev/api-client";
import messages from "@intlify/unplugin-vue-i18n/messages";
import { QueryClient, VueQueryPlugin } from "@tanstack/vue-query";
import { flushPromises, mount } from "@vue/test-utils";
import {
  afterEach,
  beforeEach,
  describe,
  expect,
  it,
  vi,
} from "vite-plus/test";
import { defineComponent, h, nextTick } from "vue";
import { createI18n } from "vue-i18n";
import { createMemoryHistory, createRouter } from "vue-router";
import RoleList from "../RoleList.vue";

const { useFetchRoleTemplates } = vi.hoisted(() => ({
  useFetchRoleTemplates: () => ({ data: { value: [] } }),
}));

vi.mock("../../users/composables/use-role", () => ({
  useFetchRoleTemplates,
}));

vi.mock("../components/RoleEditingModal.vue", () => ({
  default: { template: "<div data-role-editing-modal />" },
}));

vi.mock("@halo-dev/ui-shared", () => ({
  utils: {
    permission: { has: () => true },
    date: { format: (value: string) => value },
  },
}));

const SearchInputStub = defineComponent({
  props: {
    modelValue: {
      type: String,
      default: "",
    },
  },
  emits: ["update:modelValue"],
  setup(props, { emit }) {
    return () =>
      h("input", {
        "data-search": "",
        value: props.modelValue,
        onInput: (event: Event) =>
          emit("update:modelValue", (event.target as HTMLInputElement).value),
      });
  },
});

function role(name: string, displayName: string): Role {
  return {
    apiVersion: "v1alpha1",
    kind: "Role",
    metadata: {
      name,
      annotations: {
        "rbac.authorization.halo.run/display-name": displayName,
      },
      creationTimestamp: "2026-01-01T00:00:00Z",
    },
    rules: [],
  };
}

const roles = [role("alpha", "Alpha"), role("zeta", "Zeta")];

let listRole: ReturnType<typeof vi.spyOn>;

beforeEach(() => {
  listRole = vi
    .spyOn(coreApiClient.role, "listRole")
    .mockImplementation(async () => {
      return {
        data: { items: roles, hasNext: false },
      } as Awaited<ReturnType<typeof coreApiClient.role.listRole>>;
    });
});

afterEach(() => {
  vi.restoreAllMocks();
});

async function mountRoleList() {
  const router = createRouter({
    history: createMemoryHistory(),
    routes: [
      { path: "/roles", component: RoleList },
      {
        path: "/roles/:name",
        name: "RoleDetail",
        component: { template: "<div />" },
      },
    ],
  });
  await router.push("/roles");
  await router.isReady();

  const queryClient = new QueryClient({
    defaultOptions: { queries: { retry: false } },
  });

  const wrapper = mount(RoleList, {
    global: {
      plugins: [
        router,
        [VueQueryPlugin, { queryClient }],
        createI18n({ legacy: false, locale: "en", messages }),
      ],
      directives: { permission: () => {} },
      stubs: {
        SearchInput: SearchInputStub,
      },
    },
  });

  await flushPromises();
  return wrapper;
}

function emptyActionLabels(wrapper: Awaited<ReturnType<typeof mountRoleList>>) {
  return wrapper
    .get(".empty-actions")
    .findAll("button")
    .map((button) => button.text());
}

describe("RoleList", () => {
  it("renders a single-line toolbar without selection", async () => {
    const wrapper = await mountRoleList();
    const toolbar = wrapper.get("[data-list-toolbar]");

    expect(toolbar.classes()).toContain("flex-nowrap");
    expect(toolbar.find('input[type="checkbox"]').exists()).toBe(false);
    expect(toolbar.find("[data-search]").exists()).toBe(true);
    expect(toolbar.find('button[aria-label="Refresh"]').exists()).toBe(true);
  });

  it("filters roles with the local search and clears the empty state", async () => {
    const wrapper = await mountRoleList();

    await wrapper.get("[data-search]").setValue("zeta");
    await nextTick();

    expect(wrapper.findAll(".entity-wrapper")).toHaveLength(1);
    expect(wrapper.text()).toContain("Zeta");

    await wrapper.get("[data-search]").setValue("no-such-role");
    await nextTick();

    expect(wrapper.findAll(".entity-wrapper")).toHaveLength(0);
    expect(wrapper.get(".empty-title").text()).toBe(
      "No roles match the current search."
    );
    expect(emptyActionLabels(wrapper)).toEqual(["Clear search", "Refresh"]);

    await wrapper
      .findAll(".empty-actions button")
      .find((button) => button.text() === "Clear search")!
      .trigger("click");
    await nextTick();

    expect(wrapper.findAll(".entity-wrapper")).toHaveLength(2);
  });

  it("keeps the create action when there are no roles and no search", async () => {
    listRole.mockImplementation(async () => {
      return {
        data: { items: [], hasNext: false },
      } as Awaited<ReturnType<typeof coreApiClient.role.listRole>>;
    });

    const wrapper = await mountRoleList();

    expect(wrapper.get(".empty-title").text()).toBe(
      "There are no roles currently."
    );
    expect(emptyActionLabels(wrapper)).toEqual(["New", "Refresh"]);
  });
});
