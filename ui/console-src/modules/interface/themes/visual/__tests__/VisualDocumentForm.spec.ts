import { defaultConfig, plugin as formKitPlugin } from "@formkit/vue";
import { flushPromises, mount } from "@vue/test-utils";
import { afterEach, describe, expect, it, vi } from "vite-plus/test";
import VisualDocumentForm from "../components/VisualDocumentForm.vue";
import type { VisualField } from "../types";

const fields: VisualField[] = [
  { $formkit: "text", name: "title", label: "Title" },
  { $formkit: "text", name: "subtitle", label: "Subtitle" },
];

const cleanups: Array<() => void> = [];

afterEach(() => {
  cleanups.splice(0).forEach((cleanup) => cleanup());
});

function mountForm() {
  const wrapper = mount(VisualDocumentForm, {
    props: {
      formId: "visual-section-one",
      fields,
      settings: { title: "Hello", subtitle: "World" },
      externalRevision: 0,
    },
    global: {
      plugins: [[formKitPlugin, defaultConfig()]],
    },
  });
  cleanups.push(() => wrapper.unmount());
  return wrapper;
}

describe("VisualDocumentForm", () => {
  it("writes input changes back without leaking schema internals", async () => {
    const wrapper = mountForm();
    await flushPromises();
    expect(wrapper.emitted("update:settings")).toBeUndefined();

    const input = wrapper.get("input[name='title']");
    expect((input.element as HTMLInputElement).value).toBe("Hello");
    await input.setValue("Updated");
    await flushPromises();

    await vi.waitFor(() =>
      expect(wrapper.emitted("update:settings")).toBeTruthy()
    );
    const emitted = wrapper.emitted("update:settings");
    expect(emitted?.at(-1)?.[0]).toMatchObject({ title: "Updated" });
    expect(emitted?.at(-1)?.[0]).not.toHaveProperty("slots");
  });

  it("reloads values when the editor revision changes", async () => {
    const wrapper = mountForm();
    await flushPromises();

    await wrapper.setProps({
      externalRevision: 1,
      settings: { title: "From undo", subtitle: "Restored" },
    });
    await flushPromises();

    expect(
      (wrapper.get("input[name='title']").element as HTMLInputElement).value
    ).toBe("From undo");
  });

  it("reloads values when the form switches to another section", async () => {
    const wrapper = mountForm();
    await flushPromises();

    await wrapper.setProps({
      formId: "visual-section-two",
      settings: { title: "Second section", subtitle: "Another" },
    });
    await flushPromises();

    expect(
      (wrapper.get("input[name='title']").element as HTMLInputElement).value
    ).toBe("Second section");
  });

  it("does not fall back to a native form submission", async () => {
    const submit = vi
      .spyOn(HTMLFormElement.prototype, "submit")
      .mockImplementation(() => {});
    const wrapper = mountForm();
    await flushPromises();

    await wrapper.get("form").trigger("submit");
    await flushPromises();

    expect(submit).not.toHaveBeenCalled();
    submit.mockRestore();
  });
});
