<script lang="ts" setup>
import type { FormKitNode } from "@formkit/core";
import { cloneDeep } from "es-toolkit";
import { computed, nextTick, reactive, ref, shallowRef, watch } from "vue";
import {
  fieldNames,
  groupVisualFields,
  pickFieldValues,
  renderableFields,
} from "../formkit-schema";
import type { VisualField, VisualSettings } from "../types";

const props = defineProps<{
  formId: string;
  fields: VisualField[];
  settings: VisualSettings;
  variant?: string;
  externalRevision: number;
}>();

const emit = defineEmits<{
  (event: "update:settings", settings: VisualSettings): void;
}>();

const formValue = ref<VisualSettings>(cloneDeep(props.settings));
// `FormKitSchema` writes its `slots` into the data object it receives, so keep
// a mirror instead of handing it the value that is saved to the document.
const schemaData = reactive<VisualSettings>({});
const formNode = shallowRef<FormKitNode>();

const groups = computed(() => groupVisualFields(props.fields, props.variant));

const formKey = computed(
  () => `${props.formId}:${props.variant || ""}:${props.externalRevision}`
);

watch(
  formValue,
  (value) => {
    Object.assign(schemaData, value);
  },
  { deep: true, immediate: true }
);

watch(
  () => [props.formId, props.variant, props.externalRevision],
  () => {
    formValue.value = cloneDeep(props.settings);
  }
);

function handleNode(node: FormKitNode) {
  formNode.value = node;
}

function handleInput(value: unknown) {
  const values = cloneDeep((value || {}) as VisualSettings);
  Object.assign(formValue.value, values);
  emit(
    "update:settings",
    pickFieldValues(values, fieldNames(props.fields, props.variant))
  );
}

// FormKit falls back to `form.submit()` when no submit handler is provided,
// which would navigate away from the editor. Saving is handled at the editor
// level, so the form only needs to stop that fallback.
function handleSubmit() {}

async function validate(): Promise<boolean> {
  const node = formNode.value;
  if (!node) {
    return true;
  }
  node.submit();
  await node.settled;
  await nextTick();
  return node.context?.state.valid !== false;
}

defineExpose({
  validate,
});
</script>

<template>
  <FormKit
    :id="formId"
    :key="formKey"
    :name="formId"
    :preserve="true"
    :value="formValue"
    type="form"
    @input="handleInput"
    @node="handleNode"
    @submit="handleSubmit"
  >
    <div v-if="groups.length" class="space-y-5">
      <fieldset v-for="group in groups" :key="group.id">
        <legend
          v-if="group.label"
          class="text-foreground mb-3 text-xs font-semibold tracking-wide uppercase"
        >
          {{ group.label }}
        </legend>
        <FormKitSchema
          :schema="renderableFields(group.fields)"
          :data="schemaData"
        />
      </fieldset>
    </div>
    <p v-else class="text-foreground-muted text-sm">
      <slot name="empty" />
    </p>
  </FormKit>
</template>
