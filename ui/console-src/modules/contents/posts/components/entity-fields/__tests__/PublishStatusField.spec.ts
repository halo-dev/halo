import type { ListedPost } from "@halo-dev/api-client";
import messages from "@intlify/unplugin-vue-i18n/messages";
import { mount } from "@vue/test-utils";
import { describe, expect, it } from "vite-plus/test";
import { defineComponent, h } from "vue";
import { createI18n } from "vue-i18n";
import { postLabels } from "@/constants/labels";
import PublishStatusField from "../PublishStatusField.vue";
import TitleField from "../TitleField.vue";

const i18n = createI18n({
  legacy: false,
  locale: "en",
  messages,
});

const RouterLinkStub = defineComponent({
  name: "RouterLink",
  props: {
    to: {
      type: [String, Object],
      required: true,
    },
  },
  setup(props, { attrs, slots }) {
    return () =>
      h(
        "a",
        {
          ...attrs,
          "data-to": JSON.stringify(props.to),
        },
        slots.default?.()
      );
  },
});

function createListedPost(options?: {
  published?: boolean;
  publish?: boolean;
  inProgress?: boolean;
}): ListedPost {
  return {
    post: {
      apiVersion: "content.halo.run/v1alpha1",
      kind: "Post",
      metadata: {
        name: "post-1",
        labels: {
          [postLabels.PUBLISHED]: options?.published ? "true" : "false",
        },
      },
      spec: {
        title: "Hello Halo",
        slug: "hello-halo",
        deleted: false,
        publish: options?.publish ?? false,
        pinned: false,
        allowComment: true,
        visible: "PUBLIC",
        priority: 0,
        excerpt: { autoGenerate: true },
      },
      status: {
        inProgress: options?.inProgress ?? false,
        permalink: "/archives/hello-halo",
      },
    },
    categories: [],
    tags: [],
    contributors: [],
    stats: {
      visit: 10,
      totalComment: 0,
      approvedComment: 0,
    },
  } as ListedPost;
}

describe("Post PublishStatusField & TitleField", () => {
  it("shows unpublished changes tag only for published posts with inProgress changes", () => {
    const wrapper = mount(PublishStatusField, {
      props: {
        post: createListedPost({ published: true, inProgress: true }),
      },
      global: {
        plugins: [i18n],
        stubs: {
          RouterLink: RouterLinkStub,
        },
      },
    });

    expect(wrapper.text()).toContain("Published");
    const tag = wrapper.find(".tag-wrapper");
    expect(tag.exists()).toBe(true);
    expect(tag.text()).toBe("Unpublished changes");
    expect(tag.classes()).toContain("tag-info");
    expect(tag.classes()).toContain("tag-soft");
    expect(tag.find(".tag-dot-indicator").exists()).toBe(true);

    const link = wrapper.find("a[data-to]");
    expect(link.exists()).toBe(true);
    expect(link.attributes("aria-label")).toBe(
      "There is content that has been saved but not yet published."
    );
    expect(JSON.parse(link.attributes("data-to") || "{}")).toEqual({
      name: "PostEditor",
      query: { name: "post-1" },
    });
  });

  it("hides unpublished changes tag for draft posts even when inProgress is true", () => {
    const wrapper = mount(PublishStatusField, {
      props: {
        post: createListedPost({ published: false, inProgress: true }),
      },
      global: {
        plugins: [i18n],
        stubs: {
          RouterLink: RouterLinkStub,
        },
      },
    });

    expect(wrapper.text()).toContain("Draft");
    expect(wrapper.find(".tag-wrapper").exists()).toBe(false);
    expect(wrapper.find(".status-dot-wrapper").exists()).toBe(false);
  });

  it("hides unpublished changes tag for published posts without inProgress changes", () => {
    const wrapper = mount(PublishStatusField, {
      props: {
        post: createListedPost({ published: true, inProgress: false }),
      },
      global: {
        plugins: [i18n],
        stubs: {
          RouterLink: RouterLinkStub,
        },
      },
    });

    expect(wrapper.text()).toContain("Published");
    expect(wrapper.find(".tag-wrapper").exists()).toBe(false);
  });

  it("prioritizes publishing status dot while publishing", () => {
    const wrapper = mount(PublishStatusField, {
      props: {
        post: createListedPost({
          published: false,
          publish: true,
          inProgress: true,
        }),
      },
      global: {
        plugins: [i18n],
        stubs: {
          RouterLink: RouterLinkStub,
        },
      },
    });

    expect(wrapper.find(".status-dot-wrapper").exists()).toBe(true);
    expect(wrapper.find(".tag-wrapper").exists()).toBe(false);
  });

  it("does not render a status dot next to the title", () => {
    const wrapper = mount(TitleField, {
      props: {
        post: createListedPost({ published: true, inProgress: true }),
      },
      global: {
        plugins: [i18n],
        stubs: {
          RouterLink: RouterLinkStub,
          SubjectQueryCommentListModal: true,
          PostTag: true,
        },
      },
    });

    expect(wrapper.find(".status-dot-wrapper").exists()).toBe(false);
  });
});
