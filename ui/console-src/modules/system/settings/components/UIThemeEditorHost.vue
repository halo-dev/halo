<script lang="ts" setup>
import { useQueryClient } from "@tanstack/vue-query";
import { computed } from "vue";
import { useThemeStore } from "@/stores/theme";
import { UI_THEME_QUERY_KEY, useUIThemes } from "../composables/use-ui-themes";
import { useUIThemeEditorStore } from "../stores/ui-theme-editor";
import UIThemeEditorDrawer from "./UIThemeEditorDrawer.vue";

const queryClient = useQueryClient();
const themeStore = useThemeStore();
const editorStore = useUIThemeEditorStore();
const { data } = useUIThemes();

const entries = computed(() => data.value ?? []);
const entry = computed(() =>
  entries.value.find(
    (item) => item.theme.metadata.name === editorStore.entryName
  )
);

function handleSaved() {
  void queryClient.invalidateQueries({
    queryKey: UI_THEME_QUERY_KEY,
    refetchType: "none",
  });
  themeStore.refresh().catch((error) => {
    console.warn("Failed to refresh the active UI theme.", error);
  });
}
</script>

<template>
  <UIThemeEditorDrawer
    v-if="data"
    :entries="entries"
    :entry="entry"
    @saved="handleSaved"
  />
</template>
