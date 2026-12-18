import { VMenuItem } from "@halo-dev/components";
import { enableAutoUnmount, mount } from "@vue/test-utils";
import {
  afterEach,
  beforeEach,
  describe,
  expect,
  it,
  vi,
} from "vite-plus/test";
import { nextTick } from "vue";
import { RoutesMenu } from "../RoutesMenu";

const routeState = vi.hoisted(() => ({
  route: { path: "/posts", matched: [{ path: "/posts" }] } as {
    path: string;
    matched: { path: string }[];
  },
  unresolvablePaths: new Set<string>(),
}));

vi.mock("vue-router", async () => {
  const { reactive } = await import("vue");
  routeState.route = reactive(routeState.route);
  return {
    useRoute: () => routeState.route,
    useRouter: () => ({
      push: vi.fn(),
      resolve: (path: string) => ({
        matched: routeState.unresolvablePaths.has(path)
          ? [
              { path: "/:pathMatch(.*)*" },
              { path: "/:pathMatch(.*)*", name: "NotFound" },
            ]
          : [{ path }],
      }),
    }),
  };
});

vi.mock("vue-i18n", () => ({
  useI18n: () => ({ t: (key: string) => key }),
}));

class ResizeObserverMock {
  observe() {}
  unobserve() {}
  disconnect() {}
}

const menus = [
  {
    id: "content",
    name: "Content",
    priority: 0,
    items: [
      { name: "Posts", path: "/posts" },
      { name: "Pages", path: "/pages" },
    ],
  },
  {
    id: "system",
    name: "System",
    priority: 1,
    items: [{ name: "Settings", path: "/settings" }],
  },
];

function mountRoutesMenu(props: { collapsed?: boolean } = {}) {
  return mount(RoutesMenu, {
    props: {
      menus,
      ...props,
    },
  });
}

async function setRoute(path: string) {
  routeState.route.path = path;
  routeState.route.matched = [{ path }];
  await nextTick();
}

enableAutoUnmount(afterEach);

beforeEach(() => {
  localStorage.clear();
  routeState.unresolvablePaths.clear();
  routeState.route.path = "/posts";
  routeState.route.matched = [{ path: "/posts" }];
  vi.stubGlobal("ResizeObserver", ResizeObserverMock);
});

afterEach(() => {
  vi.unstubAllGlobals();
});

describe("RoutesMenu group collapse", () => {
  it("collapses and expands a group from its label", async () => {
    const wrapper = mountRoutesMenu();
    const [contentLabel] = wrapper.findAll(".menu-label__button");

    expect(contentLabel.attributes("aria-expanded")).toBe("true");

    await contentLabel.trigger("click");
    await nextTick();

    expect(contentLabel.attributes("aria-expanded")).toBe("false");
    const [contentGroup] = wrapper.findAll(".menu-group-content");
    expect(contentGroup.classes()).toContain("menu-group-content--collapsed");
    expect(contentGroup.get("ul").attributes("inert")).toBeDefined();
    expect(
      JSON.parse(localStorage.getItem("halo:sidebar-collapsed-groups") ?? "[]")
    ).toEqual(["content"]);

    await contentLabel.trigger("click");
    await nextTick();

    expect(contentLabel.attributes("aria-expanded")).toBe("true");
    expect(contentGroup.classes()).not.toContain(
      "menu-group-content--collapsed"
    );
    expect(contentGroup.get("ul").attributes("inert")).toBeUndefined();
  });

  it("expands the active group when the route changes", async () => {
    const wrapper = mountRoutesMenu();
    const [contentLabel] = wrapper.findAll(".menu-label__button");

    await contentLabel.trigger("click");
    await nextTick();
    expect(contentLabel.attributes("aria-expanded")).toBe("false");

    await setRoute("/pages");

    expect(contentLabel.attributes("aria-expanded")).toBe("true");
  });

  it("renders group labels as separators in collapsed mode", () => {
    const wrapper = mountRoutesMenu({ collapsed: true });
    const labels = wrapper.findAll(".menu-label");

    expect(labels).toHaveLength(2);
    for (const label of labels) {
      expect(label.attributes("role")).toBe("separator");
      expect(label.find("button").exists()).toBe(false);
    }

    const groups = wrapper.findAll(".menu-group-content");
    expect(groups).toHaveLength(2);
    for (const group of groups) {
      expect(group.classes()).not.toContain("menu-group-content--collapsed");
    }
  });

  it("restores collapsed groups from storage", async () => {
    localStorage.setItem(
      "halo:sidebar-collapsed-groups",
      JSON.stringify(["content"])
    );
    await setRoute("/settings");

    const wrapper = mountRoutesMenu();
    const [contentLabel] = wrapper.findAll(".menu-label__button");

    expect(contentLabel.attributes("aria-expanded")).toBe("false");
  });
});

describe("RoutesMenu parent navigation", () => {
  const parentMenus = [
    {
      id: "shop",
      name: "Shop",
      priority: 0,
      items: [
        {
          name: "Marketing",
          path: "/shop/marketing",
          children: [
            { name: "Discounts", path: "/shop/marketing/discounts" },
            { name: "Coupons", path: "/shop/marketing/coupons" },
          ],
        },
      ],
    },
  ];

  it("navigates to a redirected parent while a child route is active", async () => {
    routeState.route.path = "/shop/marketing/coupons";
    routeState.route.matched = [
      { path: "/shop/marketing" },
      { path: "/shop/marketing/coupons" },
    ];

    const wrapper = mount(RoutesMenu, {
      props: {
        menus: parentMenus,
      },
    });
    await nextTick();

    const parent = wrapper.findAllComponents(VMenuItem)[0];

    expect(parent.attributes("aria-expanded")).toBe("true");

    await parent.get(".menu-item").trigger("click");

    expect(wrapper.emitted("select")).toEqual([["/shop/marketing"]]);
    expect(parent.attributes("aria-expanded")).toBe("true");
  });

  it("toggles a parent without a resolvable route without selecting it", async () => {
    routeState.unresolvablePaths.add("/shop/marketing");

    const wrapper = mount(RoutesMenu, {
      props: {
        menus: parentMenus,
      },
    });
    const parent = wrapper.findAllComponents(VMenuItem)[0];
    const item = parent.get(".menu-item");

    expect(parent.attributes("aria-expanded")).toBe("false");

    await item.trigger("click");

    expect(parent.attributes("aria-expanded")).toBe("true");
    expect(wrapper.emitted("select")).toBeUndefined();

    await item.trigger("click");

    expect(parent.attributes("aria-expanded")).toBe("false");
    expect(wrapper.emitted("select")).toBeUndefined();
  });
});
