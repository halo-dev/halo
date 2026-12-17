import type { ListedSinglePage } from "@halo-dev/api-client";
import messages from "@intlify/unplugin-vue-i18n/messages";
import { mount } from "@vue/test-utils";
import { describe, expect, it } from "vite-plus/test";
import { defineComponent, h } from "vue";
import { createI18n } from "vue-i18n";
import { singlePageLabels } from "@/constants/labels";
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

function createListedSinglePage(options?: {
  published?: boolean;
  publish?: boolean;
  inProgress?: boolean;
  headSnapshot?: string;
  releaseSnapshot?: string;
}): ListedSinglePage {
  return {
    page: {
      apiVersion: "content.halo.run/v1alpha1",
      kind: "SinglePage",
      metadata: {
        name: "page-1",
        labels: {
          [singlePageLabels.PUBLISHED]: options?.published ? "true" : "false",
        },
      },
      spec: {
        title: "About",
        slug: "about",
        deleted: false,
        publish: options?.publish ?? false,
        pinned: false,
        allowComment: true,
        visible: "PUBLIC",
        priority: 0,
        excerpt: { autoGenerate: true },
        headSnapshot: options?.headSnapshot ?? "snap-2",
        releaseSnapshot: options?.releaseSnapshot ?? "snap-1",
      },
      status: {
        inProgress: options?.inProgress ?? false,
        permalink: "/about",
      },
    },
    contributors: [],
    stats: {
      visit: 0,
      totalComment: 0,
      approvedComment: 0,
    },
  } as ListedSinglePage;
}

describe("SinglePage PublishStatusField & TitleField", () => {
  it("shows unpublished changes tag only for published pages with inProgress changes", () => {
    const wrapper = mount(PublishStatusField, {
      props: {
        singlePage: createListedSinglePage({
          published: true,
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

    expect(wrapper.text()).toContain("Published");
    const tag = wrapper.find(".tag-wrapper");
    expect(tag.exists()).toBe(true);
    expect(tag.text()).toBe("Unpublished changes");
    expect(tag.classes()).toContain("tag-info");
    expect(tag.classes()).toContain("tag-soft");
    expect(tag.find(".tag-dot-indicator").exists()).toBe(true);

    const link = wrapper.find("a[data-to]");
    expect(link.attributes("aria-label")).toBe(
      "There is content that has been saved but not yet published."
    );
    expect(JSON.parse(link.attributes("data-to") || "{}")).toEqual({
      name: "SinglePageEditor",
      query: { name: "page-1" },
    });
  });

  it("hides unpublished changes tag for draft pages even when inProgress is true", () => {
    const wrapper = mount(PublishStatusField, {
      props: {
        singlePage: createListedSinglePage({
          published: false,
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

    expect(wrapper.text()).toContain("Draft");
    expect(wrapper.find(".tag-wrapper").exists()).toBe(false);
    expect(wrapper.find(".status-dot-wrapper").exists()).toBe(false);
  });

  it("shows publishing status dot when releaseSnapshot equals headSnapshot and inProgress is true", () => {
    const wrapper = mount(PublishStatusField, {
      props: {
        singlePage: createListedSinglePage({
          published: true,
          inProgress: true,
          headSnapshot: "snap-1",
          releaseSnapshot: "snap-1",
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
        singlePage: createListedSinglePage({
          published: true,
          inProgress: true,
        }),
      },
      global: {
        plugins: [i18n],
        stubs: {
          RouterLink: RouterLinkStub,
          SubjectQueryCommentListModal: true,
        },
      },
    });

    expect(wrapper.find(".status-dot-wrapper").exists()).toBe(false);
  });
});
