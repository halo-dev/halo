import BasicLayout from "@console/layouts/BasicLayout.vue";
import { IconDeleteBin, IconPages } from "@halo-dev/components";
import { definePlugin } from "@halo-dev/ui-shared";
import { markRaw } from "vue";

export default definePlugin({
  routes: [
    {
      path: "/single-pages",
      name: "SinglePagesRoot",
      component: BasicLayout,
      meta: {
        title: "core.page.title",
        searchable: true,
        permissions: ["system:singlepages:view"],
        menu: {
          name: /* @x18n-key */ "core.sidebar.menu.items.single_pages",
          group: "content",
          icon: markRaw(IconPages),
          priority: 1,
          manualExpand: true,
        },
      },
      children: [
        {
          path: "",
          name: "SinglePages",
          component: () => import("./SinglePageList.vue"),
        },
        {
          path: "deleted",
          name: "DeletedSinglePages",
          component: () => import("./DeletedSinglePageList.vue"),
          meta: {
            title: "core.deleted_page.title",
            searchable: true,
            permissions: ["system:singlepages:view"],
            menu: {
              name: /* @x18n-key */ "core.sidebar.menu.items.single_page_recycle_bin",
              group: "content",
              icon: markRaw(IconDeleteBin),
              priority: 1,
              mobile: false,
            },
          },
        },
        {
          path: "editor",
          name: "SinglePageEditor",
          component: () => import("./SinglePageEditor.vue"),
          meta: {
            title: /* @x18n-key */ "core.page_editor.title",
            searchable: true,
            hideFooter: true,
            permissions: ["system:singlepages:manage"],
          },
        },
      ],
    },
    {
      path: "/single-pages/snapshots",
      name: "SinglePageSnapshots",
      component: () => import("./SinglePageSnapshots.vue"),
      meta: {
        title: /* @x18n-key */ "core.page_snapshots.title",
        searchable: false,
        hideFooter: true,
        permissions: ["system:singlepages:manage"],
      },
    },
  ],
});
