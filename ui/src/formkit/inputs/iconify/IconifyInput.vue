<script setup lang="ts">
import type { FormKitFrameworkContext } from "@formkit/core";
import {
  IconClose,
  VButton,
  type VPopoverPlacement,
  VPopover,
} from "@halo-dev/components";
import { utils } from "@halo-dev/ui-shared";
import { Icon } from "@iconify/vue";
import {
  computed,
  provide,
  useTemplateRef,
  type PropType,
  type Ref,
} from "vue";
import RiCodeSSlashLine from "~icons/ri/code-s-slash-line";
import IconifyPicker from "./IconifyPicker.vue";
import { sanitizeIconSvg } from "./sanitize-icon-svg";
import type { IconifyFormat, IconifySizing, IconifyValue } from "./types";

const props = defineProps({
  context: {
    type: Object as PropType<FormKitFrameworkContext>,
    required: true,
  },
});

const format = computed(() => props.context.format as IconifyFormat);
const valueOnly = computed(() => props.context.valueOnly as boolean);
const sizing = computed(() => props.context.sizing as IconifySizing);

const currentIconifyValue = computed(() => {
  const value = props.context._value;

  if (!value) {
    return undefined;
  }

  if (valueOnly.value) {
    return {
      value: value as string,
    };
  }
  return value as IconifyValue;
});

const sanitizedSvg = computed(() =>
  sanitizeIconSvg(currentIconifyValue.value?.value)
);

provide<Ref<IconifyFormat>>("format", format);
provide<Ref<IconifySizing>>("sizing", sizing);

provide<Ref<IconifyValue | undefined>>(
  "currentIconifyValue",
  currentIconifyValue
);

const popperPlacement = computed<VPopoverPlacement | undefined>(() => {
  const placement = props.context.popperPlacement as string | undefined;

  // `auto`/`auto-*` ask floating-vue to pick a side; Reka already flips and
  // shifts its panel, so leave the placement unset and use its default.
  if (!placement || placement.startsWith("auto")) {
    return undefined;
  }

  return placement as VPopoverPlacement;
});

const dropdown = useTemplateRef<InstanceType<typeof VPopover>>("dropdown");

const onSelect = (icon: IconifyValue) => {
  if (format.value === "svg") {
    icon = { ...icon, value: sanitizeIconSvg(icon.value) };
  }
  if (valueOnly.value) {
    props.context.node.input(icon.value);
  } else {
    props.context.node.input(icon);
  }
  dropdown.value?.hide();
};

const editFormDropdown =
  useTemplateRef<InstanceType<typeof VPopover>>("editFormDropdown");

function onEditFormSubmit({ value: iconValue }: { value: string }) {
  if (format.value === "svg") {
    iconValue = sanitizeIconSvg(iconValue);
  }
  if (valueOnly.value) {
    props.context.node.input(iconValue);
    editFormDropdown.value?.hide();
    return;
  }

  const valueToUpdate: IconifyValue = {
    ...currentIconifyValue.value,
    value: iconValue,
  };

  if (format.value === "name") {
    valueToUpdate.name = iconValue;
  } else if (iconValue !== currentIconifyValue.value?.value) {
    valueToUpdate.name = "";
  }

  props.context.node.input(valueToUpdate);
  editFormDropdown.value?.hide();
}

const editFormId = `icon-edit-form-${utils.id.uuid()}`;
</script>

<template>
  <div class="group/iconify-input inline-flex items-center gap-2">
    <VPopover
      ref="dropdown"
      class="inline-flex"
      content-class="w-full sm:w-auto!"
      :placement="popperPlacement"
    >
      <button
        v-tooltip="$t('core.formkit.iconify.placeholder')"
        type="button"
        class="bg-surface rounded-base hover:bg-surface-hover active:bg-surface-pressed inline-flex h-[var(--ui-control-height-md)] items-center justify-center border px-2 transition-all hover:shadow"
        :aria-label="$t('core.formkit.iconify.placeholder')"
      >
        <div
          v-if="currentIconifyValue?.value"
          class="inline-flex size-full items-center justify-center [&>*]:h-5"
        >
          <img
            v-if="['url', 'dataurl'].includes(format)"
            :src="currentIconifyValue.value"
          />
          <Icon
            v-else-if="format === 'name'"
            :icon="currentIconifyValue.value"
          />
          <div
            v-else
            class="inline-flex size-full items-center justify-center [&>*]:h-full"
            v-html="sanitizedSvg"
          ></div>
        </div>
        <div v-else class="text-foreground-secondary text-sm">
          {{ $t("core.formkit.iconify.placeholder") }}
        </div>
      </button>
      <template #content>
        <IconifyPicker @select="onSelect" />
      </template>
    </VPopover>
    <div class="inline-flex items-center gap-1.5">
      <VPopover ref="editFormDropdown" class="inline-flex">
        <template #default="{ open }">
          <button
            v-tooltip="$t('core.formkit.iconify.operations.edit')"
            type="button"
            :aria-label="$t('core.formkit.iconify.operations.edit')"
            class="text-foreground-muted hover:text-foreground rounded-xs opacity-0 transition-all group-focus-within/iconify-input:opacity-100 group-hover/iconify-input:opacity-100 focus-visible:opacity-100"
            :class="{ '!text-foreground !opacity-100': open }"
          >
            <RiCodeSSlashLine />
          </button>
        </template>
        <template #content>
          <div class="w-96">
            <FormKit
              :id="editFormId"
              type="form"
              ignore
              :name="editFormId"
              @submit="onEditFormSubmit"
            >
              <FormKit
                v-if="format === 'svg'"
                type="code"
                height="120px"
                :model-value="currentIconifyValue?.value"
                language="html"
                name="value"
              />
              <FormKit
                v-else-if="['dataurl', 'url'].includes(format)"
                type="attachmentInput"
                name="value"
                :model-value="currentIconifyValue?.value"
              ></FormKit>
              <FormKit
                v-else
                type="text"
                name="value"
                :model-value="currentIconifyValue?.value"
              ></FormKit>
            </FormKit>
            <div class="mt-4">
              <VButton color="primary" @click="$formkit.submit(editFormId)">
                {{ $t("core.common.buttons.save") }}
              </VButton>
            </div>
          </div>
        </template>
      </VPopover>
      <button
        v-if="currentIconifyValue"
        v-tooltip="$t('core.common.buttons.delete')"
        type="button"
        :aria-label="$t('core.common.buttons.delete')"
        class="text-foreground-muted hover:text-foreground rounded-xs opacity-0 transition-all group-focus-within/iconify-input:opacity-100 group-hover/iconify-input:opacity-100 focus-visible:opacity-100"
        @click="context.node.input(undefined)"
      >
        <IconClose />
      </button>
    </div>
  </div>
</template>
