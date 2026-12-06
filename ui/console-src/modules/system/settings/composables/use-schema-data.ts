import { reactive, toValue, watch, type MaybeRefOrGetter } from "vue";

/**
 * Data for `FormKitSchema` that mirrors a form value, for schema expressions
 * such as `if: "$enable"`.
 *
 * `FormKitSchema` writes its `slots` into the data object it receives, so the
 * form value bound with `v-model` must not be passed directly: the key would
 * end up in the form value and be saved.
 */
export function useSchemaData(
  value: MaybeRefOrGetter<Record<string, unknown> | undefined>
) {
  const data = reactive<Record<string, unknown>>({});
  watch(
    () => toValue(value),
    (current) => Object.assign(data, current),
    { deep: true, immediate: true }
  );
  return data;
}
