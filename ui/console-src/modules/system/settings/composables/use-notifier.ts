import type {
  NotifierDescriptor,
  NotifierDescriptorV1alpha1ApiListNotifierDescriptorRequest,
} from "@halo-dev/api-client";
import {
  consoleApiClient,
  coreApiClient,
  paginate,
} from "@halo-dev/api-client";
import { useQuery } from "@tanstack/vue-query";
import { computed, toValue, type MaybeRefOrGetter } from "vue";

export const EMAIL_NOTIFIER_NAME = "default-email-notifier";
export const NOTIFIER_CONFIG_QUERY_KEY = "core:system:notifier-config";

export function useNotifierDescriptors(
  enabled: MaybeRefOrGetter<boolean> = true
) {
  return useQuery({
    queryKey: ["notifier-descriptors"],
    queryFn: () =>
      paginate<
        NotifierDescriptorV1alpha1ApiListNotifierDescriptorRequest,
        NotifierDescriptor
      >(
        (params) =>
          coreApiClient.notification.notifierDescriptor.listNotifierDescriptor(
            params
          ),
        { size: 1000 }
      ),
    enabled: computed(() => toValue(enabled)),
  });
}

/** Sender config of a notifier, e.g. the SMTP settings of the email one. */
export function useNotifierConfig(
  name: MaybeRefOrGetter<string | undefined>,
  enabled: MaybeRefOrGetter<boolean> = true
) {
  return useQuery({
    queryKey: computed(() => [NOTIFIER_CONFIG_QUERY_KEY, toValue(name)]),
    queryFn: async () => {
      const { data } =
        await consoleApiClient.notification.notifier.fetchSenderConfig({
          name: toValue(name) as string,
        });
      return (data ?? {}) as Record<string, unknown>;
    },
    enabled: computed(() => !!toValue(name) && toValue(enabled)),
  });
}
