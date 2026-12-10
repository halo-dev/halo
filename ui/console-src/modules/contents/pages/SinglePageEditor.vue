<script lang="ts" setup>
import { useContentSnapshot } from "@console/composables/use-content-snapshot";
import { useSaveKeybinding } from "@console/composables/use-save-keybinding";
import type { SinglePage, SinglePageRequest } from "@halo-dev/api-client";
import { consoleApiClient, coreApiClient } from "@halo-dev/api-client";
import {
  Dialog,
  IconEye,
  IconHistoryLine,
  IconPages,
  IconSave,
  IconSendPlaneFill,
  IconSettings,
  Toast,
  VButton,
  VPageShell,
  VPageHeader,
} from "@halo-dev/components";
import { utils, type EditorProvider } from "@halo-dev/ui-shared";
import { useLocalStorage, useMediaQuery } from "@vueuse/core";
import { useRouteQuery } from "@vueuse/router";
import type { AxiosRequestConfig } from "axios";
import { isEqual } from "es-toolkit";
import {
  computed,
  nextTick,
  onMounted,
  provide,
  ref,
  shallowRef,
  toRef,
  watch,
  type ComputedRef,
} from "vue";
import { useI18n } from "vue-i18n";
import { useRouter } from "vue-router";
import EditorProviderSelector from "@/components/dropdown-selector/EditorProviderSelector.vue";
import UrlPreviewModal from "@/components/preview/UrlPreviewModal.vue";
import { useAutoSaveContent } from "@/composables/use-auto-save-content";
import { useContentCache } from "@/composables/use-content-cache";
import { useEditorExtensionPoints } from "@/composables/use-editor-extension-points";
import { useSessionKeepAlive } from "@/composables/use-session-keep-alive";
import { contentAnnotations } from "@/constants/annotations";
import SinglePageSettingModal from "./components/SinglePageSettingModal.vue";
import { usePageUpdateMutate } from "./composables/use-page-update-mutate";

const router = useRouter();
const { t } = useI18n();
const { mutateAsync: singlePageUpdateMutate } = usePageUpdateMutate();
const isMobile = useMediaQuery("(max-width: 639px)");

// Editor providers
const { editorProviders, fetchEditorProviders } = useEditorExtensionPoints();
const currentEditorProvider = shallowRef<EditorProvider>();
const storedEditorProviderName = useLocalStorage("editor-provider-name", "");

const handleChangeEditorProvider = async (provider: EditorProvider) => {
  currentEditorProvider.value = provider;
  storedEditorProviderName.value = provider.name;
  formState.value.page.metadata.annotations = {
    ...formState.value.page.metadata.annotations,
    [contentAnnotations.PREFERRED_EDITOR]: provider.name,
  };
  formState.value.content.rawType = provider.rawType;

  if (isUpdateMode.value) {
    const { data } = await singlePageUpdateMutate(formState.value.page);
    formState.value.page = data;
  }
};

// SinglePage form
const formState = ref<SinglePageRequest>({
  page: {
    spec: {
      title: "",
      slug: "",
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
      htmlMetas: [],
    },
    apiVersion: "content.halo.run/v1alpha1",
    kind: "SinglePage",
    metadata: {
      name: utils.id.uuid(),
      annotations: {},
    },
  },
  content: {
    raw: "",
    content: "",
    rawType: "HTML",
  },
});
const saving = ref(false);
const publishing = ref(false);
const settingModal = ref(false);

const needsUpdatePage = ref(false);
watch(
  [
    () => formState.value.page.spec.title,
    () => formState.value.page.spec.cover,
  ],
  (value, oldValue) => {
    needsUpdatePage.value = !isEqual(value, oldValue);
  }
);

const isUpdateMode = computed(() => {
  return !!formState.value.page.metadata.creationTimestamp;
});

// provide some data to editor
provide<ComputedRef<string | undefined>>(
  "owner",
  computed(() => formState.value.page.spec.owner)
);
provide<ComputedRef<string | undefined>>(
  "publishTime",
  computed(() => formState.value.page.spec.publishTime)
);
provide<ComputedRef<string | undefined>>(
  "permalink",
  computed(() => formState.value.page.status?.permalink)
);

const routeQueryName = useRouteQuery<string>("name");

const handleSave = async (options?: { mute?: boolean }) => {
  try {
    if (!options?.mute) {
      saving.value = true;
    }

    //Set default title and slug
    if (!formState.value.page.spec.title) {
      formState.value.page.spec.title = t("core.page_editor.untitled");
    }

    if (!formState.value.page.spec.slug) {
      formState.value.page.spec.slug = new Date().getTime().toString();
    }

    if (isUpdateMode.value) {
      if (needsUpdatePage.value) {
        formState.value.page = (
          await singlePageUpdateMutate(formState.value.page)
        ).data;
      }

      const { data } =
        await consoleApiClient.content.singlePage.updateSinglePageContent({
          name: formState.value.page.metadata.name,
          content: formState.value.content,
        });

      formState.value.page = data;
      needsUpdatePage.value = false;
    } else {
      // Clear new page content cache
      handleClearCache();

      const { data } =
        await consoleApiClient.content.singlePage.draftSinglePage({
          singlePageRequest: formState.value,
        });
      formState.value.page = data;
      routeQueryName.value = data.metadata.name;
    }

    if (!options?.mute) {
      Toast.success(t("core.common.toast.save_success"));
    }

    handleClearCache(formState.value.page.metadata.name as string);
    await handleFetchContent();
    await handleFetchSnapshot();
  } catch (error) {
    console.error("Failed to save single page", error);
    Toast.error(t("core.common.toast.save_failed_and_retry"));
  } finally {
    saving.value = false;
  }
};

const returnToView = useRouteQuery<string>("returnToView");

const handlePublish = async () => {
  try {
    publishing.value = true;

    if (isUpdateMode.value) {
      const { name: singlePageName } = formState.value.page.metadata;
      const { permalink } = formState.value.page.status || {};

      if (needsUpdatePage.value) {
        formState.value.page = (
          await singlePageUpdateMutate(formState.value.page)
        ).data;
      }

      await consoleApiClient.content.singlePage.updateSinglePageContent({
        name: singlePageName,
        content: formState.value.content,
      });

      await consoleApiClient.content.singlePage.publishSinglePage({
        name: singlePageName,
      });

      if (returnToView.value && permalink) {
        handleClearCache(routeQueryName.value);
        window.location.href = permalink;
        return;
      }

      if (router.options.history.state.back === null) {
        router.push({ name: "SinglePages" });
      } else {
        router.back();
      }
    } else {
      formState.value.page.spec.publish = true;
      await consoleApiClient.content.singlePage.draftSinglePage({
        singlePageRequest: formState.value,
      });

      // Clear new page content cache
      handleClearCache();

      router.push({ name: "SinglePages" });
    }

    Toast.success(t("core.common.toast.publish_success"));
    handleClearCache(routeQueryName.value);
  } catch (error) {
    console.error("Failed to publish single page", error);
    Toast.error(t("core.common.toast.publish_failed_and_retry"));
  } finally {
    publishing.value = false;
  }
};

const handlePublishClick = () => {
  if (isUpdateMode.value) {
    handlePublish();
  } else {
    // Set editor title to page
    settingModal.value = true;
  }
};

const handleFetchContent = async () => {
  if (!formState.value.page.spec.headSnapshot) {
    return;
  }
  const { data } =
    await consoleApiClient.content.singlePage.fetchSinglePageHeadContent({
      name: formState.value.page.metadata.name,
    });

  formState.value.content = Object.assign(formState.value.content, data);

  // get editor provider
  if (!currentEditorProvider.value) {
    const preferredEditor = editorProviders.value.find(
      (provider) =>
        provider.name ===
        formState.value.page.metadata.annotations?.[
          contentAnnotations.PREFERRED_EDITOR
        ]
    );
    const provider =
      preferredEditor ||
      editorProviders.value.find(
        (provider) =>
          provider.rawType.toLowerCase() === data.rawType?.toLowerCase()
      );
    if (provider) {
      currentEditorProvider.value = provider;
      formState.value.page.metadata.annotations = {
        ...formState.value.page.metadata.annotations,
        [contentAnnotations.PREFERRED_EDITOR]: provider.name,
      };

      const { data } = await singlePageUpdateMutate(formState.value.page);

      formState.value.page = data;
    } else {
      Dialog.warning({
        title: t("core.common.dialog.titles.warning"),
        description: t("core.common.dialog.descriptions.editor_not_found", {
          raw_type: data.rawType,
        }),
        showCancel: false,
        onConfirm: () => {
          router.back();
        },
      });
    }
    await nextTick();
  }
};

// SinglePage settings
const handleOpenSettingModal = async () => {
  await handleSave({ mute: true });
  settingModal.value = true;
};

const onSettingSaved = (page: SinglePage) => {
  // Set route query parameter
  if (!isUpdateMode.value) {
    routeQueryName.value = page.metadata.name;
  }

  formState.value.page = page;

  if (!isUpdateMode.value) {
    handleSave();
  }
};

const onSettingPublished = (singlePage: SinglePage) => {
  formState.value.page = singlePage;
  handlePublish();
};

onMounted(async () => {
  await fetchEditorProviders();

  if (routeQueryName.value) {
    const { data: singlePage } =
      await coreApiClient.content.singlePage.getSinglePage({
        name: routeQueryName.value,
      });
    formState.value.page = singlePage;

    // fetch single page content
    await handleFetchContent();
  } else {
    // Set default editor
    const provider =
      editorProviders.value.find(
        (provider) => provider.name === storedEditorProviderName.value
      ) || editorProviders.value[0];
    if (provider) {
      currentEditorProvider.value = provider;
      formState.value.content.rawType = provider.rawType;
    }
    formState.value.page.metadata.annotations = {
      [contentAnnotations.PREFERRED_EDITOR]: provider.name,
    };
  }

  handleResetCache();
});

const headSnapshot = computed(() => {
  return formState.value.page.spec.headSnapshot;
});

const { version, handleFetchSnapshot } = useContentSnapshot(headSnapshot);

// SinglePage content cache
const {
  currentCache,
  handleSetContentCache,
  handleResetCache,
  handleClearCache,
} = useContentCache(
  "singlePage-content-cache",
  routeQueryName,
  toRef(formState.value.content, "raw"),
  version
);

useAutoSaveContent(currentCache, toRef(formState.value.content, "raw"), () => {
  // Do not save when the setting modal is open
  if (settingModal.value) {
    return;
  }
  handleSave({ mute: true });
});

// SinglePage preview
const previewModal = ref(false);
const previewPending = ref(false);

const handlePreview = async () => {
  previewPending.value = true;
  await handleSave({ mute: true });
  previewModal.value = true;
  previewPending.value = false;
};

useSaveKeybinding(handleSave);

// Keep session alive
useSessionKeepAlive();

const canManageAttachments = computed(() =>
  utils.permission.has(["system:attachments:manage"])
);

async function handleUpload(
  fileOrUrl: File | string,
  options?: AxiosRequestConfig
) {
  if (!canManageAttachments.value) {
    return;
  }

  const { data } =
    await consoleApiClient.storage.attachment.uploadAttachmentForConsole(
      typeof fileOrUrl === "string" ? { url: fileOrUrl } : { file: fileOrUrl },
      options
    );
  return data;
}

// Kept for third-party editor providers that still consume the legacy prop.
function handleUploadImage(file: File, options?: AxiosRequestConfig) {
  return handleUpload(file, options);
}

async function handleMatchAttachmentPermalinks(urls: string[]) {
  if (!canManageAttachments.value) {
    return [];
  }

  const { data } =
    await consoleApiClient.storage.attachment.matchAttachmentPermalinksForConsole(
      {
        attachmentPermalinkMatchRequest: {
          urls,
        },
      }
    );

  return (data.items || []).map((item) => ({
    url: item.url || "",
    matched: item.matched || false,
  }));
}
</script>

<template>
  <SinglePageSettingModal
    v-if="settingModal"
    :single-page="formState.page"
    :publish-support="!isUpdateMode"
    :only-emit="!isUpdateMode"
    @close="settingModal = false"
    @saved="onSettingSaved"
    @published="onSettingPublished"
  />

  <UrlPreviewModal
    v-if="previewModal"
    :title="formState.page.spec.title"
    :url="`/preview/singlepages/${formState.page.metadata.name}`"
    @close="previewModal = false"
  />

  <VPageShell fill bleed>
    <template #header>
      <VPageHeader :title="$t('core.page.title')" :bordered="false">
        <template #icon>
          <IconPages />
        </template>
        <template #actions>
          <EditorProviderSelector
            v-if="editorProviders.length > 1"
            :provider="currentEditorProvider"
            :allow-forced-select="!isUpdateMode"
            @select="handleChangeEditorProvider"
          />
          <VButton
            v-if="isUpdateMode"
            color="neutral"
            :label="
              isMobile ? $t('core.page_editor.actions.snapshots') : undefined
            "
            @click="
              $router.push({
                name: 'SinglePageSnapshots',
                query: { name: routeQueryName },
              })
            "
          >
            <template #icon>
              <IconHistoryLine />
            </template>
            <template v-if="!isMobile" #default>
              {{ $t("core.page_editor.actions.snapshots") }}
            </template>
          </VButton>
          <VButton
            color="neutral"
            :loading="previewPending"
            :label="isMobile ? $t('core.common.buttons.preview') : undefined"
            @click="handlePreview"
          >
            <template #icon>
              <IconEye />
            </template>
            <template v-if="!isMobile" #default>
              {{ $t("core.common.buttons.preview") }}
            </template>
          </VButton>
          <VButton
            :loading="saving"
            color="neutral"
            :label="isMobile ? $t('core.common.buttons.save') : undefined"
            @click="handleSave"
          >
            <template #icon>
              <IconSave />
            </template>
            <template v-if="!isMobile" #default>
              {{ $t("core.common.buttons.save") }}
            </template>
          </VButton>
          <VButton
            v-if="isUpdateMode"
            color="neutral"
            :label="isMobile ? $t('core.common.buttons.setting') : undefined"
            @click="handleOpenSettingModal"
          >
            <template #icon>
              <IconSettings />
            </template>
            <template v-if="!isMobile" #default>
              {{ $t("core.common.buttons.setting") }}
            </template>
          </VButton>
          <VButton
            color="primary"
            :loading="publishing"
            :label="isMobile ? $t('core.common.buttons.publish') : undefined"
            @click="handlePublishClick"
          >
            <template #icon>
              <IconSendPlaneFill />
            </template>
            <template v-if="!isMobile" #default>
              {{ $t("core.common.buttons.publish") }}
            </template>
          </VButton>
        </template>
      </VPageHeader>
    </template>

    <div class="editor h-full overflow-hidden border-t">
      <component
        :is="currentEditorProvider.component"
        v-if="currentEditorProvider"
        v-model:raw="formState.content.raw"
        v-model:content="formState.content.content"
        v-model:title="formState.page.spec.title"
        v-model:cover="formState.page.spec.cover"
        :upload="canManageAttachments ? handleUpload : undefined"
        :upload-image="handleUploadImage"
        :match-attachment-permalinks="
          canManageAttachments ? handleMatchAttachmentPermalinks : undefined
        "
        class="h-full"
        @update="handleSetContentCache"
      />
    </div>
  </VPageShell>
</template>
