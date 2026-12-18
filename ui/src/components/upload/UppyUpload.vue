<script lang="ts" setup>
import { Toast } from "@halo-dev/components";
import type { Restrictions } from "@uppy/core";
import Uppy from "@uppy/core";
import "@uppy/core/css/style.css";
import "@uppy/dashboard/css/style.css";
import ImageEditor from "@uppy/image-editor";
import "@uppy/image-editor/css/style.min.css";
import en_US from "@uppy/locales/lib/en_US";
import es_ES from "@uppy/locales/lib/es_ES";
import zh_CN from "@uppy/locales/lib/zh_CN";
import zh_TW from "@uppy/locales/lib/zh_TW";
import Dashboard from "@uppy/vue/dashboard";
import XHRUpload from "@uppy/xhr-upload";
import objectHash from "object-hash";
import { computed, h, markRaw, onUnmounted, watch } from "vue";
import { i18n } from "@/locales";
import type { ProblemDetail } from "@/setup/setupApiClient";
import { createHTMLContentModal } from "@/utils/modal";
import type {
  UppyUploadErrorResponse,
  UppyUploadFile,
  UppyUploadRestrictions,
  UppyUploadSuccessResponse,
} from "./types";

const props = withDefaults(
  defineProps<{
    restrictions?: UppyUploadRestrictions;
    meta?: Record<string, unknown>;
    autoProceed?: boolean;
    allowedMetaFields?: string[];
    endpoint: string;
    name?: string;
    note?: string;
    method?: "GET" | "POST" | "PUT" | "HEAD" | "get" | "post" | "put" | "head";
    disabled?: boolean;
    width?: string;
    height?: string;
    doneButtonHandler?: () => void;
    allowFileNameEditing?: boolean;
  }>(),
  {
    restrictions: undefined,
    meta: undefined,
    autoProceed: false,
    allowedMetaFields: undefined,
    name: "file",
    note: undefined,
    method: "post",
    disabled: false,
    width: "750px",
    height: "550px",
    doneButtonHandler: undefined,
    allowFileNameEditing: false,
  }
);

const emit = defineEmits<{
  (event: "uploaded", response: UppyUploadSuccessResponse): void;
  (
    event: "error",
    file: UppyUploadFile | undefined,
    response: UppyUploadErrorResponse | undefined
  ): void;
}>();

const locales = {
  en: en_US,
  es: es_ES,
  zh: zh_CN,
  "en-US": en_US,
  "zh-CN": zh_CN,
  "zh-TW": zh_TW,
};

function getUppyLocale(locale: string) {
  return locales[locale] || locales[locale.split("-")[0]] || locales.en;
}

const defaultRestrictions: Restrictions = {
  maxFileSize: null,
  minFileSize: null,
  maxTotalFileSize: null,
  maxNumberOfFiles: null,
  minNumberOfFiles: null,
  allowedFileTypes: null,
  requiredMetaFields: [],
};

function getRestrictions() {
  if (!props.allowFileNameEditing) {
    return props.restrictions;
  }

  return {
    ...props.restrictions,
    requiredMetaFields: [
      ...new Set([...(props.restrictions?.requiredMetaFields || []), "name"]),
    ],
  };
}

const fileNameMetaFields = computed(() =>
  props.allowFileNameEditing
    ? [
        {
          id: "name",
          name: i18n.global.t("core.components.uppy_upload.fields.file_name"),
        },
      ]
    : []
);

const uppy = markRaw(
  new Uppy<Record<string, unknown>, Record<string, unknown>>({
    locale: getUppyLocale(i18n.global.locale.value),
    meta: props.meta,
    restrictions: getRestrictions(),
    autoProceed: props.autoProceed,
  })
    .use(XHRUpload, {
      endpoint: `${props.endpoint}`,
      allowedMetaFields: props.allowedMetaFields,
      withCredentials: true,
      formData: true,
      fieldName: props.name,
      method: props.method,
      limit: 5,
      timeout: 0,
      // Uppy 3's XHRUpload failed after the first request. Uppy 5 retries
      // failed requests by default, so keep the existing upload behavior.
      shouldRetry: () => false,
      getResponseData: async (response) => {
        try {
          return JSON.parse(response.responseText);
        } catch (_) {
          // Uppy 3 accepted empty and non-JSON successful responses.
          return {};
        }
      },
      onAfterResponse: async (response) => {
        if (response.status < 200 || response.status >= 300) {
          throw getUploadError(response);
        }
      },
    })
    .use(ImageEditor)
);

function getErrorResponse(
  response: XMLHttpRequest | undefined
): UppyUploadErrorResponse | undefined {
  if (!response || response.status === 0) {
    return undefined;
  }

  let body: unknown = {};

  try {
    body = JSON.parse(response.responseText);
  } catch (_) {
    // Keep the Uppy 3 error event contract, which used an empty object when
    // the response body was not JSON.
  }

  return {
    status: response.status,
    body,
  };
}

function getUploadError(response: XMLHttpRequest) {
  try {
    const body = JSON.parse(response.responseText);
    if (typeof body === "object" && body) {
      const { title, detail } = body as ProblemDetail;
      const message = [title, detail].filter(Boolean).join(": ");

      if (message) {
        return new Error(message);
      }
    }
    return new Error("Internal Server Error");
  } catch (_) {
    return new Error([response.status, response.statusText].join(": "));
  }
}

function showUploadError(response: XMLHttpRequest | undefined) {
  if (!response || response.status === 0) {
    return;
  }

  try {
    const body = JSON.parse(response.responseText);
    if (typeof body === "object" && body) {
      const { title, detail } = body as ProblemDetail;
      const message = [title, detail].filter(Boolean).join(": ");

      if (message) {
        Toast.error(message, { duration: 5000 });
      }
    }
  } catch (_) {
    const { status, statusText } = response;
    const defaultMessage = [status, statusText].join(": ");

    // Catch error requests where the response is text/html,
    // which usually comes from a reverse proxy or WAF.
    const parser = new DOMParser();
    const doc = parser.parseFromString(response.response, "text/html");

    if (Array.from(doc.body.childNodes).some((node) => node.nodeType === 1)) {
      createHTMLContentModal({
        uniqueId: objectHash(response.response || ""),
        title: response.status.toString(),
        width: 700,
        height: "calc(100vh - 20px)",
        centered: true,
        content: h("iframe", {
          srcdoc: response.response,
          sandbox: "",
          referrerpolicy: "no-referrer",
          loading: "lazy",
          style: {
            width: "100%",
            height: "100%",
          },
        }),
      });
      return;
    }

    Toast.error(defaultMessage, { duration: 5000 });
  }
}

const handleUploadSuccess = (
  _: UppyUploadFile | undefined,
  response: UppyUploadSuccessResponse
) => {
  emit("uploaded", response);
};

const handleUploadError = (
  file: UppyUploadFile | undefined,
  _: unknown,
  response: unknown
) => {
  const xhr = response as XMLHttpRequest | undefined;
  showUploadError(xhr);
  emit("error", file, getErrorResponse(xhr));
};

uppy.on("upload-success", handleUploadSuccess);
uppy.on("upload-error", handleUploadError);

function replaceMeta(meta: Record<string, unknown> | undefined) {
  const nextMeta = meta || {};
  const files = Object.fromEntries(
    uppy.getFiles().map((file) => {
      const { name, type, relativePath } = file.meta;

      return [
        file.id,
        {
          ...file,
          meta: {
            ...nextMeta,
            name,
            ...(type === undefined ? {} : { type }),
            ...(relativePath === undefined ? {} : { relativePath }),
          },
        },
      ];
    })
  );

  uppy.setOptions({ meta: nextMeta });
  uppy.setState({ meta: nextMeta, files });
}

watch(
  [
    () => props.restrictions,
    () => props.autoProceed,
    () => props.endpoint,
    () => props.allowedMetaFields,
    () => props.name,
    () => props.method,
    () => props.allowFileNameEditing,
  ],
  () => {
    // The previous computed Uppy instance discarded queued files whenever
    // upload-target options changed. Keep that behavior without remounting the
    // Dashboard, otherwise a failed file could be retried to a new target.
    uppy.cancelAll();
    uppy.setOptions({
      restrictions: {
        ...defaultRestrictions,
        ...getRestrictions(),
      },
      autoProceed: props.autoProceed,
    });
    replaceMeta(props.meta);
    uppy.getPlugin("XHRUpload")?.setOptions({
      endpoint: props.endpoint,
      allowedMetaFields: props.allowedMetaFields,
      fieldName: props.name,
      method: props.method,
    });
  },
  { deep: true }
);

watch(
  () => props.meta,
  () => {
    replaceMeta(props.meta);
  },
  { deep: true }
);

watch(
  () => i18n.global.locale.value,
  (locale) => {
    uppy.setOptions({ locale: getUppyLocale(locale) });
  }
);

watch(
  fileNameMetaFields,
  (metaFields) => {
    uppy.getPlugin("Dashboard")?.setOptions({ metaFields });
  },
  { flush: "post" }
);

watch(
  [
    () => props.disabled,
    () => props.note,
    () => props.width,
    () => props.height,
    () => props.doneButtonHandler,
  ],
  () => {
    uppy.getPlugin("Dashboard")?.setOptions({
      disabled: props.disabled,
      note: props.note,
      width: props.width,
      height: props.height,
      doneButtonHandler: props.doneButtonHandler,
    });
  },
  { flush: "post" }
);

onUnmounted(() => {
  uppy.off("upload-success", handleUploadSuccess);
  uppy.off("upload-error", handleUploadError);
  uppy.destroy();
});
</script>

<template>
  <dashboard
    class="halo-uppy-upload w-full"
    :uppy="uppy"
    :props="{
      disabled: disabled,
      note: note,
      width,
      height,
      doneButtonHandler: doneButtonHandler,
      metaFields: fileNameMetaFields,
    }"
  />
</template>

<style>
.halo-uppy-upload {
  color: var(--ui-color-foreground);
  --uppy-focus-ring: 0 0 0 3px
    color-mix(in oklab, var(--ui-color-ring) 35%, transparent);
}

.halo-uppy-upload .uppy-Root,
.halo-uppy-upload .uppy-Dashboard {
  color: var(--ui-color-foreground);
}

.halo-uppy-upload .uppy-Dashboard-inner {
  color: var(--ui-color-foreground);
  background-color: var(--ui-color-surface);
  border-color: var(--ui-color-border);
  border-radius: var(--ui-radius-lg);
}

.halo-uppy-upload .uppy-Dashboard-innerWrap,
.halo-uppy-upload .uppy-DashboardContent-panel {
  border-radius: var(--ui-radius-lg);
}

.halo-uppy-upload .uppy-Dashboard-innerWrap {
  overflow: hidden;
}

.halo-uppy-upload .uppy-DashboardContent-bar {
  background-color: var(--ui-color-surface);
  border-bottom-color: var(--ui-color-border);
}

.halo-uppy-upload .uppy-DashboardContent-panel,
.halo-uppy-upload .uppy-DashboardContent-panelBody {
  background-color: var(--ui-color-surface);
}

.halo-uppy-upload .uppy-DashboardContent-title,
.halo-uppy-upload .uppy-Dashboard-AddFiles-title,
.halo-uppy-upload .uppy-Dashboard-Item-name,
.halo-uppy-upload .uppy-StatusBar-statusPrimary,
.halo-uppy-upload .uppy-StatusBar-content,
.halo-uppy-upload .uppy-ProviderBrowser-user {
  color: var(--ui-color-foreground);
}

.halo-uppy-upload .uppy-Dashboard-note,
.halo-uppy-upload .uppy-Dashboard-Item-status,
.halo-uppy-upload .uppy-Dashboard-Item-author,
.halo-uppy-upload .uppy-Dashboard-poweredBy,
.halo-uppy-upload .uppy-StatusBar-statusSecondary,
.halo-uppy-upload .uppy-StatusBar-statusIndicator,
.halo-uppy-upload .uppy-Dashboard-FileCard-label {
  color: var(--ui-color-foreground-muted);
}

.halo-uppy-upload .uppy-Dashboard-browse,
.halo-uppy-upload .uppy-DashboardContent-back,
.halo-uppy-upload .uppy-DashboardContent-addMore,
.halo-uppy-upload .uppy-DashboardContent-save,
.halo-uppy-upload .uppy-DashboardTab-iconMyDevice,
.halo-uppy-upload .uppy-StatusBar-actionBtn,
.halo-uppy-upload .uppy-Dashboard-Item-reSelect,
.halo-uppy-upload .uppy-c-btn-link:hover {
  color: var(--ui-color-primary);
}

.halo-uppy-upload .uppy-Dashboard-browse:hover,
.halo-uppy-upload .uppy-Dashboard-browse:focus,
.halo-uppy-upload .uppy-DashboardContent-back:hover,
.halo-uppy-upload .uppy-DashboardContent-save:hover,
.halo-uppy-upload .uppy-DashboardContent-addMore:hover,
.halo-uppy-upload .uppy-StatusBar-actionBtn--done:hover {
  color: color-mix(in oklab, var(--ui-color-primary) 90%, var(--ui-color-mix));
}

.halo-uppy-upload .uppy-Dashboard-browse:hover,
.halo-uppy-upload .uppy-Dashboard-browse:focus {
  border-bottom-color: var(--ui-color-primary);
}

.halo-uppy-upload .uppy-DashboardTab {
  border-bottom-color: var(--ui-color-border);
}

.halo-uppy-upload .uppy-DashboardTab-btn {
  color: var(--ui-color-foreground-secondary);
}

.halo-uppy-upload .uppy-DashboardTab-btn:hover {
  background-color: var(--ui-color-surface-hover);
}

.halo-uppy-upload .uppy-DashboardTab-btn:active {
  background-color: var(--ui-color-surface-pressed);
}

.halo-uppy-upload .uppy-DashboardTab-btn:focus {
  background-color: var(--ui-color-surface-hover);
}

.halo-uppy-upload .uppy-DashboardTab-inner,
.halo-uppy-upload .uppy-Dashboard-Item-previewInnerWrap,
.halo-uppy-upload .uppy-Dashboard-Item-statusSize {
  background-color: var(--ui-color-surface-elevated);
}

.halo-uppy-upload .uppy-Dashboard-Item-statusSize {
  box-shadow: none;
}

.halo-uppy-upload .uppy-Dashboard-AddFiles {
  border-color: var(--ui-color-border-strong);
}

.halo-uppy-upload .uppy-Dashboard-dropFilesHereHint {
  color: var(--ui-color-foreground-muted);
  border-color: var(--ui-color-primary);
}

.halo-uppy-upload .uppy-Dashboard-Item {
  border-bottom-color: var(--ui-color-border);
}

.halo-uppy-upload .uppy-Dashboard-Item-action:hover,
.halo-uppy-upload .uppy-Dashboard-Item-action--remove:hover {
  color: var(--ui-color-foreground);
}

.halo-uppy-upload .uppy-Dashboard-Item-action:focus {
  box-shadow: var(--uppy-focus-ring);
}

.halo-uppy-upload .uppy-Dashboard-AddFilesPanel {
  background-color: var(--ui-color-surface);
  background-image: linear-gradient(
    0deg,
    var(--ui-color-surface) 35%,
    color-mix(in oklab, var(--ui-color-surface) 85%, transparent) 100%
  );
}

.halo-uppy-upload .uppy-StatusBar,
.halo-uppy-upload .uppy-StatusBar:not([aria-hidden="true"]).is-waiting {
  color: var(--ui-color-foreground);
  background-color: var(--ui-color-surface);
  border-top-color: var(--ui-color-border);
}

.halo-uppy-upload .uppy-StatusBar-progress {
  background-color: var(--ui-color-primary);
}

.halo-uppy-upload .uppy-StatusBar.is-complete .uppy-StatusBar-progress,
.halo-uppy-upload .uppy-StatusBar.is-preprocessing .uppy-StatusBar-progress,
.halo-uppy-upload .uppy-StatusBar.is-postprocessing .uppy-StatusBar-progress {
  background-color: var(--ui-color-primary);
}

.halo-uppy-upload .uppy-StatusBar.is-complete .uppy-StatusBar-statusIndicator {
  color: var(--ui-color-primary);
}

.halo-uppy-upload .uppy-StatusBar.is-error .uppy-StatusBar-progress {
  background-color: var(--ui-color-danger);
}

.halo-uppy-upload .uppy-StatusBar.is-error .uppy-StatusBar-statusIndicator {
  color: var(--ui-color-danger);
}

.halo-uppy-upload .uppy-Dashboard-Item-action {
  color: var(--ui-color-foreground-muted);
}

.halo-uppy-upload .uppy-StatusBar.is-waiting .uppy-StatusBar-actionBtn--upload {
  color: var(--ui-color-primary-foreground);
  background-color: var(--ui-color-primary);
}

.halo-uppy-upload
  .uppy-StatusBar.is-waiting
  .uppy-StatusBar-actionBtn--upload:hover {
  background-color: color-mix(
    in oklab,
    var(--ui-color-primary) 90%,
    var(--ui-color-mix)
  );
}

.halo-uppy-upload
  .uppy-StatusBar.is-waiting
  .uppy-StatusBar-actionBtn--upload.uppy-StatusBar-actionBtn--disabled:hover {
  background-color: var(--ui-color-primary);
}

.halo-uppy-upload .uppy-StatusBar.is-waiting .uppy-StatusBar-actions {
  background-color: var(--ui-color-surface);
}

.halo-uppy-upload .uppy-StatusBar-actionBtn--retry {
  color: var(--ui-color-danger-foreground);
  background-color: var(--ui-color-danger);
}

.halo-uppy-upload .uppy-StatusBar-actionBtn--retry:hover {
  background-color: color-mix(
    in oklab,
    var(--ui-color-danger) 90%,
    var(--ui-color-mix)
  );
}

.halo-uppy-upload .uppy-Dashboard-FileCard {
  background-color: var(--ui-color-surface);
  border-radius: var(--ui-radius-lg);
  box-shadow: none;
}

.halo-uppy-upload .uppy-Dashboard-FileCard-preview {
  background-color: var(--ui-color-surface-muted) !important;
  border-bottom-color: var(--ui-color-border);
}

.halo-uppy-upload .uppy-Dashboard-FileCard-info,
.halo-uppy-upload .uppy-Dashboard-FileCard-actions {
  background-color: var(--ui-color-surface);
}

.halo-uppy-upload .uppy-Dashboard-FileCard-actions {
  border-top-color: var(--ui-color-border);
}

.halo-uppy-upload .uppy-Dashboard-FileCard .uppy-DashboardContent-bar {
  border-top-left-radius: var(--ui-radius-lg);
  border-top-right-radius: var(--ui-radius-lg);
}

.halo-uppy-upload .uppy-Dashboard-FileCard .uppy-Dashboard-FileCard-actions {
  border-bottom-right-radius: var(--ui-radius-lg);
  border-bottom-left-radius: var(--ui-radius-lg);
}

.halo-uppy-upload .uppy-Dashboard-FileCard-edit {
  background-color: var(--ui-color-overlay);
}

.halo-uppy-upload .uppy-Dashboard-FileCard-edit:hover {
  background-color: color-mix(in oklab, var(--ui-color-overlay), black 20%);
}

.halo-uppy-upload .uppy-c-textInput,
.halo-uppy-upload .uppy-Dashboard-FileCard-input {
  color: var(--ui-color-foreground);
  background-color: var(--ui-color-surface-muted);
  border-color: var(--ui-color-border);
}

.halo-uppy-upload .uppy-c-textInput:focus,
.halo-uppy-upload .uppy-Dashboard-FileCard-input:focus {
  border-color: var(--ui-color-ring);
  box-shadow: var(--uppy-focus-ring);
}

.halo-uppy-upload .uppy-c-btn-primary {
  color: var(--ui-color-primary-foreground);
  background-color: var(--ui-color-primary);
}

.halo-uppy-upload .uppy-c-btn-primary:not(:disabled):hover {
  background-color: color-mix(
    in oklab,
    var(--ui-color-primary) 90%,
    var(--ui-color-mix)
  );
}

.halo-uppy-upload .uppy-c-btn-primary.uppy-c-btn--disabled,
.halo-uppy-upload .uppy-c-btn-primary:disabled {
  color: var(--ui-color-primary-foreground);
  background-color: color-mix(
    in oklab,
    var(--ui-color-primary) 45%,
    transparent
  );
}

.halo-uppy-upload .uppy-c-btn-link {
  color: var(--ui-color-foreground-secondary);
}

.halo-uppy-upload .uppy-c-btn:focus,
.halo-uppy-upload .uppy-DashboardContent-back:focus,
.halo-uppy-upload .uppy-DashboardContent-save:focus,
.halo-uppy-upload .uppy-DashboardContent-addMore:focus,
.halo-uppy-upload .uppy-StatusBar-actionBtn:focus,
.halo-uppy-upload .uppy-Dashboard-FileCard-edit:focus {
  background-color: var(--ui-color-surface-muted);
  box-shadow: var(--uppy-focus-ring);
}

.halo-uppy-upload .uppy-DashboardContent-save,
.halo-uppy-upload .uppy-DashboardContent-back,
.halo-uppy-upload .uppy-DashboardContent-addMore {
  border: 0;
  background: none;
}

.halo-uppy-upload .uppy-Dashboard-uploadCount {
  color: var(--ui-color-primary-foreground);
  background-color: var(--ui-color-primary);
}

.halo-uppy-upload .uppy-Dashboard-Item-errorMessage {
  color: oklch(
    from var(--ui-color-danger)
      clamp(
        var(--ui-strong-lightness-min, 0),
        l,
        var(--ui-strong-lightness-max, 0.58)
      )
      c h
  );
  background-color: color-mix(
    in oklab,
    var(--ui-color-danger) 12%,
    transparent
  );
  border-color: var(--ui-color-danger);
}

.halo-uppy-upload .uppy-Dashboard-Item-errorMessageBtn {
  color: oklch(
    from var(--ui-color-danger)
      clamp(
        var(--ui-strong-lightness-min, 0),
        l,
        var(--ui-strong-lightness-max, 0.58)
      )
      c h
  );
}

.halo-uppy-upload .uppy-Dashboard-serviceMsg {
  background-color: var(--ui-color-surface-muted);
  border-top-color: var(--ui-color-border);
  border-bottom-color: var(--ui-color-border);
}

.halo-uppy-upload .uppy-Informer p {
  color: var(--ui-color-background);
  background-color: var(--ui-color-foreground);
}

.halo-uppy-upload .uppy-Informer p span {
  color: var(--ui-color-foreground);
  background-color: var(--ui-color-background);
}

.halo-uppy-upload .uppy-ImageCropper .cropper-modal {
  background-color: var(--ui-color-background);
}
</style>
