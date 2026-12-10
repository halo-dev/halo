<script lang="ts" setup>
import useSlugify from "@console/composables/use-slugify";
import type { FormKitNode } from "@formkit/core";
import { publicApiClient } from "@halo-dev/api-client";
import { IconRefreshLine } from "@halo-dev/components";
import { FormType, utils } from "@halo-dev/ui-shared";
import { computed, ref } from "vue";
import { useI18n } from "vue-i18n";
import type { PostFormState } from "../types";

const { t } = useI18n();

const props = withDefaults(
  defineProps<{
    name?: string;
    formState?: PostFormState;
    updateMode?: boolean;
  }>(),
  {
    name: undefined,
    formState: undefined,
    updateMode: false,
  }
);

const internalFormState = ref<PostFormState>(
  props.formState || {
    title: "",
    slug: "",
    categories: [],
    tags: [],
    excerptAutoGenerate: true,
    excerptRaw: "",
    allowComment: true,
    visible: "PUBLIC",
    publishTime: undefined,
    cover: undefined,
  }
);

const emit = defineEmits<{
  (event: "submit", data: PostFormState): void;
}>();

function onSubmit(data: PostFormState) {
  emit("submit", {
    ...data,
    publishTime: data.publishTime
      ? utils.date.toISOString(data.publishTime)
      : undefined,
  });
}

// slug
const { handleGenerateSlug } = useSlugify(
  computed(() => internalFormState.value?.title || ""),
  computed({
    get() {
      return internalFormState.value?.slug || "";
    },
    set(value) {
      internalFormState.value.slug = value;
    },
  }),
  computed(() => !props.updateMode),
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

  if (props.name) {
    fieldSelector.push(`metadata.name!=${props.name}`);
  }

  const { data: postsWithSameSlug } =
    await publicApiClient.content.post.queryPosts({
      fieldSelector,
      page: 1,
      size: 1,
    });

  return !postsWithSameSlug.total;
}

const isScheduledPublish = computed(() => {
  const { publishTime } = internalFormState.value;
  return publishTime && new Date(publishTime) > new Date();
});

const publishTimeHelp = computed(() => {
  return isScheduledPublish.value
    ? t("core.post.settings.fields.publish_time.help.schedule_publish", {
        datetime: utils.date.format(internalFormState.value.publishTime),
      })
    : "";
});
</script>

<template>
  <!-- @vue-ignore -->
  <FormKit
    id="post-setting-form"
    v-model="internalFormState"
    type="form"
    name="post-setting-form"
    :config="{ validationVisibility: 'submit' }"
    @submit="onSubmit"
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
            :label="$t('core.post.settings.fields.title.label')"
            type="text"
            name="title"
            validation="required|length:0,1024"
          ></FormKit>
          <FormKit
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
                v-tooltip="$t('core.post.settings.fields.slug.refresh_message')"
                :aria-label="
                  $t('core.post.settings.fields.slug.refresh_message')
                "
                class="group hover:bg-surface-hover flex h-full cursor-pointer items-center border-l px-3 transition-all"
                type="button"
                @click="handleGenerateSlug(true)"
              >
                <IconRefreshLine
                  aria-hidden="true"
                  class="text-foreground-muted group-hover:text-foreground-secondary h-4 w-4"
                />
              </button>
            </template>
          </FormKit>
          <FormKit
            :label="$t('core.post.settings.fields.categories.label')"
            name="categories"
            type="categorySelect"
            :multiple="true"
          />
          <FormKit
            :label="$t('core.post.settings.fields.tags.label')"
            name="tags"
            type="tagSelect"
            :multiple="true"
          />
          <FormKit
            :value="true"
            name="excerptAutoGenerate"
            :label="$t('core.post.settings.fields.auto_generate_excerpt.label')"
            type="checkbox"
          >
          </FormKit>
          <FormKit
            v-if="!internalFormState.excerptAutoGenerate"
            :label="$t('core.post.settings.fields.raw_excerpt.label')"
            name="excerptRaw"
            type="textarea"
            auto-height
            :max-auto-height="200"
            validation="length:0,1024"
          ></FormKit>
          <HasPermission
            :permissions="['system:attachments:view', 'uc:attachments:manage']"
          >
            <FormKit
              name="cover"
              :label="$t('core.post.settings.fields.cover.label')"
              type="attachment"
              width="50%"
              aspect-ratio="16/9"
              :accepts="['image/*']"
              validation="length:0,1024"
            ></FormKit>
          </HasPermission>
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
            name="allowComment"
            :label="$t('core.post.settings.fields.allow_comment.label')"
            type="checkbox"
          ></FormKit>
          <FormKit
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
            name="publishTime"
            :label="$t('core.post.settings.fields.publish_time.label')"
            type="datetimepicker"
            :help="publishTimeHelp"
          ></FormKit>
        </div>
      </div>
    </div>
  </FormKit>
</template>
