<script lang="ts" setup>
import { useUnsavedChangesGuard } from "@console/composables/use-unsaved-changes-guard";
import type { FormKitSchemaNode } from "@formkit/core";
import {
  IconArrowLeft,
  Toast,
  VButton,
  VCard,
  VLoading,
  VPageHeader,
  VPageShell,
} from "@halo-dev/components";
import { cloneDeep } from "es-toolkit";
import { computed, ref, watch } from "vue";
import { useI18n } from "vue-i18n";
import { useRoute } from "vue-router";
import RiCodeSSlashLine from "~icons/ri/code-s-slash-line";
import { useSchemaData } from "./composables/use-schema-data";
import {
  useSystemConfigGroup,
  useSystemSetting,
} from "./composables/use-system-config";
import { countLines, getSchemaFields } from "./utils/schema";

const GROUP = "codeInjection";
const FORM_ID = "system-setting-code-injection";

const { t } = useI18n();
const route = useRoute();

const { data: setting, isLoading: isSettingLoading } = useSystemSetting();
const { data, isLoading: isDataLoading, save } = useSystemConfigGroup(GROUP);

const fields = computed(() =>
  getSchemaFields(
    setting.value?.spec.forms.find((form) => form.group === GROUP)?.formSchema
  )
);

const selectedName = ref<string>();
const selectedField = computed(
  () =>
    fields.value.find((field) => field.name === selectedName.value) ??
    fields.value[0]
);

const requestedField = computed(() => {
  const field = route.query.field;
  return typeof field === "string" ? field : undefined;
});

watch(
  [requestedField, fields],
  ([requested, available]) => {
    if (!requested || !available.some((field) => field.name === requested)) {
      return;
    }
    selectedName.value = requested;
  },
  { immediate: true }
);

const formValue = ref<Record<string, unknown>>();
const schemaData = useSchemaData(formValue);

watch(
  data,
  (value) => {
    if (value && !formValue.value) {
      formValue.value = cloneDeep(value);
    }
  },
  { immediate: true }
);

// One schema per field: every editor stays mounted and only the selected one
// is shown, so the form value keeps the same keys while switching.
const editorSchemas = computed(() =>
  Object.fromEntries(
    fields.value.map((field) => [
      field.name,
      [
        {
          ...field.node,
          label: undefined,
          help: undefined,
          height: "max(20rem, calc(100dvh - 15rem))",
          // Let the editor use the whole column instead of the input width.
          classes: { inner: { "sm:max-w-lg": false } },
        } as unknown as FormKitSchemaNode,
      ],
    ])
  )
);

const { markSaved } = useUnsavedChangesGuard(FORM_ID);

const isSubmitting = ref(false);

async function handleSubmit(value: Record<string, unknown>) {
  isSubmitting.value = true;
  try {
    await save(cloneDeep(value));
    markSaved(value);
    Toast.success(t("core.common.toast.save_success"));
  } catch (error) {
    console.error(error);
    Toast.error(t("core.common.toast.save_failed_and_retry"));
  } finally {
    isSubmitting.value = false;
  }
}
</script>

<template>
  <VPageShell>
    <template #header>
      <VPageHeader :title="$t('core.setting.sections.code_injection.title')">
        <template #icon>
          <RiCodeSSlashLine />
        </template>
        <template #actions>
          <VButton
            size="sm"
            :route="{ name: 'SystemSetting', query: { tab: GROUP } }"
          >
            <template #icon>
              <IconArrowLeft />
            </template>
            {{ $t("core.common.buttons.back") }}
          </VButton>
          <HasPermission :permissions="['*']">
            <VButton
              size="sm"
              color="primary"
              :loading="isSubmitting"
              :disabled="!formValue"
              @click="$formkit.submit(FORM_ID)"
            >
              {{ $t("core.common.buttons.save") }}
            </VButton>
          </HasPermission>
        </template>
      </VPageHeader>
    </template>

    <VLoading v-if="isSettingLoading || isDataLoading || !formValue" />

    <VCard v-else flush class="max-w-5xl">
      <div class="grid md:grid-cols-[16rem_minmax(0,1fr)]">
        <ul
          class="divide-border border-border divide-y border-b md:border-r md:border-b-0!"
          role="list"
        >
          <li v-for="field in fields" :key="field.name" class="relative">
            <div
              v-show="selectedField?.name === field.name"
              class="bg-primary absolute inset-y-0 left-0 w-0.5"
            />
            <button
              type="button"
              :aria-current="selectedField?.name === field.name"
              class="hover:bg-surface-hover focus-visible:ring-ring flex w-full items-center gap-3 px-4 py-3 text-left transition-colors focus-visible:ring-2 focus-visible:outline-hidden focus-visible:ring-inset"
              @click="selectedName = field.name"
            >
              <span
                class="text-foreground min-w-0 flex-1 truncate text-sm font-medium"
              >
                {{ field.label || field.name }}
              </span>
              <span class="text-foreground-muted flex-none text-xs">
                {{
                  countLines(formValue[field.name])
                    ? $t(
                        "core.setting.summary.lines",
                        countLines(formValue[field.name])
                      )
                    : $t("core.setting.summary.not_set")
                }}
              </span>
            </button>
          </li>
        </ul>

        <div class="min-w-0 p-4">
          <div v-if="selectedField" class="mb-3">
            <h2 class="text-foreground text-sm font-medium">
              {{ selectedField.label || selectedField.name }}
            </h2>
            <p
              v-if="selectedField.help"
              class="text-foreground-muted mt-0.5 text-xs"
            >
              {{ selectedField.help }}
            </p>
          </div>
          <FormKit
            :id="FORM_ID"
            v-model="formValue"
            :name="FORM_ID"
            :preserve="true"
            :actions="false"
            type="form"
            @submit="handleSubmit"
          >
            <!-- A single child, so the form's dividers stay hidden. -->
            <div>
              <div
                v-for="field in fields"
                v-show="selectedField?.name === field.name"
                :key="field.name"
              >
                <FormKitSchema
                  :schema="editorSchemas[field.name]"
                  :data="schemaData"
                />
              </div>
            </div>
          </FormKit>
        </div>
      </div>
    </VCard>
  </VPageShell>
</template>
