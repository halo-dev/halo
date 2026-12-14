<script lang="ts" setup>
import type {
  FormKitNode,
  FormKitSchemaCondition,
  FormKitSchemaNode,
} from "@formkit/core";
import { Dialog, Toast, VButton, VLoading } from "@halo-dev/components";
import { utils } from "@halo-dev/ui-shared";
import { cloneDeep, isEqual } from "es-toolkit";
import { computed, nextTick, onBeforeUnmount, ref, watch } from "vue";
import { useI18n } from "vue-i18n";
import { useRouter } from "vue-router";
import RiPencilLine from "~icons/ri/pencil-line";
import { useSchemaData } from "../composables/use-schema-data";
import { useSettingsDirtyState } from "../composables/use-settings-dirty-state";
import { useSystemConfigGroup } from "../composables/use-system-config";
import type { SettingSchemaNode, SettingSection } from "../sections/types";
import SchemaSummary from "./SchemaSummary.vue";
import SchemaSwitchList from "./SchemaSwitchList.vue";
import SettingSectionCard from "./SettingSectionCard.vue";

const props = withDefaults(
  defineProps<{
    section: SettingSection;
    searchHits?: string[];
  }>(),
  {
    searchHits: () => [],
  }
);

const { t } = useI18n();
const router = useRouter();
const dirtyState = useSettingsDirtyState();

const group = computed(() => props.section.id);
const definition = computed(() => props.section.definition);
const schema = computed(
  () => (props.section.form?.formSchema ?? []) as SettingSchemaNode[]
);
const fields = computed(() => props.section.fields);

const { data, isLoading, save } = useSystemConfigGroup(group);

const canEdit = utils.permission.has(["*"]);

// A group of plain switches saves each toggle; anything else (e.g. a field
// added to the group later) needs the editor.
const isInstant = computed(
  () =>
    !!definition.value?.instant &&
    fields.value.length > 0 &&
    fields.value.every(
      (field) =>
        field.type === "checkbox" &&
        field.node.options === undefined &&
        !field.conditional
    )
);

const editing = ref(false);
const isSubmitting = ref(false);
const formId = computed(() => `system-setting-${group.value}`);
const formValue = ref<Record<string, unknown>>({});
const schemaData = useSchemaData(formValue);
// Values once FormKit has applied the schema defaults, to compare against.
const baseline = ref<Record<string, unknown>>();

const isDirty = computed(
  () =>
    editing.value &&
    baseline.value !== undefined &&
    !isEqual(formValue.value, baseline.value)
);

watch(isDirty, (dirty) => dirtyState?.setDirty(group.value, dirty));
onBeforeUnmount(() => dirtyState?.setDirty(group.value, false));

const editSchema = computed(() => {
  const cloned = cloneDeep(schema.value);
  return (definition.value?.transformSchema?.(cloned) ?? cloned) as (
    | FormKitSchemaCondition
    | FormKitSchemaNode
  )[];
});

function handleEdit() {
  if (definition.value?.editRoute) {
    router.push(definition.value.editRoute);
    return;
  }
  formValue.value = cloneDeep(data.value ?? {});
  baseline.value = undefined;
  editing.value = true;
}

async function handleFormNode(node: FormKitNode) {
  await nextTick();
  await node.settled;
  baseline.value = cloneDeep(formValue.value);
}

function stopEditing() {
  editing.value = false;
  baseline.value = undefined;
}

function handleCancel() {
  if (!isDirty.value) {
    stopEditing();
    return;
  }
  Dialog.warning({
    title: t("core.setting.discard.title"),
    description: t("core.setting.discard.description"),
    confirmText: t("core.setting.discard.confirm_text"),
    confirmType: "danger",
    onConfirm: stopEditing,
  });
}

async function handleSubmit(value: Record<string, unknown>) {
  isSubmitting.value = true;
  try {
    await save(cloneDeep(value));
    Toast.success(t("core.common.toast.save_success"));
    stopEditing();
  } catch (error) {
    console.error(error);
    Toast.error(t("core.common.toast.save_failed_and_retry"));
  } finally {
    isSubmitting.value = false;
  }
}
</script>

<template>
  <SettingSectionCard
    :title="section.title"
    :icon="section.icon"
    :editing="editing"
    :search-hits="searchHits"
    :flush="!editing"
  >
    <template v-if="canEdit && !isInstant" #actions>
      <template v-if="editing">
        <VButton size="sm" :disabled="isSubmitting" @click="handleCancel">
          {{ $t("core.common.buttons.cancel") }}
        </VButton>
        <VButton
          size="sm"
          color="primary"
          :loading="isSubmitting"
          @click="$formkit.submit(formId)"
        >
          {{ $t("core.common.buttons.save") }}
        </VButton>
      </template>
      <VButton
        v-else
        class="setting-section-edit"
        size="sm"
        variant="ghost"
        :label="$t('core.common.buttons.edit')"
        :disabled="isLoading"
        @click="handleEdit"
      >
        <template #icon>
          <RiPencilLine />
        </template>
      </VButton>
    </template>

    <VLoading v-if="isLoading" />

    <SchemaSwitchList
      v-else-if="isInstant"
      :fields="fields"
      :data="data"
      :disabled="!canEdit"
      :save="save"
    />

    <div v-else-if="editing" class="space-y-4">
      <div
        v-if="definition?.livePreview && definition.summary"
        class="bg-surface-subtle rounded-base p-4"
      >
        <component
          :is="definition.summary"
          :data="formValue"
          :schema="schema"
          :preview-only="true"
        />
      </div>
      <FormKit
        :id="formId"
        v-model="formValue"
        :name="formId"
        :preserve="true"
        :actions="false"
        type="form"
        @node="handleFormNode"
        @submit="handleSubmit"
      >
        <FormKitSchema :schema="editSchema" :data="schemaData" />
      </FormKit>
    </div>

    <div v-else class="divide-border divide-y">
      <component
        :is="definition.summary"
        v-if="definition?.summary"
        :data="data ?? {}"
        :schema="schema"
      />
      <SchemaSummary
        :fields="fields"
        :data="data"
        :exclude="definition?.summaryFields"
      />
    </div>
  </SettingSectionCard>
</template>

<style scoped>
.setting-section-edit :deep(.btn-icon) {
  width: 0.875rem;
  height: 0.875rem;
  color: var(--ui-color-foreground-muted);
  transition: color 0.15s ease;
}

.setting-section-edit:hover :deep(.btn-icon),
.setting-section-edit:focus-visible :deep(.btn-icon) {
  color: var(--ui-color-foreground-secondary);
}
</style>
