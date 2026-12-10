<script lang="ts" setup>
import { useContentSnapshot } from "@console/composables/use-content-snapshot";
import { useSaveKeybinding } from "@console/composables/use-save-keybinding";
import useSlugify from "@console/composables/use-slugify";
import type { Post, PostRequest } from "@halo-dev/api-client";
import { consoleApiClient, coreApiClient } from "@halo-dev/api-client";
import {
  Dialog,
  IconBookRead,
  IconEye,
  IconHistoryLine,
  IconSave,
  IconSendPlaneFill,
  IconSettings,
  Toast,
  VButton,
  VPageShell,
  VPageHeader,
} from "@halo-dev/components";
import type { EditorProvider } from "@halo-dev/ui-shared";
import { FormType, utils } from "@halo-dev/ui-shared";
import { useLocalStorage, useMediaQuery } from "@vueuse/core";
import { useRouteQuery } from "@vueuse/router";
import type { AxiosRequestConfig } from "axios";
import { isEqual } from "es-toolkit";
import ShortUniqueId from "short-unique-id";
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
import PostSettingModal from "./components/PostSettingModal.vue";
import { usePostUpdateMutate } from "./composables/use-post-update-mutate";

const uid = new ShortUniqueId();

const router = useRouter();
const { t } = useI18n();
const { mutateAsync: postUpdateMutate } = usePostUpdateMutate();
const isMobile = useMediaQuery("(max-width: 639px)");

// Editor providers
const { editorProviders, fetchEditorProviders } = useEditorExtensionPoints();
const currentEditorProvider = shallowRef<EditorProvider>();
const storedEditorProviderName = useLocalStorage("editor-provider-name", "");

const handleChangeEditorProvider = async (provider: EditorProvider) => {
  currentEditorProvider.value = provider;
  storedEditorProviderName.value = provider.name;

  formState.value.post.metadata.annotations = {
    ...formState.value.post.metadata.annotations,
    [contentAnnotations.PREFERRED_EDITOR]: provider.name,
  };

  formState.value.content.rawType = provider.rawType;

  if (isUpdateMode.value) {
    const { data } = await postUpdateMutate(formState.value.post);
    formState.value.post = data;
  }
};

// Post form
const formState = ref<PostRequest>({
  post: {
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
      categories: [],
      tags: [],
      htmlMetas: [],
    },
    apiVersion: "content.halo.run/v1alpha1",
    kind: "Post",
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
const settingModal = ref(false);
const saving = ref(false);
const publishing = ref(false);

const needsUpdatePost = ref(false);
watch(
  [
    () => formState.value.post.spec.title,
    () => formState.value.post.spec.cover,
  ],
  (value, oldValue) => {
    needsUpdatePost.value = !isEqual(value, oldValue);
  }
);

const isUpdateMode = computed(() => {
  return !!formState.value.post.metadata.creationTimestamp;
});

// provide some data to editor
provide<ComputedRef<string | undefined>>(
  "owner",
  computed(() => formState.value.post.spec.owner)
);
provide<ComputedRef<string | undefined>>(
  "publishTime",
  computed(() => formState.value.post.spec.publishTime)
);
provide<ComputedRef<string | undefined>>(
  "permalink",
  computed(() => formState.value.post.status?.permalink)
);

// Slug generation
const { handleGenerateSlug } = useSlugify(
  computed(() => formState.value.post.spec.title),
  computed({
    get() {
      return formState.value.post.spec.slug;
    },
    set(value) {
      formState.value.post.spec.slug = value;
    },
  }),
  computed(() => !isUpdateMode.value),
  FormType.POST
);

const handleSave = async (options?: { mute?: boolean }) => {
  try {
    if (!options?.mute) {
      saving.value = true;
    }

    // Set default title and slug
    if (!formState.value.post.spec.title) {
      formState.value.post.spec.title = t("core.post_editor.untitled");
    }

    if (isUpdateMode.value) {
      if (needsUpdatePost.value) {
        formState.value.post = (
          await postUpdateMutate(formState.value.post)
        ).data;
      }

      const { data } = await consoleApiClient.content.post.updatePostContent({
        name: formState.value.post.metadata.name,
        content: formState.value.content,
      });

      formState.value.post = data;

      needsUpdatePost.value = false;
    } else {
      // Clear new post content cache
      handleClearCache();

      if (!formState.value.post.spec.slug) {
        handleGenerateSlug(true);
      }

      // fixme: check if slug is unique
      // Finally, we need to check if the slug is unique in the database
      const { data: postsWithSameSlug } =
        await coreApiClient.content.post.listPost({
          fieldSelector: [`spec.slug=${formState.value.post.spec.slug}`],
          page: 1,
          size: 1,
        });

      if (postsWithSameSlug.total) {
        formState.value.post.spec.slug = `${formState.value.post.spec.slug}-${uid.randomUUID(8)}`;
      }

      const { data } = await consoleApiClient.content.post.draftPost({
        postRequest: formState.value,
      });
      formState.value.post = data;
      name.value = data.metadata.name;
    }

    if (!options?.mute) {
      Toast.success(t("core.common.toast.save_success"));
    }
    handleClearCache(formState.value.post.metadata.name as string);
    await handleFetchContent();
    await handleFetchSnapshot();
  } catch (e) {
    console.error("Failed to save post", e);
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
      const { name: postName } = formState.value.post.metadata;
      const { permalink } = formState.value.post.status || {};

      if (needsUpdatePost.value) {
        formState.value.post = (
          await postUpdateMutate(formState.value.post)
        ).data;
      }

      await consoleApiClient.content.post.updatePostContent({
        name: postName,
        content: formState.value.content,
      });

      await consoleApiClient.content.post.publishPost({
        name: postName,
      });

      if (returnToView.value === "true" && permalink) {
        handleClearCache(name.value);
        window.location.href = permalink;
        return;
      }

      if (router.options.history.state.back === null) {
        router.push({ name: "Posts" });
      } else {
        router.back();
      }
    } else {
      const { data } = await consoleApiClient.content.post.draftPost({
        postRequest: formState.value,
      });

      await consoleApiClient.content.post.publishPost({
        name: data.metadata.name,
      });

      // Clear new post content cache
      handleClearCache();

      router.push({ name: "Posts" });
    }

    Toast.success(t("core.common.toast.publish_success"), {
      duration: 2000,
    });
    handleClearCache(name.value as string);
  } catch (error) {
    console.error("Failed to publish post", error);
    Toast.error(t("core.common.toast.publish_failed_and_retry"));
  } finally {
    publishing.value = false;
  }
};

const handlePublishClick = () => {
  if (isUpdateMode.value) {
    handlePublish();
  } else {
    // Set editor title to post
    settingModal.value = true;
  }
};

const handleFetchContent = async () => {
  if (!formState.value.post.spec.headSnapshot) {
    return;
  }

  const { data } = await consoleApiClient.content.post.fetchPostHeadContent({
    name: formState.value.post.metadata.name,
  });

  formState.value.content = Object.assign(formState.value.content, data);

  // get editor provider
  if (!currentEditorProvider.value) {
    const preferredEditor = editorProviders.value.find(
      (provider) =>
        provider.name ===
        formState.value.post.metadata.annotations?.[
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

      formState.value.post.metadata.annotations = {
        ...formState.value.post.metadata.annotations,
        [contentAnnotations.PREFERRED_EDITOR]: provider.name,
      };

      const { data } = await postUpdateMutate(formState.value.post);

      formState.value.post = data;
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

const handleOpenSettingModal = async () => {
  await handleSave({ mute: true });
  settingModal.value = true;
};

// Post settings
const onSettingSaved = (post: Post) => {
  // Set route query parameter
  if (!isUpdateMode.value) {
    name.value = post.metadata.name;
  }

  formState.value.post = post;

  if (!isUpdateMode.value) {
    handleSave();
  }
};

const onSettingPublished = (post: Post) => {
  formState.value.post = post;
  handlePublish();
};

// Get post data when the route contains the name parameter
const name = useRouteQuery<string>("name");
onMounted(async () => {
  await fetchEditorProviders();

  if (name.value) {
    // fetch post
    const { data: post } = await coreApiClient.content.post.getPost({
      name: name.value as string,
    });
    formState.value.post = post;

    // fetch post content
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

    formState.value.post.metadata.annotations = {
      [contentAnnotations.PREFERRED_EDITOR]: provider.name,
    };
  }
  handleResetCache();
});

const headSnapshot = computed(() => {
  return formState.value.post.spec.headSnapshot;
});

const { version, handleFetchSnapshot } = useContentSnapshot(headSnapshot);

// Post content cache
const {
  currentCache,
  handleSetContentCache,
  handleResetCache,
  handleClearCache,
} = useContentCache(
  "post-content-cache",
  name,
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

// Post preview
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
  <PostSettingModal
    v-if="settingModal"
    :post="formState.post"
    :publish-support="!isUpdateMode"
    :only-emit="!isUpdateMode"
    @close="settingModal = false"
    @saved="onSettingSaved"
    @published="onSettingPublished"
  />

  <UrlPreviewModal
    v-if="previewModal"
    :title="formState.post.spec.title"
    :url="`/preview/posts/${formState.post.metadata.name}`"
    @close="previewModal = false"
  />

  <VPageShell fill bleed>
    <template #header>
      <VPageHeader :title="$t('core.post.title')" :bordered="false">
        <template #icon>
          <IconBookRead />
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
              isMobile ? $t('core.post_editor.actions.snapshots') : undefined
            "
            @click="
              $router.push({ name: 'PostSnapshots', query: { name: name } })
            "
          >
            <template #icon>
              <IconHistoryLine />
            </template>
            <template v-if="!isMobile" #default>
              {{ $t("core.post_editor.actions.snapshots") }}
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
        v-model:title="formState.post.spec.title"
        v-model:cover="formState.post.spec.cover"
        :upload="canManageAttachments ? handleUpload : undefined"
        :upload-image="handleUploadImage"
        :match-attachment-permalinks="
          canManageAttachments ? handleMatchAttachmentPermalinks : undefined
        "
        class="size-full"
        @update="handleSetContentCache"
      />
    </div>
  </VPageShell>
</template>
