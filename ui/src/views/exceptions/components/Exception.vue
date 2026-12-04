<script lang="ts" setup>
import { VButton, VSpace } from "@halo-dev/components";
import { useRouter } from "vue-router";
withDefaults(
  defineProps<{
    code: number | string;
    title?: string;
    message?: string;
  }>(),
  {
    title: undefined,
    message: undefined,
  }
);

const router = useRouter();
</script>

<template>
  <div class="bg-surface grid h-screen place-content-center px-4">
    <div class="text-center">
      <h1 class="text-foreground-subtle text-8xl font-black">
        {{ code }}
      </h1>

      <p class="text-foreground text-2xl font-bold tracking-tight sm:text-4xl">
        {{ title }}
      </p>

      <p class="text-foreground-muted mt-4">{{ message }}</p>

      <div class="mt-4">
        <VSpace>
          <VButton @click="router.back()">
            {{ $t("core.common.buttons.back") }}
          </VButton>
          <VButton color="primary" :route="{ path: '/' }">
            {{ $t("core.exception.actions.home") }}
          </VButton>
        </VSpace>
      </div>
    </div>
  </div>
</template>
