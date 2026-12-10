<script lang="ts" setup>
import sanitizeHtml from "sanitize-html";
import { computed } from "vue";

const props = defineProps<{
  content: string;
}>();

const sanitizeOptions = {
  allowedTags: sanitizeHtml.defaults.allowedTags.concat(["img"]),
  allowedAttributes: {
    ...sanitizeHtml.defaults.allowedAttributes,
    code: ["class"],
  },
};

const sanitizedContent = computed(() =>
  sanitizeHtml(props.content, sanitizeOptions)
);
</script>
<template>
  <div
    class="comment-content halo-content halo-content-sm rounded-lg whitespace-pre-wrap"
    v-html="sanitizedContent"
  ></div>
</template>

<style scoped>
.comment-content :deep(img) {
  max-width: 50%;
  height: auto;
}
</style>
