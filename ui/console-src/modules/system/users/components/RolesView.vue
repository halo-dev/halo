<script setup lang="ts">
import type { Role } from "@halo-dev/api-client";
import RoleTemplateSelector from "@/components/permission/RoleTemplateSelector.vue";

withDefaults(
  defineProps<{
    roleTemplates?: Role[];
  }>(),
  {
    roleTemplates: () => [],
  }
);
</script>
<template>
  <RoleTemplateSelector
    :role-templates="roleTemplates"
    readonly
    all-checked
    show-plugin-link
    :searchable="(roleTemplates?.length || 0) > 6"
  />
</template>
