<script lang="ts" setup>
import useSlugify from "@console/composables/use-slugify";
import { useThemeCustomTemplates } from "@console/modules/interface/themes/composables/use-theme";
import { submitForm, type FormKitNode } from "@formkit/core";
import type { Post } from "@halo-dev/api-client";
import { consoleApiClient, coreApiClient } from "@halo-dev/api-client";
import {
  IconRefreshLine,
  Toast,
  VButton,
  VModal,
  VSpace,
} from "@halo-dev/components";
import { FormType, utils } from "@halo-dev/ui-shared";
import { cloneDeep } from "es-toolkit";
import { computed, nextTick, ref, watch } from "vue";
import { useI18n } from "vue-i18n";
import type AnnotationsForm from "@/components/form/AnnotationsForm.vue";
import { POST_CONTRIBUTOR_ROLE_NAME } from "@/constants/constants";
import { postLabels } from "@/constants/labels";
import { usePostUpdateMutate } from "../composables/use-post-update-mutate";

const props = withDefaults(
  defineProps<{
    post?: Post;
    publishSupport?: boolean;
    onlyEmit?: boolean;
  }>(),
  {
    post: undefined,
    publishSupport: true,
    onlyEmit: false,
  }
);

const emit = defineEmits<{
  (event: "close"): void;
  (event: "saved", post: Post): void;
  (event: "published", post: Post): void;
}>();

const { t } = useI18n();

const modal = ref<InstanceType<typeof VModal>>();
const formState = ref<Post>({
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
  },
});
const isSubmitting = ref(false);
const publishing = ref(false);
const publishCanceling = ref(false);
const submitType = ref<"publish" | "save">();
const publishTime = ref<string | undefined>(undefined);

const isUpdateMode = computed(() => {
  return !!formState.value.metadata.creationTimestamp;
});

const handleSubmit = () => {
  if (submitType.value === "publish") {
    handlePublish();
  }
  if (submitType.value === "save") {
    handleSave();
  }
};

const handleSaveClick = () => {
  submitType.value = "save";

  nextTick(() => {
    submitForm("post-setting-form");
  });
};

const handlePublishClick = () => {
  submitType.value = "publish";

  nextTick(() => {
    submitForm("post-setting-form");
  });
};

// Fix me:
// Force update post settings,
// because currently there may be errors caused by changes in version due to asynchronous processing.
const { mutateAsync: postUpdateMutate } = usePostUpdateMutate();

const syncAnnotations = async () => {
  await annotationsFormRef.value?.handleSubmit();

  const { customAnnotations, annotations, customFormInvalid, specFormInvalid } =
    annotationsFormRef.value || {};

  if (customFormInvalid || specFormInvalid) {
    return false;
  }

  formState.value.metadata.annotations = {
    ...annotations,
    ...customAnnotations,
  };

  return true;
};

const handleSave = async () => {
  if (!(await syncAnnotations())) {
    return;
  }

  if (props.onlyEmit) {
    emit("saved", formState.value);
    modal.value?.close();
    return;
  }

  try {
    isSubmitting.value = true;

    const { data } = isUpdateMode.value
      ? await postUpdateMutate(formState.value)
      : await coreApiClient.content.post.createPost({
          post: formState.value,
        });

    formState.value = data;
    emit("saved", data);

    modal.value?.close();

    Toast.success(t("core.common.toast.save_success"));
  } catch (e) {
    console.error("Failed to save post", e);
  } finally {
    isSubmitting.value = false;
  }
};

const handlePublish = async () => {
  if (!(await syncAnnotations())) {
    return;
  }

  if (props.onlyEmit) {
    emit("published", formState.value);
    modal.value?.close();
    return;
  }

  try {
    publishing.value = true;

    await postUpdateMutate(formState.value);

    const { data } = await consoleApiClient.content.post.publishPost({
      name: formState.value.metadata.name,
    });

    formState.value = data;

    emit("published", data);

    modal.value?.close();

    Toast.success(t("core.common.toast.publish_success"));
  } catch (e) {
    console.error("Failed to publish post", e);
  } finally {
    publishing.value = false;
  }
};

const handleUnpublish = async () => {
  try {
    publishCanceling.value = true;

    await consoleApiClient.content.post.unpublishPost({
      name: formState.value.metadata.name,
    });

    modal.value?.close();

    Toast.success(t("core.common.toast.cancel_publish_success"));
  } catch (e) {
    console.error("Failed to publish post", e);
  } finally {
    publishCanceling.value = false;
  }
};

// publish time
watch(
  () => props.post,
  (value) => {
    if (value) {
      formState.value = cloneDeep(value);
      publishTime.value = utils.date.toDatetimeLocal(
        formState.value.spec.publishTime
      );
    }
  },
  {
    immediate: true,
  }
);

watch(
  () => publishTime.value,
  (value) => {
    formState.value.spec.publishTime = value
      ? utils.date.toISOString(value)
      : undefined;
  }
);

const isScheduledPublish = computed(() => {
  return (
    formState.value.spec.publishTime &&
    new Date(formState.value.spec.publishTime) > new Date()
  );
});

const publishTimeHelp = computed(() => {
  return isScheduledPublish.value
    ? t("core.post.settings.fields.publish_time.help.schedule_publish", {
        datetime: utils.date.format(publishTime.value),
      })
    : "";
});

// custom templates
const {
  templates,
  isInitialLoading: templatesLoading,
  isError: templatesError,
} = useThemeCustomTemplates("post", () => formState.value.spec.template);

const annotationsFormRef = ref<InstanceType<typeof AnnotationsForm>>();

// slug
const { handleGenerateSlug } = useSlugify(
  computed(() => formState.value.spec.title),
  computed({
    get() {
      return formState.value.spec.slug;
    },
    set(value) {
      formState.value.spec.slug = value;
    },
  }),
  computed(() => !isUpdateMode.value),
  FormType.POST
);

// fixme: check if slug is unique
// Finally, we need to check if the slug is unique in the database
async function slugUniqueValidation(node: FormKitNode) {
  const value = node.value;
  if (!value) {
    return true;
  }

  const fieldSelector = [`spec.slug=${value}`];

  if (isUpdateMode.value) {
    fieldSelector.push(`metadata.name!=${formState.value.metadata.name}`);
  }

  const { data: postsWithSameSlug } = await coreApiClient.content.post.listPost(
    {
      fieldSelector,
      page: 1,
      size: 1,
    }
  );

  return !postsWithSameSlug.total;
}

// Buttons condition
const showPublishButton = computed(() => {
  if (!props.publishSupport) {
    return false;
  }

  const {
    [postLabels.PUBLISHED]: published,
    [postLabels.SCHEDULING_PUBLISH]: schedulingPublish,
  } = formState.value.metadata.labels || {};

  return published !== "true" && schedulingPublish !== "true";
});

const showCancelPublishButton = computed(() => {
  const {
    [postLabels.PUBLISHED]: published,
    [postLabels.SCHEDULING_PUBLISH]: schedulingPublish,
  } = formState.value.metadata.labels || {};

  return published === "true" || schedulingPublish === "true";
});
</script>
<template>
  <VModal
    ref="modal"
    :width="700"
    :title="$t('core.post.settings.title')"
    :centered="false"
    @close="emit('close')"
  >
    <template #actions>
      <slot name="actions"></slot>
    </template>

    <FormKit
      id="post-setting-form"
      type="form"
      name="post-setting-form"
      :config="{ validationVisibility: 'submit' }"
      @submit="handleSubmit"
    >
      <div>
        <div class="md:grid! md:grid-cols-4 md:gap-6">
          <div class="md:col-span-1">
            <div class="sticky top-0">
              <span class="text-foreground text-base font-medium">
                {{ $t("core.post.settings.groups.general") }}
              </span>
            </div>
          </div>
          <div
            class="formkit-stack divide-border mt-5 divide-y md:col-span-3 md:mt-0!"
          >
            <FormKit
              v-model="formState.spec.title"
              :label="$t('core.post.settings.fields.title.label')"
              type="text"
              name="title"
              validation="required|length:0,1024"
            ></FormKit>
            <FormKit
              v-model="formState.spec.slug"
              :label="$t('core.post.settings.fields.slug.label')"
              name="slug"
              type="text"
              validation="required|length:0,1024|slugUniqueValidation"
              :validation-rules="{ slugUniqueValidation }"
              :validation-messages="{
                slugUniqueValidation: $t(
                  'core.common.form.validation.slug_unique'
                ),
              }"
              :help="$t('core.post.settings.fields.slug.help')"
            >
              <template #suffix>
                <button
                  v-tooltip="
                    $t('core.post.settings.fields.slug.refresh_message')
                  "
                  type="button"
                  :aria-label="
                    $t('core.post.settings.fields.slug.refresh_message')
                  "
                  class="group hover:bg-surface-hover flex h-full cursor-pointer items-center border-l px-3 transition-all"
                  @click="handleGenerateSlug(true)"
                >
                  <IconRefreshLine
                    class="text-foreground-muted group-hover:text-foreground-secondary h-4 w-4"
                  />
                </button>
              </template>
            </FormKit>
            <FormKit
              v-model="formState.spec.categories"
              :label="$t('core.post.settings.fields.categories.label')"
              name="categories"
              type="categorySelect"
              :multiple="true"
            />
            <FormKit
              v-model="formState.spec.tags"
              :label="$t('core.post.settings.fields.tags.label')"
              name="tags"
              type="tagSelect"
              :multiple="true"
            />
            <FormKit
              v-model="formState.spec.excerpt.autoGenerate"
              name="autoGenerate"
              :label="
                $t('core.post.settings.fields.auto_generate_excerpt.label')
              "
              type="checkbox"
            >
            </FormKit>
            <FormKit
              v-if="!formState.spec.excerpt.autoGenerate"
              v-model="formState.spec.excerpt.raw"
              :label="$t('core.post.settings.fields.raw_excerpt.label')"
              name="raw"
              type="textarea"
              auto-height
              :max-auto-height="200"
              validation="length:0,1024"
            ></FormKit>
            <FormKit
              v-model="formState.spec.cover"
              name="cover"
              width="50%"
              aspect-ratio="16/9"
              :label="$t('core.post.settings.fields.cover.label')"
              type="attachment"
              :accepts="['image/*']"
              validation="length:0,1024"
            ></FormKit>
          </div>
        </div>

        <div class="py-5">
          <div class="border-border border-t"></div>
        </div>

        <div class="md:grid! md:grid-cols-4 md:gap-6">
          <div class="md:col-span-1">
            <div class="sticky top-0">
              <span class="text-foreground text-base font-medium">
                {{ $t("core.post.settings.groups.advanced") }}
              </span>
            </div>
          </div>
          <div
            class="formkit-stack divide-border mt-5 divide-y md:col-span-3 md:mt-0!"
          >
            <FormKit
              v-if="utils.permission.has(['system:users:view'])"
              v-model="formState.spec.owner"
              :label="$t('core.post.settings.fields.owner.label')"
              :effective-role="POST_CONTRIBUTOR_ROLE_NAME"
              type="userSelect"
            ></FormKit>
            <FormKit
              v-model="formState.spec.allowComment"
              :label="$t('core.post.settings.fields.allow_comment.label')"
              type="checkbox"
            ></FormKit>
            <FormKit
              v-model="formState.spec.pinned"
              :label="$t('core.post.settings.fields.pinned.label')"
              name="pinned"
              type="checkbox"
            ></FormKit>
            <FormKit
              v-if="formState.spec.pinned"
              v-model="formState.spec.priority"
              :label="$t('core.post.settings.fields.priority.label')"
              :help="$t('core.post.settings.fields.priority.help')"
              name="priority"
              type="number"
              number="integer"
              validation="required"
            ></FormKit>
            <FormKit
              v-model="formState.spec.visible"
              :options="[
                { label: $t('core.common.select.public'), value: 'PUBLIC' },
                {
                  label: $t('core.common.select.private'),
                  value: 'PRIVATE',
                },
              ]"
              :label="$t('core.post.settings.fields.visible.label')"
              name="visible"
              type="select"
            ></FormKit>
            <FormKit
              v-model="publishTime"
              :label="$t('core.post.settings.fields.publish_time.label')"
              type="datetimepicker"
              :help="publishTimeHelp"
            ></FormKit>
            <FormKit
              v-model="formState.spec.template"
              :options="templates"
              :disabled="templatesLoading || templatesError"
              :label="$t('core.post.settings.fields.template.label')"
              name="template"
              type="select"
            ></FormKit>
          </div>
        </div>
      </div>
    </FormKit>

    <div class="py-5">
      <div class="border-border border-t"></div>
    </div>

    <div class="md:grid! md:grid-cols-4 md:gap-6">
      <div class="md:col-span-1">
        <div class="sticky top-0">
          <span class="text-foreground text-base font-medium">
            {{ $t("core.post.settings.groups.annotations") }}
          </span>
        </div>
      </div>
      <div class="divide-border mt-5 divide-y md:col-span-3 md:mt-0!">
        <AnnotationsForm
          :key="formState.metadata.name"
          ref="annotationsFormRef"
          :value="formState.metadata.annotations"
          kind="Post"
          :form-data="formState"
          group="content.halo.run"
        />
      </div>
    </div>

    <template #footer>
      <div class="flex items-center justify-between">
        <VSpace>
          <VButton
            v-if="showPublishButton"
            :loading="publishing"
            color="primary"
            @click="handlePublishClick()"
          >
            {{
              isScheduledPublish
                ? $t("core.common.buttons.schedule_publish")
                : $t("core.common.buttons.publish")
            }}
          </VButton>
          <VButton
            :loading="isSubmitting"
            color="primary"
            :variant="showPublishButton ? 'outline' : 'solid'"
            @click="handleSaveClick()"
          >
            {{
              showPublishButton
                ? $t("core.common.buttons.save_only")
                : $t("core.common.buttons.save")
            }}
          </VButton>
          <VButton color="neutral" @click="modal?.close()">
            {{ $t("core.common.buttons.close") }}
          </VButton>
        </VSpace>

        <VButton
          v-if="showCancelPublishButton"
          :loading="publishCanceling"
          color="danger"
          variant="ghost"
          @click="handleUnpublish()"
        >
          {{ $t("core.common.buttons.cancel_publish") }}
        </VButton>
      </div>
    </template>
  </VModal>
</template>
