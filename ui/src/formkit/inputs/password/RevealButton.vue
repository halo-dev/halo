<script lang="ts" setup>
import type { FormKitFrameworkContext } from "@formkit/core";
import { IconEye, IconEyeOff } from "@halo-dev/components";
import type { PropType } from "vue";
import { toRefs } from "vue";
const props = defineProps({
  context: {
    type: Object as PropType<FormKitFrameworkContext>,
    required: true,
  },
});

const { context } = toRefs(props);

function handleChange() {
  context.value.node.props.type =
    context.value.node.props.type === "password" ? "text" : "password";
}
</script>

<template>
  <button
    :aria-label="
      context.node.props.type !== 'password'
        ? $t('core.formkit.password.hide')
        : $t('core.formkit.password.show')
    "
    class="group focus-visible:ring-ring flex h-full cursor-pointer items-center px-[var(--ui-control-padding-x-md)] transition-all focus-visible:ring-2 focus-visible:outline-hidden focus-visible:ring-inset"
    type="button"
    @click="handleChange"
  >
    <IconEye
      v-if="context.node.props.type !== 'password'"
      aria-hidden="true"
      class="text-foreground-muted group-hover:text-foreground-secondary h-4 w-4"
    />
    <IconEyeOff
      v-else
      aria-hidden="true"
      class="text-foreground-muted group-hover:text-foreground-secondary h-4 w-4"
    />
  </button>
</template>
