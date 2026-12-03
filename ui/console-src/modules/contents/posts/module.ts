import BasicLayout from "@console/layouts/BasicLayout.vue";
import BlankLayout from "@console/layouts/BlankLayout.vue";
import { IconBookRead, IconDeleteBin } from "@halo-dev/components";
import { definePlugin } from "@halo-dev/ui-shared";
import { markRaw } from "vue";
import IconNodeTree from "~icons/ri/node-tree";
import IconTag from "~icons/ri/price-tag-3-line";

export default definePlugin({
  routes: [
    {
      path: "/posts",
      name: "PostsRoot",
      component: BasicLayout,
      meta: {
        title: "core.post.title",
        searchable: true,
        permissions: ["system:posts:view"],
        menu: {
          name: /* @x18n-key */ "core.sidebar.menu.items.posts",
          group: "content",
          icon: markRaw(IconBookRead),
          priority: 0,
          mobile: true,
          manualExpand: true,
        },
      },
      children: [
        {
          path: "",
          name: "Posts",
          component: () => import("./PostList.vue"),
        },
        {
          path: "deleted",
          name: "DeletedPosts",
          component: () => import("./DeletedPostList.vue"),
          meta: {
            title: "core.deleted_post.title",
            searchable: true,
            permissions: ["system:posts:view"],
            menu: {
              name: /* @x18n-key */ "core.sidebar.menu.items.post_recycle_bin",
              group: "content",
              icon: markRaw(IconDeleteBin),
              priority: 3,
              mobile: false,
            },
          },
        },
        {
          path: "editor",
          name: "PostEditor",
          component: () => import("./PostEditor.vue"),
          meta: {
            title: /* @x18n-key */ "core.post_editor.title",
            searchable: true,
            hideFooter: true,
            permissions: ["system:posts:manage"],
          },
        },
        {
          path: "categories",
          component: BlankLayout,
          children: [
            {
              path: "",
              name: "Categories",
              component: () => import("./categories/CategoryList.vue"),
              meta: {
                title: "core.post_category.title",
                searchable: true,
                permissions: ["system:posts:view"],
                menu: {
                  name: /* @x18n-key */ "core.sidebar.menu.items.post_categories",
                  group: "content",
                  icon: markRaw(IconNodeTree),
                  priority: 1,
                  mobile: false,
                },
              },
            },
          ],
        },
        {
          path: "tags",
          component: BlankLayout,
          children: [
            {
              path: "",
              name: "Tags",
              component: () => import("./tags/TagList.vue"),
              meta: {
                title: "core.post_tag.title",
                searchable: true,
                permissions: ["system:posts:view"],
                menu: {
                  name: /* @x18n-key */ "core.sidebar.menu.items.post_tags",
                  group: "content",
                  icon: markRaw(IconTag),
                  priority: 2,
                  mobile: false,
                },
              },
            },
          ],
        },
      ],
    },
    {
      path: "/posts/snapshots",
      name: "PostSnapshots",
      component: () => import("./PostSnapshots.vue"),
      meta: {
        title: /* @x18n-key */ "core.post_snapshots.title",
        searchable: false,
        hideFooter: true,
        permissions: ["system:posts:manage"],
      },
    },
  ],
});
