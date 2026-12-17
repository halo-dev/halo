import type { ListedPost } from "@halo-dev/api-client";
import messages from "@intlify/unplugin-vue-i18n/messages";
import { VueQueryPlugin } from "@tanstack/vue-query";
import { mount } from "@vue/test-utils";
import { describe, expect, it } from "vite-plus/test";
import { defineComponent, h } from "vue";
import { createI18n } from "vue-i18n";
import { postLabels } from "@/constants/labels";
import PostListItem from "../PostListItem.vue";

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
        name: "uc-post-1",
        labels: {
          [postLabels.PUBLISHED]: options?.published ? "true" : "false",
        },
      },
      spec: {
        title: "UC Post",
        slug: "uc-post",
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
        permalink: "/archives/uc-post",
      },
    },
    categories: [],
    tags: [],
    contributors: [],
    stats: {
      visit: 0,
      totalComment: 0,
      approvedComment: 0,
    },
  } as ListedPost;
}

function mountItem(post: ListedPost) {
  return mount(PostListItem, {
    props: { post },
    global: {
      plugins: [VueQueryPlugin, i18n],
      directives: {
        tooltip: () => undefined,
      },
      stubs: {
        RouterLink: RouterLinkStub,
        PostContributorList: true,
        PostTag: true,
        StatusDotField: true,
        HasPermission: { template: "<div><slot /></div>" },
        VDropdownDivider: true,
        VDropdownItem: true,
      },
    },
  });
}

describe("UC PostListItem unpublished changes indicator", () => {
  it("renders unpublished changes tag in status field for published posts with inProgress changes", () => {
    const wrapper = mountItem(
      createListedPost({ published: true, inProgress: true })
    );

    expect(wrapper.find(".status-dot-wrapper").exists()).toBe(false);
    const tag = wrapper.find(".tag-wrapper");
    expect(tag.exists()).toBe(true);
    expect(tag.text()).toBe("Unpublished changes");
    expect(tag.classes()).toContain("tag-info");
    expect(tag.classes()).toContain("tag-soft");
    expect(tag.find(".tag-dot-indicator").exists()).toBe(true);
  });

  it("does not render unpublished changes tag or status dot for draft posts", () => {
    const wrapper = mountItem(
      createListedPost({ published: false, inProgress: true })
    );

    expect(wrapper.find(".status-dot-wrapper").exists()).toBe(false);
    expect(wrapper.find(".tag-wrapper").exists()).toBe(false);
  });
});
