import { stores } from "@halo-dev/ui-shared";
import { useTitle } from "@vueuse/core";
import { storeToRefs } from "pinia";
import { computed, type Ref } from "vue";
import { useI18n } from "vue-i18n";
import { useRoute } from "vue-router";
import { AppName } from "@/constants/app";

export function useAppTitle(baseTitle?: Ref<string>) {
  const { globalInfo } = storeToRefs(stores.globalInfo());

  const { t } = useI18n();
  const route = useRoute();

  useTitle(
    computed(() => {
      const { title: routeTitle } = route.meta;
      const siteTitle = globalInfo.value?.siteTitle || AppName;
      const title = baseTitle?.value || routeTitle;
      return [title ? t(title) : "", siteTitle].filter(Boolean).join(" - ");
    })
  );
}
