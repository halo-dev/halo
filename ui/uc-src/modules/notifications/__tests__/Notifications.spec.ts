import { ucApiClient, type Notification } from "@halo-dev/api-client";
import { Dialog, Toast } from "@halo-dev/components";
import { stores } from "@halo-dev/ui-shared";
import { QueryClient, VueQueryPlugin } from "@tanstack/vue-query";
import { flushPromises, shallowMount } from "@vue/test-utils";
import { createPinia, setActivePinia } from "pinia";
import {
  afterEach,
  beforeEach,
  describe,
  expect,
  it,
  vi,
} from "vite-plus/test";
import { defineComponent } from "vue";
import { createI18n } from "vue-i18n";
import { createMemoryHistory, createRouter } from "vue-router";
import Notifications from "../Notifications.vue";

type ServerNotification = {
  name: string;
  unread: boolean;
};

type Gate = {
  ready: Promise<void>;
  release: () => void;
};

type Operation = "stats" | "markRead" | "markAll" | "deleteOne" | "deleteAll";

type NotificationsSetupState = {
  handleMarkAsRead: (notification: Notification) => void;
  handleMarkAllAsRead: () => void;
  handleDeleteNotification: (notification: Notification) => void;
  handleDeleteSelected: () => void;
  handleDeleteNotifications: () => void;
  selectedNames: Set<string>;
};

type DialogWarningOptions = NonNullable<Parameters<typeof Dialog.warning>[0]>;

function createGate(): Gate {
  let release!: () => void;
  const ready = new Promise<void>((resolve) => {
    release = resolve;
  });
  return { ready, release: () => release() };
}

const openedGate: Gate = {
  ready: Promise.resolve(),
  release: () => undefined,
};

function toNotification(item: ServerNotification): Notification {
  return {
    metadata: {
      name: item.name,
      creationTimestamp: "2026-12-18T00:00:00Z",
    },
    spec: {
      recipient: "alice",
      title: item.name,
      unread: item.unread,
      htmlContent: `<p>${item.name}</p>`,
    },
  } as Notification;
}

function createFakeServer(initial: ServerNotification[]) {
  const items = initial.map((item) => ({ ...item }));
  const gates = new Map<Operation, Gate[]>();

  function nextGate(operation: Operation) {
    return gates.get(operation)?.shift() ?? openedGate;
  }

  function current(name: string) {
    const item = items.find((candidate) => candidate.name === name);
    return toNotification(item ?? { name, unread: false });
  }

  function stats() {
    const unread = items.filter((item) => item.unread).length;
    return { unread, read: items.length - unread };
  }

  vi.spyOn(
    ucApiClient.notification.notification,
    "getUserNotificationStats"
  ).mockImplementation(async () => {
    const snapshot = stats();
    await nextGate("stats").ready;
    return { data: snapshot } as never;
  });
  vi.spyOn(
    ucApiClient.notification.notification,
    "listUserNotifications"
  ).mockImplementation(async ({ fieldSelector }) => {
    const unreadFilter = fieldSelector?.find((filter) =>
      filter.startsWith("spec.unread=")
    );
    const filtered = unreadFilter
      ? items.filter(
          (item) => item.unread === (unreadFilter === "spec.unread=true")
        )
      : items;
    return {
      data: {
        items: filtered.map(toNotification),
        page: 1,
        size: 50,
        total: filtered.length,
      },
    } as never;
  });
  vi.spyOn(
    ucApiClient.notification.notification,
    "markNotificationAsRead"
  ).mockImplementation(async ({ name }) => {
    await nextGate("markRead").ready;
    const item = items.find((candidate) => candidate.name === name);
    if (item) {
      item.unread = false;
    }
    return { data: current(name) } as never;
  });
  vi.spyOn(
    ucApiClient.notification.notification,
    "markAllNotificationsAsRead"
  ).mockImplementation(async () => {
    await nextGate("markAll").ready;
    const names = items.map((item) => item.name);
    for (const item of items) {
      item.unread = false;
    }
    return { data: names } as never;
  });
  vi.spyOn(
    ucApiClient.notification.notification,
    "deleteSpecifiedNotification"
  ).mockImplementation(async ({ name }) => {
    await nextGate("deleteOne").ready;
    const index = items.findIndex((item) => item.name === name);
    if (index >= 0) {
      items.splice(index, 1);
    }
    return { data: undefined } as never;
  });
  vi.spyOn(
    ucApiClient.notification.notification,
    "deleteAllNotifications"
  ).mockImplementation(async ({ fieldSelector }) => {
    await nextGate("deleteAll").ready;
    const unreadFilter = fieldSelector?.find((filter) =>
      filter.startsWith("spec.unread=")
    );
    const unread = unreadFilter
      ? unreadFilter === "spec.unread=true"
      : undefined;
    for (let index = items.length - 1; index >= 0; index -= 1) {
      if (unread === undefined || items[index].unread === unread) {
        items.splice(index, 1);
      }
    }
    return { data: undefined } as never;
  });
  vi.spyOn(
    ucApiClient.notification.notification,
    "getSpecifiedNotification"
  ).mockRejectedValue(new Error("unexpected detail fetch"));

  return {
    stats,
    notification: current,
    gate(operation: Operation) {
      const gate = createGate();
      const queue = gates.get(operation) ?? [];
      queue.push(gate);
      gates.set(operation, queue);
      return gate;
    },
  };
}

const SegmentedControlStub = defineComponent({
  name: "VSegmentedControl",
  props: {
    modelValue: { type: String, default: "" },
    options: { type: Array, default: () => [] },
  },
  template: `
    <div data-segmented-control>
      <span
        v-for="option in options"
        :key="option.value"
        :data-tab="option.value"
      >
        <span data-badge>{{ option.badge }}</span>
      </span>
    </div>
  `,
});

const cleanups: Array<() => void> = [];

async function drain() {
  for (let index = 0; index < 5; index += 1) {
    await flushPromises();
  }
}

async function settle(queryClient: QueryClient) {
  for (let attempt = 0; attempt < 20; attempt += 1) {
    await flushPromises();
    if (!queryClient.isMutating() && !queryClient.isFetching()) {
      return;
    }
  }
  throw new Error("query client did not settle");
}

async function mountNotifications(
  initial: ServerNotification[],
  options: {
    settleOnMount?: boolean;
    autoConfirmDialog?: boolean;
    beforeMount?: (server: ReturnType<typeof createFakeServer>) => void;
  } = {}
) {
  const pinia = createPinia();
  setActivePinia(pinia);
  const currentUserStore = stores.currentUser();
  currentUserStore.currentUser = {
    user: {
      metadata: { name: "alice" },
      spec: {},
      status: {},
    },
  } as never;

  const server = createFakeServer(initial);
  options.beforeMount?.(server);
  const pendingDialogs: DialogWarningOptions[] = [];
  vi.spyOn(Dialog, "warning").mockImplementation((dialogOptions) => {
    if (options.autoConfirmDialog === false) {
      if (dialogOptions) {
        pendingDialogs.push(dialogOptions);
      }
    } else {
      void dialogOptions?.onConfirm?.();
    }
    return {} as never;
  });
  vi.spyOn(Toast, "success").mockImplementation(() => undefined as never);

  const router = createRouter({
    history: createMemoryHistory(),
    routes: [{ path: "/notifications", component: Notifications }],
  });
  await router.push("/notifications?tab=unread");
  await router.isReady();

  const queryClient = new QueryClient({
    defaultOptions: {
      queries: { retry: false },
      mutations: { retry: false },
    },
  });
  const i18n = createI18n({ legacy: false, locale: "en-US", messages: {} });

  const wrapper = shallowMount(Notifications, {
    global: {
      renderStubDefaultSlot: true,
      plugins: [pinia, router, i18n, [VueQueryPlugin, { queryClient }]],
      stubs: {
        VScrollArea: true,
        VDrawer: true,
        NotificationContent: true,
        NotificationListItem: true,
        SegmentedControl: SegmentedControlStub,
      },
    },
  });

  cleanups.push(() => {
    wrapper.unmount();
    queryClient.clear();
  });

  if (options.settleOnMount !== false) {
    await settle(queryClient);
  }

  return {
    wrapper,
    queryClient,
    server,
    router,
    dialogs: pendingDialogs,
    state: (wrapper.vm.$ as unknown as { setupState: NotificationsSetupState })
      .setupState,
  };
}

function assertStatsSynced(
  queryClient: QueryClient,
  wrapper: ReturnType<typeof shallowMount>,
  expected: { unread: number; read: number }
) {
  expect(
    queryClient.getQueryData(["user-notification-stats", "alice"])
  ).toEqual(expected);
  expect(wrapper.get('[data-tab="unread"] [data-badge]').text()).toBe(
    String(expected.unread)
  );
  expect(wrapper.get('[data-tab="read"] [data-badge]').text()).toBe(
    String(expected.read)
  );
}

beforeEach(() => {
  Object.defineProperty(window, "matchMedia", {
    configurable: true,
    value: () => ({
      matches: false,
      addEventListener: vi.fn(),
      removeEventListener: vi.fn(),
    }),
  });
  Object.defineProperty(window, "ResizeObserver", {
    configurable: true,
    value: class {
      observe() {}
      unobserve() {}
      disconnect() {}
    },
  });
});

afterEach(() => {
  cleanups.splice(0).forEach((cleanup) => cleanup());
  vi.restoreAllMocks();
});

describe("Notifications stats", () => {
  it.each([
    ["delete", "mark-read"],
    ["mark-read", "delete"],
  ] as const)(
    "keeps stats in sync when mark-as-read and delete of the same notification overlap (%s then %s)",
    async (first, second) => {
      const { wrapper, queryClient, server, state } = await mountNotifications([
        { name: "n1", unread: true },
        { name: "n2", unread: true },
        { name: "n3", unread: false },
      ]);
      const markReadGate = server.gate("markRead");
      const deleteGate = server.gate("deleteOne");

      state.handleMarkAsRead(server.notification("n1"));
      state.handleDeleteNotification(server.notification("n1"));
      await drain();

      const gates = { delete: deleteGate, "mark-read": markReadGate };
      gates[first].release();
      await drain();
      gates[second].release();
      await settle(queryClient);

      expect(server.stats()).toEqual({ unread: 1, read: 1 });
      assertStatsSynced(queryClient, wrapper, { unread: 1, read: 1 });
    }
  );

  it.each([
    ["mark-all", "mark-read"],
    ["mark-read", "mark-all"],
  ] as const)(
    "keeps stats in sync when mark-as-read and mark-all overlap (%s then %s)",
    async (first, second) => {
      const { wrapper, queryClient, server, state } = await mountNotifications([
        { name: "n1", unread: true },
        { name: "n2", unread: true },
        { name: "n3", unread: false },
      ]);
      const markReadGate = server.gate("markRead");
      const markAllGate = server.gate("markAll");

      state.handleMarkAsRead(server.notification("n1"));
      state.handleMarkAllAsRead();
      await drain();

      const gates = { "mark-all": markAllGate, "mark-read": markReadGate };
      gates[first].release();
      await drain();
      gates[second].release();
      await settle(queryClient);

      expect(server.stats()).toEqual({ unread: 0, read: 3 });
      assertStatsSynced(queryClient, wrapper, { unread: 0, read: 3 });
    }
  );

  it.each([
    ["n1", "n3"],
    ["n3", "n1"],
  ] as const)(
    "keeps stats in sync when two deletes overlap (%s and %s)",
    async (first, second) => {
      const { wrapper, queryClient, server, state } = await mountNotifications([
        { name: "n1", unread: true },
        { name: "n2", unread: true },
        { name: "n3", unread: false },
      ]);
      const firstGate = server.gate("deleteOne");
      const secondGate = server.gate("deleteOne");

      state.handleDeleteNotification(server.notification(first));
      state.handleDeleteNotification(server.notification(second));
      await drain();

      secondGate.release();
      await drain();
      firstGate.release();
      await settle(queryClient);

      expect(server.stats()).toEqual({ unread: 1, read: 0 });
      assertStatsSynced(queryClient, wrapper, { unread: 1, read: 0 });
    }
  );

  it("keeps stats in sync when the same notification is deleted twice concurrently", async () => {
    const { wrapper, queryClient, server, state } = await mountNotifications([
      { name: "n1", unread: true },
      { name: "n2", unread: true },
      { name: "n3", unread: false },
    ]);
    const firstGate = server.gate("deleteOne");
    const secondGate = server.gate("deleteOne");

    state.handleDeleteNotification(server.notification("n1"));
    state.handleDeleteNotification(server.notification("n1"));
    await drain();

    secondGate.release();
    await drain();
    firstGate.release();
    await settle(queryClient);

    expect(server.stats()).toEqual({ unread: 1, read: 1 });
    assertStatsSynced(queryClient, wrapper, { unread: 1, read: 1 });
  });

  it("does not let an older in-flight stats response overwrite a mutation refresh", async () => {
    let statsGate: Gate | undefined;
    const { wrapper, queryClient, server, state } = await mountNotifications(
      [
        { name: "n1", unread: true },
        { name: "n2", unread: true },
        { name: "n3", unread: false },
      ],
      {
        settleOnMount: false,
        beforeMount(preparedServer) {
          statsGate = preparedServer.gate("stats");
        },
      }
    );
    await drain();

    expect(
      queryClient.getQueryData(["user-notification-stats", "alice"])
    ).toBeUndefined();

    state.handleMarkAsRead(server.notification("n1"));
    await settle(queryClient);

    expect(
      queryClient.getQueryData(["user-notification-stats", "alice"])
    ).toEqual({ unread: 1, read: 2 });

    statsGate?.release();
    await drain();

    expect(server.stats()).toEqual({ unread: 1, read: 2 });
    assertStatsSynced(queryClient, wrapper, { unread: 1, read: 2 });
  });

  it.each([
    ["delete-all", "mark-read", { unread: 0, read: 1 }],
    ["mark-read", "delete-all", { unread: 0, read: 2 }],
  ] as const)(
    "keeps stats in sync when mark-as-read and delete-all overlap (%s then %s)",
    async (first, second, expected) => {
      const { wrapper, queryClient, server, state } = await mountNotifications([
        { name: "n1", unread: true },
        { name: "n2", unread: true },
        { name: "n3", unread: false },
      ]);
      const markReadGate = server.gate("markRead");
      const deleteAllGate = server.gate("deleteAll");

      state.handleMarkAsRead(server.notification("n1"));
      state.handleDeleteNotifications();
      await drain();

      const gates = {
        "delete-all": deleteAllGate,
        "mark-read": markReadGate,
      };
      gates[first].release();
      await drain();
      gates[second].release();
      await settle(queryClient);

      expect(server.stats()).toEqual(expected);
      assertStatsSynced(queryClient, wrapper, expected);
    }
  );
});

describe("Notification deletion dialogs", () => {
  it("deletes the notifications selected when the confirmation opens", async () => {
    const { queryClient, server, router, dialogs, state } =
      await mountNotifications(
        [
          { name: "unread-1", unread: true },
          { name: "read-1", unread: false },
        ],
        { autoConfirmDialog: false }
      );

    state.selectedNames.add("unread-1");
    state.handleDeleteSelected();
    await router.push("/notifications?tab=read");
    await drain();

    expect(state.selectedNames.size).toBe(0);
    await dialogs[0]?.onConfirm?.();
    await settle(queryClient);

    expect(server.stats()).toEqual({ unread: 0, read: 1 });
    expect(Toast.success).toHaveBeenCalledTimes(1);
  });

  it("deletes notifications from the tab open when delete-all is confirmed", async () => {
    const { queryClient, server, router, dialogs, state } =
      await mountNotifications(
        [
          { name: "unread-1", unread: true },
          { name: "read-1", unread: false },
        ],
        { autoConfirmDialog: false }
      );

    state.handleDeleteNotifications();
    await router.push("/notifications?tab=read");
    await drain();

    await dialogs[0]?.onConfirm?.();
    await settle(queryClient);

    expect(server.stats()).toEqual({ unread: 0, read: 1 });
    expect(Toast.success).toHaveBeenCalledTimes(1);
  });
});
