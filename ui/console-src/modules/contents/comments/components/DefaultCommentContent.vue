<script lang="ts" setup>
import sanitizeHtml from "sanitize-html";
defineProps<{
  content: string;
}>();
</script>
<template>
  <div
    class="comment-content halo-content halo-content-sm rounded-lg whitespace-pre-wrap"
    v-html="
      sanitizeHtml(content, {
        allowedTags: sanitizeHtml.defaults.allowedTags.concat(['img']),
        allowedAttributes: {
          ...sanitizeHtml.defaults.allowedAttributes,
          code: ['class'],
        },
      })
    "
  ></div>
</template>

<style scoped>
.comment-content :deep(img) {
  max-width: 50%;
  height: auto;
}
</style>
