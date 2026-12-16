import { enableAutoUnmount, flushPromises, mount } from "@vue/test-utils";
import {
  afterEach,
  describe,
  expect,
  it,
  vi,
  type MockInstance,
} from "vite-plus/test";
import { nextTick } from "vue";
import { setComponentsLocale } from "../../../locales";
import { Dialog, VDialog } from "../index";

enableAutoUnmount(afterEach);

function getAlertDialog() {
  return document.querySelector<HTMLElement>('[role="alertdialog"]');
}

function getConfirmButton() {
  return document.querySelector<HTMLButtonElement>("[data-dialog-confirm]");
}

function getCancelButton() {
  return document.querySelector<HTMLButtonElement>("[data-dialog-cancel]");
}

async function settle() {
  await nextTick();
  await nextTick();
}

async function mountDialog(props: Record<string, unknown> = {}) {
  const hasVisible = Object.prototype.hasOwnProperty.call(props, "visible");
  const wrapper = mount(VDialog, {
    attachTo: document.body,
    props: {
      ...(hasVisible ? {} : { defaultVisible: true }),
      ...props,
    },
  });

  await settle();

  return wrapper;
}

function pressEscape() {
  window.dispatchEvent(
    new KeyboardEvent("keydown", { key: "Escape", cancelable: true })
  );
}

afterEach(() => {
  Dialog.destroyAll();
  setComponentsLocale("en");
  vi.restoreAllMocks();
  vi.unstubAllGlobals();
  vi.useRealTimers();
});

describe("Dialog", () => {
  it("should render", () => {
    expect(mount(VDialog)).toBeDefined();
  });

  it("renders an alertdialog labelled by its title and description", async () => {
    await mountDialog({
      title: "Delete post",
      description: "This action cannot be undone.",
    });

    const dialog = getAlertDialog();

    expect(dialog).not.toBeNull();
    expect(dialog?.getAttribute("role")).toBe("alertdialog");
    expect(dialog?.getAttribute("data-halo-overlay")).toBe("dialog");

    const labelledby = dialog?.getAttribute("aria-labelledby");
    expect(labelledby).toBeTruthy();
    expect(
      document.getElementById(labelledby as string)?.textContent?.trim()
    ).toBe("Delete post");

    const describedby = dialog?.getAttribute("aria-describedby");
    expect(describedby).toBeTruthy();
    expect(
      document.getElementById(describedby as string)?.textContent?.trim()
    ).toBe("This action cannot be undone.");
  });

  it("always provides a description for assistive technology", async () => {
    await mountDialog({ title: "Notice" });

    const describedby = getAlertDialog()?.getAttribute("aria-describedby");

    expect(describedby).toBeTruthy();
    expect(document.getElementById(describedby as string)).not.toBeNull();
  });

  it("falls back to localized confirm and cancel labels", async () => {
    setComponentsLocale("zh-CN");
    await mountDialog();

    expect(getConfirmButton()?.textContent?.trim()).toBe("确定");
    expect(getCancelButton()?.textContent?.trim()).toBe("取消");
  });

  it("renders the cancel action as a neutral outline button", async () => {
    await mountDialog();

    const cancel = getCancelButton();

    expect(cancel?.classList.contains("btn-neutral")).toBe(true);
    expect(cancel?.classList.contains("btn-outline")).toBe(true);
    expect(cancel?.classList.contains("btn-default")).toBe(false);
  });

  it("exposes the close affordance as a native button", async () => {
    await mountDialog({ title: "Notice" });

    const close = document.querySelector<HTMLButtonElement>(
      "[data-dialog-close]"
    );

    expect(close?.tagName).toBe("BUTTON");
    expect(close?.getAttribute("aria-label")).toBe("Close");
  });

  it("runs onConfirm and closes on success", async () => {
    const onConfirm = vi.fn();
    const wrapper = await mountDialog({ title: "Notice", onConfirm });

    getConfirmButton()?.click();
    await flushPromises();

    expect(onConfirm).toHaveBeenCalledTimes(1);
    expect(wrapper.emitted("update:visible")?.[0]).toEqual([false]);
    expect(wrapper.emitted("close")).toHaveLength(1);
  });

  it("keeps the dialog open when onConfirm rejects", async () => {
    const errorSpy: MockInstance = vi
      .spyOn(console, "error")
      .mockImplementation(() => {});
    const onConfirm = vi.fn().mockRejectedValue(new Error("request failed"));
    const wrapper = await mountDialog({ title: "Notice", onConfirm });

    getConfirmButton()?.click();
    await flushPromises();
    await settle();

    expect(errorSpy).toHaveBeenCalled();
    expect(wrapper.emitted("close")).toBeUndefined();
    expect(getAlertDialog()).not.toBeNull();
    expect(getConfirmButton()?.getAttribute("aria-busy")).toBeNull();
  });

  it("blocks cancel and escape while the confirmation is pending", async () => {
    let resolveConfirm = () => {};
    const onConfirm = vi.fn(
      () =>
        new Promise<void>((resolve) => {
          resolveConfirm = resolve;
        })
    );
    const onCancel = vi.fn();
    const wrapper = await mountDialog({ title: "Notice", onConfirm, onCancel });

    getConfirmButton()?.click();
    await settle();

    expect(getCancelButton()?.disabled).toBe(true);

    getCancelButton()?.click();
    pressEscape();
    await settle();

    expect(onCancel).not.toHaveBeenCalled();
    expect(getAlertDialog()).not.toBeNull();

    resolveConfirm();
    await flushPromises();
    await settle();

    expect(wrapper.emitted("close")).toHaveLength(1);
  });

  it("calls onCancel before closing", async () => {
    const onCancel = vi.fn();
    const wrapper = await mountDialog({ title: "Notice", onCancel });

    getCancelButton()?.click();
    await settle();

    expect(onCancel).toHaveBeenCalledTimes(1);
    expect(wrapper.emitted("close")).toHaveLength(1);
  });

  it("closes on escape by default and can opt out", async () => {
    const wrapper = await mountDialog({ title: "Notice" });

    pressEscape();
    await settle();

    expect(wrapper.emitted("close")).toHaveLength(1);

    const other = await mountDialog({ title: "Notice", closeOnEsc: false });

    pressEscape();
    await settle();

    expect(other.emitted("close")).toBeUndefined();
    expect(getAlertDialog()).not.toBeNull();
  });

  describe("controlled state", () => {
    it("stays closed when mounted without visible or defaultVisible", async () => {
      mount(VDialog, { attachTo: document.body });
      await settle();

      expect(getAlertDialog()).toBeNull();
    });

    it("opens with defaultVisible and ignores it when visible is controlled", async () => {
      const uncontrolled = mount(VDialog, {
        attachTo: document.body,
        props: { defaultVisible: true, title: "Notice" },
      });
      await settle();
      expect(getAlertDialog()).not.toBeNull();
      uncontrolled.unmount();

      mount(VDialog, {
        attachTo: document.body,
        props: { visible: false, defaultVisible: true },
      });
      await settle();
      expect(getAlertDialog()).toBeNull();
    });

    it("keeps a controlled dialog open when the parent rejects closing", async () => {
      const onCancel = vi.fn();
      const wrapper = await mountDialog({
        visible: true,
        title: "Notice",
        onCancel,
      });

      getCancelButton()?.click();
      getCancelButton()?.click();
      await settle();

      expect(onCancel).toHaveBeenCalledTimes(1);
      expect(wrapper.emitted("update:visible")).toEqual([[false]]);
      expect(wrapper.emitted("close")).toBeUndefined();
      expect(getAlertDialog()).not.toBeNull();

      getAlertDialog()
        ?.querySelector<HTMLButtonElement>("[data-dialog-close]")
        ?.click();
      await settle();

      expect(wrapper.emitted("update:visible")?.at(-1)).toEqual([false]);
      expect(wrapper.emitted("close")).toBeUndefined();
      expect(getAlertDialog()).not.toBeNull();

      pressEscape();
      await settle();

      expect(wrapper.emitted("update:visible")?.at(-1)).toEqual([false]);
      expect(wrapper.emitted("close")).toBeUndefined();
      expect(getAlertDialog()).not.toBeNull();

      wrapper.vm.close();
      await settle();

      expect(wrapper.emitted("update:visible")?.at(-1)).toEqual([false]);
      expect(wrapper.emitted("close")).toBeUndefined();
      expect(getAlertDialog()).not.toBeNull();
    });

    it("keeps a controlled dialog open when confirm is rejected by the parent", async () => {
      const onConfirm = vi.fn();
      const wrapper = await mountDialog({
        visible: true,
        title: "Notice",
        onConfirm,
      });

      getConfirmButton()?.click();
      await flushPromises();
      await settle();

      expect(onConfirm).toHaveBeenCalledTimes(1);
      expect(wrapper.emitted("update:visible")?.[0]).toEqual([false]);
      expect(wrapper.emitted("close")).toBeUndefined();
      expect(getAlertDialog()).not.toBeNull();
    });

    it("closes when a controlled parent accepts the update", async () => {
      const wrapper = await mountDialog({ visible: true, title: "Notice" });

      getCancelButton()?.click();
      await settle();
      expect(wrapper.emitted("update:visible")?.[0]).toEqual([false]);

      await wrapper.setProps({ visible: false });
      await settle();

      expect(wrapper.emitted("close")).toHaveLength(1);
      expect(getAlertDialog()).toBeNull();
    });
  });

  describe("layer dismissal", () => {
    function getOverlay() {
      return document.querySelector<HTMLElement>(".dialog-overlay");
    }

    it("nudges the dialog and keeps it open when the layer is not closable", async () => {
      const onCancel = vi.fn();
      const wrapper = await mountDialog({ title: "Notice", onCancel });
      vi.useFakeTimers();

      getOverlay()?.click();
      await nextTick();

      const content = getAlertDialog();
      expect(content?.classList.contains("dialog-focus")).toBe(true);
      expect(wrapper.emitted("close")).toBeUndefined();
      expect(onCancel).not.toHaveBeenCalled();

      vi.advanceTimersByTime(350);
      await nextTick();

      expect(content?.classList.contains("dialog-focus")).toBe(false);
      expect(wrapper.emitted("close")).toBeUndefined();
      expect(onCancel).not.toHaveBeenCalled();
    });

    it("closes when the layer is clicked and layer-closable is enabled", async () => {
      const wrapper = await mountDialog({
        title: "Notice",
        layerClosable: true,
      });

      getOverlay()?.click();
      await settle();

      expect(wrapper.emitted("update:visible")?.[0]).toEqual([false]);
      expect(wrapper.emitted("close")).toHaveLength(1);
    });

    it("keeps a controlled dialog open when the parent rejects layer dismissal", async () => {
      const wrapper = await mountDialog({
        visible: true,
        title: "Notice",
        layerClosable: true,
      });

      getOverlay()?.click();
      await settle();

      expect(wrapper.emitted("update:visible")?.[0]).toEqual([false]);
      expect(wrapper.emitted("close")).toBeUndefined();
      expect(getAlertDialog()).not.toBeNull();
    });
  });

  describe("manager api", () => {
    it("does not compensate body padding when the page reserves a scrollbar gutter", async () => {
      const getComputedStyle = window.getComputedStyle.bind(window);

      vi.spyOn(window, "getComputedStyle").mockImplementation((element) => {
        if (element === document.documentElement) {
          return { scrollbarGutter: "stable" } as CSSStyleDeclaration;
        }

        return getComputedStyle(element);
      });
      vi.stubGlobal("innerWidth", 1280);
      Object.defineProperty(document.documentElement, "clientWidth", {
        configurable: true,
        value: 1270,
      });

      try {
        Dialog.info({ title: "Notice" });
        await settle();

        expect(document.body.style.paddingRight).toBe("");
      } finally {
        delete (document.documentElement as { clientWidth?: number })
          .clientWidth;
      }
    });

    it("mounts into the document and can be destroyed", async () => {
      const instance = Dialog.info({ title: "Notice" });

      await settle();

      expect(getAlertDialog()).not.toBeNull();

      instance?.destroy();

      expect(getAlertDialog()).toBeNull();
    });

    it("skips duplicate dialogs sharing a uniqueId", async () => {
      const first = Dialog.warning({ title: "First", uniqueId: "same-id" });
      const second = Dialog.warning({ title: "Second", uniqueId: "same-id" });

      await settle();

      expect(first).toBeDefined();
      expect(second).toBeUndefined();
      expect(document.querySelectorAll('[role="alertdialog"]')).toHaveLength(1);

      Dialog.destroyAll();
    });

    it("closes programmatically without calling onCancel", async () => {
      const onCancel = vi.fn();
      const instance = Dialog.info({ title: "Notice", onCancel });

      await settle();
      instance?.close();
      await settle();

      expect(onCancel).not.toHaveBeenCalled();
      expect(getAlertDialog()).toBeNull();
    });

    it("removes the dialog after the leave animation when confirmed", async () => {
      const instance = Dialog.info({ title: "Notice" });

      await settle();

      getConfirmButton()?.click();
      await flushPromises();

      await new Promise((resolve) => setTimeout(resolve, 250));
      await settle();

      expect(getAlertDialog()).toBeNull();
      expect(instance).toBeDefined();
    });

    it("destroys every open dialog", async () => {
      Dialog.info({ title: "First" });
      Dialog.success({ title: "Second" });

      await settle();

      expect(document.querySelectorAll('[role="alertdialog"]')).toHaveLength(2);

      Dialog.destroyAll();

      expect(getAlertDialog()).toBeNull();
    });
  });
});
