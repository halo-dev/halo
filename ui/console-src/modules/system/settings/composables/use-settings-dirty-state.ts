import { Dialog } from "@halo-dev/components";
import { useEventListener } from "@vueuse/core";
import {
  computed,
  inject,
  provide,
  reactive,
  type ComputedRef,
  type InjectionKey,
} from "vue";
import { useI18n } from "vue-i18n";
import { onBeforeRouteLeave } from "vue-router";

interface SettingsDirtyState {
  dirtySections: ReadonlySet<string>;
  setDirty: (id: string, dirty: boolean) => void;
}

const SETTINGS_DIRTY_STATE: InjectionKey<SettingsDirtyState> = Symbol(
  "settings-dirty-state"
);

/**
 * Collects the unsaved edits of every section on the settings page and guards
 * leaving the page once, instead of one dialog per section being edited.
 * Must be called in the setup of the route component.
 */
export function provideSettingsDirtyState(): {
  dirtySections: ReadonlySet<string>;
  isDirty: ComputedRef<boolean>;
} {
  const { t } = useI18n();

  const dirtySections = reactive(new Set<string>());
  const isDirty = computed(() => dirtySections.size > 0);

  function setDirty(id: string, dirty: boolean) {
    if (dirty) {
      dirtySections.add(id);
    } else {
      dirtySections.delete(id);
    }
  }

  onBeforeRouteLeave((_, __, next) => {
    if (!isDirty.value) {
      next();
      return;
    }
    Dialog.warning({
      title: t("core.common.unsaved_changes_guard.title"),
      description: t("core.common.unsaved_changes_guard.description"),
      confirmText: t("core.common.unsaved_changes_guard.confirm_text"),
      confirmType: "danger",
      onConfirm: () => next(),
      onCancel: () => next(false),
    });
  });

  useEventListener(window, "beforeunload", (event: BeforeUnloadEvent) => {
    if (isDirty.value) {
      event.preventDefault();
      event.returnValue = "";
    }
  });

  provide(SETTINGS_DIRTY_STATE, { dirtySections, setDirty });

  return { dirtySections, isDirty };
}

export function useSettingsDirtyState() {
  return inject(SETTINGS_DIRTY_STATE, undefined);
}
