import BasicLayout from "@console/layouts/BasicLayout.vue";
import {
  IconLockPasswordLine,
  IconShieldUser,
  IconUserSettings,
} from "@halo-dev/components";
import { definePlugin } from "@halo-dev/ui-shared";
import { markRaw } from "vue";

export default definePlugin({
  routes: [
    {
      path: "/users",
      name: "UsersRoot",
      component: BasicLayout,
      meta: {
        title: "core.user.title",
        searchable: true,
        permissions: ["system:users:view"],
        menu: {
          name: /* @x18n-key */ "core.sidebar.menu.items.users",
          group: "system",
          icon: markRaw(IconUserSettings),
          priority: 1,
          mobile: true,
          manualExpand: true,
        },
      },
      children: [
        {
          path: "",
          name: "Users",
          component: () => import("./UserList.vue"),
        },
        {
          path: "roles",
          children: [
            {
              path: "",
              name: "Roles",
              component: () => import("../roles/RoleList.vue"),
              meta: {
                title: "core.role.title",
                searchable: true,
                permissions: ["system:roles:view"],
                menu: {
                  name: /* @x18n-key */ "core.sidebar.menu.items.user_roles",
                  group: "system",
                  icon: markRaw(IconShieldUser),
                  priority: 1,
                  mobile: false,
                },
              },
            },
            {
              path: ":name",
              name: "RoleDetail",
              component: () => import("../roles/RoleDetail.vue"),
              meta: {
                title: "core.role.detail.title",
                permissions: ["system:roles:view"],
              },
            },
          ],
        },
        {
          path: "auth-providers",
          children: [
            {
              path: "",
              name: "AuthProviders",
              component: () => import("../auth-providers/AuthProviders.vue"),
              meta: {
                title: "core.identity_authentication.title",
                searchable: true,
                permissions: ["*"],
                menu: {
                  name: /* @x18n-key */ "core.sidebar.menu.items.identity_authentication",
                  group: "system",
                  icon: markRaw(IconLockPasswordLine),
                  priority: 2,
                  mobile: false,
                },
              },
            },
            {
              path: ":name",
              name: "AuthProviderDetail",
              component: () =>
                import("../auth-providers/AuthProviderDetail.vue"),
              meta: {
                title:
                  /* @x18n-key */ "core.identity_authentication.detail.title",
                permissions: ["*"],
              },
            },
          ],
        },
        {
          path: ":name",
          name: "UserDetail",
          component: () => import("./UserDetail.vue"),
          meta: {
            title: /* @x18n-key */ "core.user.detail.title",
          },
        },
      ],
    },
  ],
});
