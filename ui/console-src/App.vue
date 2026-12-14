<script lang="ts" setup>
import { useUIThemeEditorStore } from "@console/modules/system/settings/stores/ui-theme-editor";
import { defineAsyncComponent } from "vue";
import BaseApp from "@/components/base-app/BaseApp.vue";

const UIThemeEditorHost = defineAsyncComponent(
  () =>
    import("@console/modules/system/settings/components/UIThemeEditorHost.vue")
);
const editorStore = useUIThemeEditorStore();
</script>

<template>
  <BaseApp />
  <UIThemeEditorHost v-if="editorStore.mounted" />
</template>
