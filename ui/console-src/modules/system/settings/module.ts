import BasicLayout from "@console/layouts/BasicLayout.vue";
import { IconSettings } from "@halo-dev/components";
import { definePlugin } from "@halo-dev/ui-shared";
import { markRaw } from "vue";

export default definePlugin({
  components: {},
  routes: [
    {
      path: "/settings",
      name: "SettingsRoot",
      component: BasicLayout,
      meta: {
        title: "core.setting.title",
        // The page edits system config maps, which only super admins may read
        // or write.
        permissions: ["*"],
        menu: {
          name: /* @x18n-key */ "core.sidebar.menu.items.settings",
          group: "system",
          icon: markRaw(IconSettings),
          priority: 2,
        },
      },
      children: [
        {
          path: "",
          name: "SystemSetting",
          component: () => import("./SystemSettings.vue"),
        },
        {
          path: "code-injection",
          name: "SystemSettingCodeInjection",
          component: () => import("./SystemSettingCodeInjection.vue"),
          meta: {
            title: /* @x18n-key */ "core.setting.sections.code_injection.title",
          },
        },
        {
          path: "ui-themes",
          name: "SystemSettingUIThemes",
          component: () => import("./UIThemes.vue"),
          meta: {
            title: /* @x18n-key */ "core.setting.sections.ui_theme.title",
            permissions: ["system:uithemes:manage"],
          },
        },
        {
          path: "notifiers/:name",
          name: "SystemSettingNotifier",
          component: () => import("./SystemSettingNotifier.vue"),
          meta: {
            title: /* @x18n-key */ "core.setting.sections.notification.title",
            permissions: ["system:notifier:configuration"],
          },
        },
      ],
    },
  ],
});
