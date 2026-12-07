/* eslint-disable vue/one-component-per-file -- Test-local stubs keep this regression test isolated. */
import type { SinglePage } from "@halo-dev/api-client";
import { utils } from "@halo-dev/ui-shared";
import messages from "@intlify/unplugin-vue-i18n/messages";
import { VueQueryPlugin } from "@tanstack/vue-query";
import { mount } from "@vue/test-utils";
import { createPinia, setActivePinia } from "pinia";
import { beforeEach, describe, expect, it } from "vite-plus/test";
import { defineComponent, h } from "vue";
import { createI18n } from "vue-i18n";
import { singlePageLabels } from "@/constants/labels";
import SinglePageSettingModal from "../SinglePageSettingModal.vue";

const plugins = [
  VueQueryPlugin,
  createI18n({
    legacy: false,
    locale: "en",
    messages,
  }),
];

function createSinglePage(): SinglePage {
  return {
    apiVersion: "content.halo.run/v1alpha1",
    kind: "SinglePage",
    metadata: {
      name: "test-page",
    },
    spec: {
      title: "Test page",
      slug: "test-page",
      template: "",
      cover: "",
      deleted: false,
      publish: false,
      publishTime: undefined,
      pinned: false,
      allowComment: true,
      visible: "PUBLIC",
      priority: 0,
      excerpt: {
        autoGenerate: true,
        raw: "",
      },
      htmlMetas: [],
    },
  };
}

const FormKitStub = defineComponent({
  name: "FormKit",
  setup(_, { attrs, slots }) {
    return () =>
      h(
        "div",
        {
          "data-name": attrs.name,
        },
        slots.default?.()
      );
  },
});

const VModalStub = defineComponent({
  name: "VModal",
  emits: ["close"],
  setup(_, { emit, expose, slots }) {
    expose({
      close: () => emit("close"),
    });

    return () => h("div", [slots.default?.(), slots.footer?.()]);
  },
});

const VButtonStub = defineComponent({
  name: "VButton",
  setup(_, { attrs, slots }) {
    return () => h("button", attrs, slots.default?.());
  },
});

function mountSettingModal(singlePage: SinglePage) {
  return mount(SinglePageSettingModal, {
    props: {
      singlePage,
      onlyEmit: true,
    },
    global: {
      plugins,
      stubs: {
        AnnotationsForm: true,
        FormKit: FormKitStub,
        IconRefreshLine: true,
        VButton: VButtonStub,
        VModal: VModalStub,
        VSpace: {
          template: "<div><slot /></div>",
        },
      },
    },
  });
}

describe("SinglePageSettingModal", () => {
  beforeEach(() => {
    setActivePinia(createPinia());
  });

  it("uses an outlined primary save button when publish is available", () => {
    utils.permission.setUserPermissions([]);

    const wrapper = mountSettingModal(createSinglePage());
    const saveButton = wrapper
      .findAll("button")
      .find((button) => button.text() === "Save only");

    expect(saveButton?.classes()).toContain("btn-primary");
    expect(saveButton?.classes()).toContain("btn-outline");
    expect(saveButton?.classes()).not.toContain("btn-soft");
  });

  it("uses a solid primary save button when publish is unavailable", () => {
    utils.permission.setUserPermissions([]);

    const singlePage = createSinglePage();
    singlePage.metadata.labels = {
      [singlePageLabels.PUBLISHED]: "true",
    };

    const wrapper = mountSettingModal(singlePage);
    const saveButton = wrapper
      .findAll("button")
      .find((button) => button.text() === "Save");

    expect(saveButton?.classes()).toContain("btn-primary");
    expect(saveButton?.classes()).toContain("btn-solid");
    expect(saveButton?.classes()).not.toContain("btn-soft");
  });
});
