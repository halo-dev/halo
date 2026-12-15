/* eslint-disable vue/one-component-per-file -- Test-local stubs keep this regression test isolated. */
import type { Post } from "@halo-dev/api-client";
import { utils } from "@halo-dev/ui-shared";
import messages from "@intlify/unplugin-vue-i18n/messages";
import { VueQueryPlugin } from "@tanstack/vue-query";
import { mount } from "@vue/test-utils";
import { createPinia, setActivePinia } from "pinia";
import { beforeEach, describe, expect, it, vi } from "vite-plus/test";
import { defineComponent, h, nextTick } from "vue";
import { createI18n } from "vue-i18n";
import { postLabels } from "@/constants/labels";
import PostSettingModal from "../PostSettingModal.vue";

const plugins = [
  VueQueryPlugin,
  createI18n({
    legacy: false,
    locale: "en",
    messages,
  }),
];

function createPost(): Post {
  return {
    apiVersion: "content.halo.run/v1alpha1",
    kind: "Post",
    metadata: {
      name: "test-post",
      annotations: {
        "content.halo.run/existing": "existing",
      },
    },
    spec: {
      title: "Test post",
      slug: "test-post",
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
      categories: [],
      tags: [],
      htmlMetas: [],
    },
  };
}

function createAnnotationsFormStub(handleSubmit: () => void) {
  return defineComponent({
    name: "AnnotationsForm",
    setup(_, { expose }) {
      expose({
        handleSubmit,
        specFormInvalid: false,
        customFormInvalid: false,
        annotations: {
          "content.halo.run/description": "from-setting-form",
        },
        customAnnotations: {
          "custom.halo.run/field": "custom-value",
        },
      });

      return () => h("div");
    },
  });
}

const FormKitStub = defineComponent({
  name: "FormKit",
  setup(_, { attrs, slots }) {
    return () =>
      h(
        "div",
        {
          "data-name": attrs.name,
          "data-model-value": attrs.modelValue,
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

function mountSettingModal(post: Post) {
  return mount(PostSettingModal, {
    props: {
      post,
      onlyEmit: true,
    },
    global: {
      plugins,
      stubs: {
        AnnotationsForm: createAnnotationsFormStub(vi.fn()),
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

describe("PostSettingModal", () => {
  beforeEach(() => {
    setActivePinia(createPinia());
  });

  it("should render", () => {
    utils.permission.setUserPermissions([]);
    const wrapper = mount(
      {
        components: {
          PostSettingModal,
        },
        template: `<PostSettingModal></PostSettingModal>`,
      },
      {
        global: {
          plugins,
        },
      }
    );
    expect(wrapper).toBeDefined();
  });

  it("shows the priority input only when the post is pinned", async () => {
    utils.permission.setUserPermissions([]);

    const post = createPost();
    post.spec.priority = 5;

    const wrapper = mountSettingModal(post);

    expect(wrapper.find('[data-name="priority"]').exists()).toBe(false);

    wrapper.vm.$.setupState.formState.spec.pinned = true;
    await nextTick();

    const priorityInput = wrapper.find('[data-name="priority"]');
    expect(priorityInput.exists()).toBe(true);
    expect(priorityInput.attributes("data-model-value")).toBe("5");
  });

  it("fills an empty priority with 0 on blur", async () => {
    utils.permission.setUserPermissions([]);

    const post = createPost();
    post.spec.pinned = true;
    post.spec.priority = 5;

    const wrapper = mountSettingModal(post);
    wrapper.vm.$.setupState.formState.spec.priority = undefined;
    await nextTick();

    await wrapper.find('[data-name="priority"]').trigger("blur");
    await nextTick();

    expect(wrapper.vm.$.setupState.formState.spec.priority).toBe(0);
    expect(
      wrapper.find('[data-name="priority"]').attributes("data-model-value")
    ).toBe("0");
  });

  it("defaults an empty priority to 0 before emitting save or publish", async () => {
    utils.permission.setUserPermissions([]);

    for (const [handler, event] of [
      ["handleSave", "saved"],
      ["handlePublish", "published"],
    ] as const) {
      const post = createPost();
      post.spec.pinned = true;
      post.spec.priority = undefined;

      const wrapper = mountSettingModal(post);
      await (wrapper.vm.$.setupState[handler] as () => Promise<void>)();

      const emittedPost = wrapper.emitted(event)?.[0]?.[0] as Post;
      expect(emittedPost.spec.priority).toBe(0);
    }
  });

  it("merges annotation form state before emitting direct publish", async () => {
    utils.permission.setUserPermissions([]);
    const handleSubmit = vi.fn();

    const wrapper = mount(PostSettingModal, {
      props: {
        post: createPost(),
        onlyEmit: true,
      },
      global: {
        plugins,
        stubs: {
          AnnotationsForm: createAnnotationsFormStub(handleSubmit),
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

    await (wrapper.vm.$.setupState.handlePublish as () => Promise<void>)();

    expect(handleSubmit).toHaveBeenCalledOnce();

    const publishedPost = wrapper.emitted("published")?.[0]?.[0] as Post;
    expect(publishedPost.metadata.annotations).toEqual({
      "content.halo.run/description": "from-setting-form",
      "custom.halo.run/field": "custom-value",
    });
  });

  it("uses an outlined primary save button and labels it 'Save only' when publish is available", () => {
    utils.permission.setUserPermissions([]);

    const wrapper = mountSettingModal(createPost());
    const buttonTexts = wrapper
      .findAll("button")
      .map((button) => button.text());
    const saveButton = wrapper
      .findAll("button")
      .find((button) => button.text() === "Save only");

    expect(buttonTexts).toContain("Save only");
    expect(saveButton?.classes()).toContain("btn-primary");
    expect(saveButton?.classes()).toContain("btn-outline");
    expect(saveButton?.classes()).not.toContain("btn-soft");
  });

  it("uses a solid primary save button and labels it 'Save' when publish is unavailable", () => {
    utils.permission.setUserPermissions([]);

    const post = createPost();
    post.metadata.labels = {
      [postLabels.PUBLISHED]: "true",
    };

    const wrapper = mountSettingModal(post);
    const buttonTexts = wrapper
      .findAll("button")
      .map((button) => button.text());
    const saveButton = wrapper
      .findAll("button")
      .find((button) => button.text() === "Save");

    expect(buttonTexts).toContain("Save");
    expect(buttonTexts).not.toContain("Save only");
    expect(saveButton?.classes()).toContain("btn-primary");
    expect(saveButton?.classes()).toContain("btn-solid");
    expect(saveButton?.classes()).not.toContain("btn-soft");
  });
});
