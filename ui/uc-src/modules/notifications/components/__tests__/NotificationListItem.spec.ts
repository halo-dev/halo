// @vitest-environment jsdom

import type { Notification } from "@halo-dev/api-client";
import { mount } from "@vue/test-utils";
import { describe, expect, it } from "vite-plus/test";
import { createI18n } from "vue-i18n";
import NotificationListItem from "../NotificationListItem.vue";

const notification = {
  metadata: {
    name: "notification-1",
    creationTimestamp: new Date().toISOString(),
  },
  spec: {
    title: "Hello",
    unread: true,
    htmlContent: "",
  },
} as unknown as Notification;

function mountItem(props: Record<string, unknown> = {}) {
  return mount(NotificationListItem, {
    props: {
      notification,
      isSelected: false,
      ...props,
    },
    global: {
      plugins: [
        createI18n({
          legacy: false,
          locale: "en",
          messages: {
            en: {
              "core.common.status.deleting": "Deleting",
              "core.common.buttons.delete": "Delete",
              "core.uc_notification.operations.mark_as_read.button":
                "Mark as read",
            },
          },
        }),
      ],
    },
  });
}

function getTitleButton(wrapper: ReturnType<typeof mountItem>) {
  return wrapper.findAll("button").find((button) => button.text() === "Hello");
}

describe("NotificationListItem", () => {
  it("renders the title as a button that emits the selection event", async () => {
    const wrapper = mountItem();
    const title = getTitleButton(wrapper);

    expect(title).toBeTruthy();

    await title!.trigger("click");

    const emitted = wrapper.emitted("select");
    expect(emitted).toHaveLength(1);
    expect(emitted?.[0][0]).toStrictEqual(notification);
    expect(emitted?.[0][1]).toBeInstanceOf(MouseEvent);
    wrapper.unmount();
  });

  it("marks the selected notification with aria-current", () => {
    const wrapper = mountItem({ isSelected: true });

    expect(getTitleButton(wrapper)?.attributes("aria-current")).toBe("true");
    wrapper.unmount();
  });

  it("exposes the batch selection state with aria-pressed", () => {
    const wrapper = mountItem({ isSelectMode: true, isChecked: true });

    expect(getTitleButton(wrapper)?.attributes("aria-pressed")).toBe("true");
    expect(getTitleButton(wrapper)?.attributes("aria-current")).toBeUndefined();
    wrapper.unmount();
  });
});
