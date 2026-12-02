<script lang="ts" setup>
import { Toast, VButton } from "@halo-dev/components";
import { Icon as IconifyIcon } from "@iconify/vue";
import { refDefault } from "@vueuse/shared";
import { AxiosError } from "axios";
import { computed, inject, onMounted, ref, type Ref } from "vue";
import { buildIconifySvgUrl, iconifyClient } from "./api";
import type { IconifyFormat, IconifySizing, IconifyValue } from "./types";

const props = defineProps<{
  iconName: string;
}>();

const emit = defineEmits<{
  (e: "select", icon: IconifyValue): void;
}>();

const format = inject<Ref<IconifyFormat>>("format");
const sizing = inject<Ref<IconifySizing>>("sizing");
const currentIconifyValue = inject<Ref<IconifyValue | undefined>>(
  "currentIconifyValue"
);

const color = ref<string>("");
const width = refDefault<string | undefined>(
  ref(),
  sizing?.value.default || "24"
);

const defaultSizeOptions = ["12", "24", "48", "96", "1em", "1.2em", "2em"];

const sizeOptions = computed(() => {
  return Array.from(
    new Set([
      sizing?.value.default || "24",
      ...(sizing?.value.presets || defaultSizeOptions),
    ])
  );
});

onMounted(() => {
  if (currentIconifyValue?.value) {
    color.value = currentIconifyValue.value.color || "";
    width.value = currentIconifyValue.value.width;
  }
});

const isFetching = ref(false);

async function handleConfirm() {
  if (!format?.value) {
    return;
  }

  const iconifyValue: IconifyValue = {
    name: props.iconName,
    width: width.value,
    color: color.value,
    value: "",
  };

  const iconifyUrl = buildIconifySvgUrl(props.iconName, {
    width: width.value,
    color: color.value,
  });

  if (format.value === "name") {
    iconifyValue.value = props.iconName;
    emit("select", iconifyValue);
    return;
  }

  if (format.value === "url") {
    iconifyValue.value = iconifyUrl;
    emit("select", iconifyValue);
    return;
  }

  try {
    isFetching.value = true;
    const { data } = await iconifyClient.get(iconifyUrl);

    if (format.value === "svg") {
      iconifyValue.value = data;
    } else if (format.value === "dataurl") {
      iconifyValue.value = `data:image/svg+xml,${encodeURIComponent(data)}`;
    }
    emit("select", iconifyValue);
  } catch (error) {
    if (error instanceof AxiosError) {
      Toast.error(error.message);
    }
  } finally {
    isFetching.value = false;
  }
}
</script>
<template>
  <div class="flex items-start gap-3">
    <div
      class="rounded-base inline-flex items-center justify-center border p-2"
    >
      <IconifyIcon
        v-tooltip="iconName"
        :icon="iconName"
        :color="color"
        :width="width === 'none' ? undefined : width"
      />
    </div>
    <div>
      <FormKit type="form" ignore>
        <FormKit
          v-if="sizing?.enabled"
          v-model="width"
          type="select"
          name="size"
          :label="$t('core.formkit.iconify.option_size')"
          allow-create
          searchable
          ignore
          :options="[
            {
              label: $t('core.common.text.none'),
              value: '',
            },
            ...sizeOptions.map((size) => ({
              label: size,
              value: size,
            })),
          ]"
          clearable
        ></FormKit>
        <FormKit
          v-model="color"
          type="color"
          name="color"
          :label="$t('core.formkit.iconify.option_color')"
          ignore
        >
        </FormKit>
      </FormKit>
      <div class="mt-5">
        <VButton
          color="neutral"
          variant="solid"
          :loading="isFetching"
          @click="handleConfirm()"
        >
          {{ $t("core.common.buttons.confirm") }}
        </VButton>
      </div>
    </div>
  </div>
</template>
