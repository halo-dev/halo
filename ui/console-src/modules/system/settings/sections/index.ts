import { markRaw } from "vue";
import RiArticleLine from "~icons/ri/article-line";
import RiChat3Line from "~icons/ri/chat-3-line";
import RiCodeSSlashLine from "~icons/ri/code-s-slash-line";
import RiFolderImageLine from "~icons/ri/folder-image-line";
import RiGlobalLine from "~icons/ri/global-line";
import RiNotification3Line from "~icons/ri/notification-3-line";
import RiRouteLine from "~icons/ri/route-line";
import RiSearchEyeLine from "~icons/ri/search-eye-line";
import RiUserSettingsLine from "~icons/ri/user-settings-line";
import AttachmentSummary from "./AttachmentSummary.vue";
import BasicSummary from "./BasicSummary.vue";
import CodeInjectionSummary from "./CodeInjectionSummary.vue";
import NotificationSection from "./NotificationSection.vue";
import { transformRouteRulesSchema } from "./permalink";
import PostSummary from "./PostSummary.vue";
import RouteRulesSummary from "./RouteRulesSummary.vue";
import SeoSummary from "./SeoSummary.vue";
import type { SettingSectionCategory, SettingSectionDefinition } from "./types";
import UserSummary from "./UserSummary.vue";

/**
 * Navigation groups of the system settings page. Groups without a definition
 * fall into `other`.
 */
export const settingSectionCategories: SettingSectionCategory[] = [
  {
    id: "site",
    label: /* @x18n-key */ "core.setting.categories.site",
    priority: 10,
  },
  {
    id: "content",
    label: /* @x18n-key */ "core.setting.categories.content",
    priority: 20,
  },
  {
    id: "user",
    label: /* @x18n-key */ "core.setting.categories.user",
    priority: 30,
  },
  {
    id: "other",
    label: /* @x18n-key */ "core.setting.categories.other",
    priority: 1000,
  },
];

/**
 * Presentation of the known sections. To customize a new group of
 * `system-setting.yaml`, add a definition here; without one the group is
 * still listed with a generic summary and editor.
 */
export const settingSectionDefinitions: SettingSectionDefinition[] = [
  {
    id: "basic",
    title: /* @x18n-key */ "core.setting.sections.basic.title",
    icon: markRaw(RiGlobalLine),
    category: "site",
    priority: 10,
    summary: markRaw(BasicSummary),
    summaryFields: ["title", "subtitle", "logo", "favicon", "language"],
  },
  {
    id: "seo",
    title: /* @x18n-key */ "core.setting.sections.seo.title",
    icon: markRaw(RiSearchEyeLine),
    category: "site",
    priority: 20,
    summary: markRaw(SeoSummary),
    summaryFields: ["blockSpiders", "keywords", "description"],
    livePreview: true,
  },
  {
    id: "routeRules",
    title: /* @x18n-key */ "core.setting.sections.route_rules.title",
    icon: markRaw(RiRouteLine),
    category: "site",
    priority: 30,
    keywords: [/* @x18n-key */ "core.setting.sections.route_rules.keywords"],
    summary: markRaw(RouteRulesSummary),
    summaryFields: [
      "disableThemePreview",
      "categories",
      "tags",
      "archives",
      "post",
    ],
    transformSchema: transformRouteRulesSchema,
  },
  {
    id: "codeInjection",
    title: /* @x18n-key */ "core.setting.sections.code_injection.title",
    icon: markRaw(RiCodeSSlashLine),
    category: "site",
    priority: 40,
    keywords: [/* @x18n-key */ "core.setting.sections.code_injection.keywords"],
    summary: markRaw(CodeInjectionSummary),
    summaryFields: ["globalHead", "contentHead", "footer"],
    editRoute: { name: "SystemSettingCodeInjection" },
  },
  {
    id: "post",
    title: /* @x18n-key */ "core.setting.sections.post.title",
    icon: markRaw(RiArticleLine),
    category: "content",
    priority: 10,
    summary: markRaw(PostSummary),
    summaryFields: [
      "postPageSize",
      "archivePageSize",
      "categoryPageSize",
      "tagPageSize",
      "authorPageSize",
      "slugGenerationStrategy",
    ],
  },
  {
    id: "comment",
    title: /* @x18n-key */ "core.setting.sections.comment.title",
    icon: markRaw(RiChat3Line),
    category: "content",
    priority: 20,
    instant: true,
  },
  {
    id: "attachment",
    title: /* @x18n-key */ "core.setting.sections.attachment.title",
    icon: markRaw(RiFolderImageLine),
    category: "content",
    priority: 30,
    summary: markRaw(AttachmentSummary),
    summaryFields: ["console", "uc", "avatar"],
  },
  {
    id: "user",
    title: /* @x18n-key */ "core.setting.sections.user.title",
    icon: markRaw(RiUserSettingsLine),
    category: "user",
    priority: 10,
    summary: markRaw(UserSummary),
    summaryFields: [
      "allowRegistration",
      "mustVerifyEmailOnRegistration",
      "protectedUsernames",
      "defaultRole",
      "requiredAgreementPages",
    ],
  },
  {
    id: "notification",
    title: /* @x18n-key */ "core.setting.sections.notification.title",
    icon: markRaw(RiNotification3Line),
    category: "user",
    priority: 20,
    keywords: [/* @x18n-key */ "core.setting.sections.notification.keywords"],
    permissions: ["system:notifier:configuration"],
    component: markRaw(NotificationSection),
  },
];
