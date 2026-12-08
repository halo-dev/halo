<script lang="ts" setup>
import useSlugify from "@console/composables/use-slugify";
import { useThemeCustomTemplates } from "@console/modules/interface/themes/composables/use-theme";
import { reset, submitForm, type FormKitNode } from "@formkit/core";
import type { Category } from "@halo-dev/api-client";
import { consoleApiClient, coreApiClient } from "@halo-dev/api-client";
import {
  IconRefreshLine,
  Toast,
  VButton,
  VModal,
  VSpace,
} from "@halo-dev/components";
import { FormType } from "@halo-dev/ui-shared";
import { useQueryClient } from "@tanstack/vue-query";
import { cloneDeep } from "es-toolkit";
import { computed, onMounted, ref } from "vue";
import { useI18n } from "vue-i18n";
import SubmitButton from "@/components/button/SubmitButton.vue";
import type AnnotationsForm from "@/components/form/AnnotationsForm.vue";
import { setFocus } from "@/formkit/utils/focus";
import { buildCategoryParentMovePosition } from "../utils";

const props = withDefaults(
  defineProps<{
    category?: Category;
    parentCategory?: Category;
  }>(),
  {
    category: undefined,
    parentCategory: undefined,
  }
);

const emit = defineEmits<{
  (event: "close"): void;
}>();

const queryClient = useQueryClient();
const { t } = useI18n();

const formState = ref<Category>({
  spec: {
    displayName: "",
    slug: "",
    description: "",
    cover: "",
    template: "",
    postTemplate: "",
    priority: 0,
    preventParentPostCascadeQuery: false,
  },
  status: {},
  apiVersion: "content.halo.run/v1alpha1",
  kind: "Category",
  metadata: {
    name: "",
    generateName: "category-",
  },
});
const selectedParentCategory = ref<string>(
  props.parentCategory?.metadata.name || props.category?.spec.parent || ""
);
const originalParentCategory = ref<string>(props.category?.spec.parent || "");
const saving = ref(false);
const modal = ref<InstanceType<typeof VModal> | null>(null);
const keepAddingSubmit = ref(false);

const isUpdateMode = !!props.category;

const modalTitle = props.category
  ? t("core.post_category.editing_modal.titles.update")
  : t("core.post_category.editing_modal.titles.create");

const annotationsFormRef = ref<InstanceType<typeof AnnotationsForm>>();

const excludedParentNames = computed(() => {
  return props.category?.metadata.name ? [props.category.metadata.name] : [];
});

const isChildCategory = computed(() => !!selectedParentCategory.value);

const refreshCategories = () => {
  return queryClient.invalidateQueries({ queryKey: ["post-categories"] });
};

const handleSaveCategory = async () => {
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

  try {
    saving.value = true;
    if (isUpdateMode) {
      await coreApiClient.content.category.updateCategory({
        name: formState.value.metadata.name,
        category: formState.value,
      });

      const positionRequest = buildCategoryParentMovePosition(
        formState.value.metadata.name,
        originalParentCategory.value,
        selectedParentCategory.value
      );

      if (positionRequest) {
        try {
          await consoleApiClient.content.category.updateCategoryPosition({
            name: positionRequest.name,
            categoryPositionRequest: {
              parentName: positionRequest.parentName,
              beforeName: positionRequest.beforeName,
            },
          });
        } catch (e) {
          console.error("Failed to update category parent", e);
          await refreshCategories();
          Toast.error(t("core.common.toast.save_failed_and_retry"));
          return;
        }
      }
    } else {
      const parentName = selectedParentCategory.value || undefined;
      if (parentName) {
        formState.value.spec.parent = parentName;
      } else {
        delete formState.value.spec.parent;
      }

      formState.value.spec.priority = await getNextPriority(parentName);

      await coreApiClient.content.category.createCategory({
        category: formState.value,
      });
    }

    await refreshCategories();

    if (keepAddingSubmit.value) {
      reset("category-form");
    } else {
      modal.value?.close();
    }

    Toast.success(t("core.common.toast.save_success"));
  } catch (e) {
    console.error("Failed to save category", e);
  } finally {
    saving.value = false;
  }
};

const handleSubmit = (keepAdding = false) => {
  keepAddingSubmit.value = keepAdding;
  submitForm("category-form");
};

async function getNextPriority(parentName?: string) {
  const { data } = await coreApiClient.content.category.listCategory({
    page: 1,
    size: 1000,
  });

  return data.items.filter((category) => {
    if (parentName) {
      return category.spec.parent === parentName;
    }
    return !category.spec.parent;
  }).length;
}

onMounted(() => {
  if (props.category) {
    formState.value = cloneDeep(props.category);
  }
  setFocus("displayNameInput");
});

// custom templates
const {
  templates,
  isInitialLoading: templatesLoading,
  isError: templatesError,
} = useThemeCustomTemplates("category", () => formState.value.spec.template);
const { templates: postTemplates } = useThemeCustomTemplates(
  "post",
  () => formState.value.spec.postTemplate
);

// slug
const { handleGenerateSlug } = useSlugify(
  computed(() => formState.value.spec.displayName),
  computed({
    get() {
      return formState.value.spec.slug;
    },
    set(value) {
      formState.value.spec.slug = value;
    },
  }),
  computed(() => !isUpdateMode),
  FormType.CATEGORY
);

// fixme: check if slug is unique
// Finally, we need to check if the slug is unique in the database
async function slugUniqueValidation(node: FormKitNode) {
  const value = node.value;
  if (!value) {
    return true;
  }

  const fieldSelector = [`spec.slug=${value}`];

  if (props.category) {
    fieldSelector.push(`metadata.name!=${props.category.metadata.name}`);
  }

  const { data: categoriesWithSameSlug } =
    await coreApiClient.content.category.listCategory({
      fieldSelector,
      page: 1,
      size: 1,
    });

  return !categoriesWithSameSlug.total;
}
</script>
<template>
  <VModal
    ref="modal"
    mount-to-body
    :title="modalTitle"
    :width="700"
    :centered="false"
    @close="emit('close')"
  >
    <FormKit
      id="category-form"
      type="form"
      name="category-form"
      :config="{ validationVisibility: 'submit' }"
      @submit="handleSaveCategory"
    >
      <div>
        <div class="md:grid! md:grid-cols-4 md:gap-6">
          <div class="md:col-span-1">
            <div class="sticky top-0">
              <span class="text-foreground text-base font-medium">
                {{ $t("core.post_category.editing_modal.groups.general") }}
              </span>
            </div>
          </div>
          <div
            class="formkit-stack divide-border mt-5 divide-y md:col-span-3 md:mt-0!"
          >
            <FormKit
              v-model="selectedParentCategory"
              type="categorySelect"
              :excluded-names="excludedParentNames"
              :allow-create="!isUpdateMode"
              :label="
                $t('core.post_category.editing_modal.fields.parent.label')
              "
            ></FormKit>
            <FormKit
              id="displayNameInput"
              v-model="formState.spec.displayName"
              name="displayName"
              :label="
                $t('core.post_category.editing_modal.fields.display_name.label')
              "
              type="text"
              validation="required|length:0,512"
            ></FormKit>
            <FormKit
              v-model="formState.spec.slug"
              :help="$t('core.post_category.editing_modal.fields.slug.help')"
              name="slug"
              :label="$t('core.post_category.editing_modal.fields.slug.label')"
              type="text"
              validation="required|length:0,512|slugUniqueValidation"
              :validation-rules="{ slugUniqueValidation }"
              :validation-messages="{
                slugUniqueValidation: $t(
                  'core.common.form.validation.slug_unique'
                ),
              }"
            >
              <template #suffix>
                <button
                  v-tooltip="
                    $t(
                      'core.post_category.editing_modal.fields.slug.refresh_message'
                    )
                  "
                  type="button"
                  :aria-label="
                    $t(
                      'core.post_category.editing_modal.fields.slug.refresh_message'
                    )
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
              v-model="formState.spec.template"
              :options="templates"
              :disabled="templatesLoading || templatesError"
              :label="
                $t('core.post_category.editing_modal.fields.template.label')
              "
              :help="
                $t('core.post_category.editing_modal.fields.template.help')
              "
              type="select"
              name="template"
            ></FormKit>
            <FormKit
              v-model="formState.spec.postTemplate"
              :options="postTemplates"
              :disabled="templatesLoading || templatesError"
              :label="
                $t(
                  'core.post_category.editing_modal.fields.post_template.label'
                )
              "
              :help="
                $t('core.post_category.editing_modal.fields.post_template.help')
              "
              type="select"
              name="postTemplate"
            ></FormKit>
            <FormKit
              v-model="formState.spec.cover"
              :help="$t('core.post_category.editing_modal.fields.cover.help')"
              name="cover"
              :label="$t('core.post_category.editing_modal.fields.cover.label')"
              type="attachment"
              :accepts="['image/*']"
              validation="length:0,1024"
            ></FormKit>
            <FormKit
              v-model="formState.spec.hideFromList"
              :disabled="isChildCategory"
              :label="
                $t(
                  'core.post_category.editing_modal.fields.hide_from_list.label'
                )
              "
              :help="
                $t(
                  'core.post_category.editing_modal.fields.hide_from_list.help'
                )
              "
              type="checkbox"
              name="hideFromList"
            ></FormKit>
            <FormKit
              v-model="formState.spec.preventParentPostCascadeQuery"
              :label="
                $t(
                  'core.post_category.editing_modal.fields.prevent_parent_post_cascade_query.label'
                )
              "
              :help="
                $t(
                  'core.post_category.editing_modal.fields.prevent_parent_post_cascade_query.help'
                )
              "
              type="checkbox"
              name="preventParentPostCascadeQuery"
            ></FormKit>
            <FormKit
              v-model="formState.spec.description"
              name="description"
              :help="
                $t('core.post_category.editing_modal.fields.description.help')
              "
              :label="
                $t('core.post_category.editing_modal.fields.description.label')
              "
              type="textarea"
              auto-height
              :max-auto-height="200"
              validation="length:0,200"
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
            {{ $t("core.post_category.editing_modal.groups.annotations") }}
          </span>
        </div>
      </div>
      <div class="divide-border mt-5 divide-y md:col-span-3 md:mt-0!">
        <AnnotationsForm
          :key="formState.metadata.name"
          ref="annotationsFormRef"
          :form-data="formState"
          :value="formState.metadata.annotations"
          kind="Category"
          group="content.halo.run"
        />
      </div>
    </div>

    <template #footer>
      <div class="flex justify-between">
        <VSpace>
          <SubmitButton
            :loading="saving && !keepAddingSubmit"
            :disabled="saving && keepAddingSubmit"
            color="primary"
            :text="$t('core.common.buttons.submit')"
            @submit="handleSubmit"
          >
          </SubmitButton>
          <VButton
            v-if="!isUpdateMode"
            :loading="saving && keepAddingSubmit"
            :disabled="saving && !keepAddingSubmit"
            @click="handleSubmit(true)"
          >
            {{ $t("core.common.buttons.save_and_continue") }}
          </VButton>
        </VSpace>
        <VButton @click="modal?.close()">
          {{ $t("core.common.buttons.cancel") }}
        </VButton>
      </div>
    </template>
  </VModal>
</template>
