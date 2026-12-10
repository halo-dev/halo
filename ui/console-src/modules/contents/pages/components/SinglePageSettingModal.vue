<script lang="ts" setup>
import useSlugify from "@console/composables/use-slugify";
import { useThemeCustomTemplates } from "@console/modules/interface/themes/composables/use-theme";
import { submitForm, type FormKitNode } from "@formkit/core";
import type { SinglePage } from "@halo-dev/api-client";
import { coreApiClient } from "@halo-dev/api-client";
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
import { singlePageLabels } from "@/constants/labels";
import { usePageUpdateMutate } from "../composables/use-page-update-mutate";

const props = withDefaults(
  defineProps<{
    singlePage?: SinglePage;
    publishSupport?: boolean;
    onlyEmit?: boolean;
  }>(),
  {
    singlePage: undefined,
    publishSupport: true,
    onlyEmit: false,
  }
);

const emit = defineEmits<{
  (event: "close"): void;
  (event: "saved", singlePage: SinglePage): void;
  (event: "published", singlePage: SinglePage): void;
}>();

const { t } = useI18n();

const formState = ref<SinglePage>({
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
  },
});
const modal = ref<InstanceType<typeof VModal> | null>(null);
const isSubmitting = ref(false);
const publishing = ref(false);
const publishCanceling = ref(false);
const submitType = ref<"publish" | "save">();
const publishTime = ref<string | undefined>(undefined);

const isUpdateMode = !!props.singlePage;

const annotationsFormRef = ref<InstanceType<typeof AnnotationsForm>>();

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
    submitForm("singlePage-setting-form");
  });
};

const handlePublishClick = () => {
  submitType.value = "publish";

  nextTick(() => {
    submitForm("singlePage-setting-form");
  });
};

// Fix me:
// Force update singlePage settings,
// because currently there may be errors caused by changes in version due to asynchronous processing.
const { mutateAsync: singlePageUpdateMutate } = usePageUpdateMutate();

const handleSave = async () => {
  await annotationsFormRef.value?.handleSubmit();

  const { customAnnotations, annotations, customFormInvalid, specFormInvalid } =
    annotationsFormRef.value || {};
  if (customFormInvalid || specFormInvalid) {
    return;
  }

  formState.value.metadata.annotations = {
    ...annotations,
    ...customAnnotations,
  };

  if (props.onlyEmit) {
    emit("saved", formState.value);
    modal.value?.close();
    return;
  }

  try {
    isSubmitting.value = true;

    const { data } = isUpdateMode
      ? await singlePageUpdateMutate(formState.value)
      : await coreApiClient.content.singlePage.createSinglePage({
          singlePage: formState.value,
        });

    formState.value = data;
    emit("saved", data);

    modal.value?.close();

    Toast.success(t("core.common.toast.save_success"));
  } catch (error) {
    console.error("Failed to save single page", error);
  } finally {
    isSubmitting.value = false;
  }
};

const handlePublish = async () => {
  await annotationsFormRef.value?.handleSubmit();

  const { customAnnotations, annotations, customFormInvalid, specFormInvalid } =
    annotationsFormRef.value || {};
  if (customFormInvalid || specFormInvalid) {
    return;
  }

  formState.value.metadata.annotations = {
    ...annotations,
    ...customAnnotations,
  };

  if (props.onlyEmit) {
    emit("published", formState.value);
    modal.value?.close();
    return;
  }

  try {
    publishing.value = true;

    const singlePageToUpdate = cloneDeep(formState.value);

    singlePageToUpdate.spec.releaseSnapshot =
      singlePageToUpdate.spec.headSnapshot;
    singlePageToUpdate.spec.publish = true;

    const { data } = await coreApiClient.content.singlePage.updateSinglePage({
      name: formState.value.metadata.name,
      singlePage: singlePageToUpdate,
    });

    formState.value = data;

    emit("published", data);

    modal.value?.close();

    Toast.success(t("core.common.toast.publish_success"));
  } catch (error) {
    console.error("Failed to publish single page", error);
  } finally {
    publishing.value = false;
  }
};

const handleUnpublish = async () => {
  try {
    publishCanceling.value = true;

    const { data: singlePage } =
      await coreApiClient.content.singlePage.getSinglePage({
        name: formState.value.metadata.name,
      });

    const singlePageToUpdate = cloneDeep(singlePage);
    singlePageToUpdate.spec.publish = false;

    const { data } = await coreApiClient.content.singlePage.updateSinglePage({
      name: formState.value.metadata.name,
      singlePage: singlePageToUpdate,
    });

    formState.value = data;

    modal.value?.close();

    Toast.success(t("core.common.toast.cancel_publish_success"));
  } catch (error) {
    console.error("Failed to unpublish single page", error);
  } finally {
    publishCanceling.value = false;
  }
};

watch(
  () => props.singlePage,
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

// custom templates
const {
  templates,
  isInitialLoading: templatesLoading,
  isError: templatesError,
} = useThemeCustomTemplates("page", () => formState.value.spec.template);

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
  computed(() => !isUpdateMode),
  FormType.SINGLE_PAGE
);

// fixme: check if slug is unique
// Finally, we need to check if the slug is unique in the database
async function slugUniqueValidation(node: FormKitNode) {
  const value = node.value;
  if (!value) {
    return true;
  }

  const fieldSelector = [`spec.slug=${value}`];

  if (isUpdateMode) {
    fieldSelector.push(`metadata.name!=${formState.value.metadata.name}`);
  }

  const { data: pagesWithSameSlug } =
    await coreApiClient.content.singlePage.listSinglePage({
      fieldSelector,
      page: 1,
      size: 1,
    });

  return !pagesWithSameSlug.total;
}

const showPublishButton = computed(() => {
  return (
    props.publishSupport &&
    formState.value.metadata.labels?.[singlePageLabels.PUBLISHED] !== "true"
  );
});
</script>

<template>
  <VModal
    ref="modal"
    :width="700"
    :title="$t('core.page.settings.title')"
    :centered="false"
    @close="emit('close')"
  >
    <template #actions>
      <slot name="actions"></slot>
    </template>

    <FormKit
      id="singlePage-setting-form"
      type="form"
      name="singlePage-setting-form"
      :config="{ validationVisibility: 'submit' }"
      @submit="handleSubmit"
    >
      <div>
        <div class="md:grid! md:grid-cols-4 md:gap-6">
          <div class="md:col-span-1">
            <div class="sticky top-0">
              <span class="text-foreground text-base font-medium">
                {{ $t("core.page.settings.groups.general") }}
              </span>
            </div>
          </div>
          <div
            class="formkit-stack divide-border mt-5 divide-y md:col-span-3 md:mt-0!"
          >
            <FormKit
              v-model="formState.spec.title"
              :label="$t('core.page.settings.fields.title.label')"
              type="text"
              name="title"
              validation="required|length:0,1024"
            ></FormKit>
            <FormKit
              v-model="formState.spec.slug"
              :label="$t('core.page.settings.fields.slug.label')"
              name="slug"
              type="text"
              validation="required|length:0,1024|slugUniqueValidation"
              :validation-rules="{ slugUniqueValidation }"
              :validation-messages="{
                slugUniqueValidation: $t(
                  'core.common.form.validation.slug_unique'
                ),
              }"
              :help="$t('core.page.settings.fields.slug.help')"
            >
              <template #suffix>
                <button
                  v-tooltip="
                    $t('core.page.settings.fields.slug.refresh_message')
                  "
                  type="button"
                  :aria-label="
                    $t('core.page.settings.fields.slug.refresh_message')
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
              v-model="formState.spec.excerpt.autoGenerate"
              name="autoGenerate"
              :label="
                $t('core.page.settings.fields.auto_generate_excerpt.label')
              "
              type="checkbox"
            >
            </FormKit>
            <FormKit
              v-if="!formState.spec.excerpt.autoGenerate"
              v-model="formState.spec.excerpt.raw"
              name="raw"
              :label="$t('core.page.settings.fields.raw_excerpt.label')"
              type="textarea"
              validation="length:0,1024"
              auto-height
              :max-auto-height="200"
            ></FormKit>
            <FormKit
              v-model="formState.spec.cover"
              :label="$t('core.page.settings.fields.cover.label')"
              type="attachment"
              name="cover"
              width="50%"
              aspect-ratio="16/9"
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
                {{ $t("core.page.settings.groups.advanced") }}
              </span>
            </div>
          </div>
          <div
            class="formkit-stack divide-border mt-5 divide-y md:col-span-3 md:mt-0!"
          >
            <FormKit
              v-model="formState.spec.allowComment"
              name="allowComment"
              :label="$t('core.page.settings.fields.allow_comment.label')"
              type="checkbox"
            ></FormKit>
            <FormKit
              v-model="formState.spec.pinned"
              :label="$t('core.page.settings.fields.pinned.label')"
              name="pinned"
              type="checkbox"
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
              :label="$t('core.page.settings.fields.visible.label')"
              name="visible"
              type="select"
            ></FormKit>
            <FormKit
              v-model="publishTime"
              :label="$t('core.page.settings.fields.publish_time.label')"
              type="datetimepicker"
              name="publishTime"
            ></FormKit>
            <FormKit
              v-model="formState.spec.template"
              :options="templates"
              :disabled="templatesLoading || templatesError"
              :label="$t('core.page.settings.fields.template.label')"
              type="select"
              name="template"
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
            {{ $t("core.page.settings.groups.annotations") }}
          </span>
        </div>
      </div>
      <div class="divide-border mt-5 divide-y md:col-span-3 md:mt-0!">
        <AnnotationsForm
          :key="formState.metadata.name"
          ref="annotationsFormRef"
          :form-data="formState"
          :value="formState.metadata.annotations"
          kind="SinglePage"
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
            {{ $t("core.common.buttons.publish") }}
          </VButton>
          <VButton
            :loading="isSubmitting"
            color="primary"
            :variant="showPublishButton ? 'outline' : 'solid'"
            @click="handleSaveClick"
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
          v-if="
            formState.metadata.labels?.[singlePageLabels.PUBLISHED] === 'true'
          "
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
