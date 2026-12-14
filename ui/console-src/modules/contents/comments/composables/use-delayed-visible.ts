import { useIntersectionObserver } from "@vueuse/core";
import { ref, type Ref } from "vue";

export function useDelayedVisible(
  target: Ref<HTMLElement | undefined>,
  rootMargin = "600px 0px"
) {
  const visible = ref(false);

  useIntersectionObserver(
    target,
    ([entry]) => {
      if (entry?.isIntersecting) {
        visible.value = true;
      }
    },
    { rootMargin }
  );

  return visible;
}
