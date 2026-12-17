<script lang="ts" setup>
import type { PatSpec, PersonalAccessToken } from "@halo-dev/api-client";
import { ucApiClient } from "@halo-dev/api-client";
import {
  Dialog,
  Toast,
  VAlert,
  VButton,
  VModal,
  VSpace,
  VTabItem,
  VTabs,
} from "@halo-dev/components";
import { utils } from "@halo-dev/ui-shared";
import { useMutation, useQueryClient } from "@tanstack/vue-query";
import { useClipboard } from "@vueuse/core";
import { computed, ref } from "vue";
import { useI18n } from "vue-i18n";
import SubmitButton from "@/components/button/SubmitButton.vue";
import RoleTemplateSelector from "@/components/permission/RoleTemplateSelector.vue";
import { patAnnotations, rbacAnnotations } from "@/constants/annotations";
import { SUPER_ROLE_NAME } from "@/constants/constants";
import { roleLabels } from "@/constants/labels";
import { useRoleStore } from "@/stores/role";

const queryClient = useQueryClient();
const { t } = useI18n();

const emit = defineEmits<{
  (event: "close"): void;
}>();

const modal = ref<InstanceType<typeof VModal> | null>(null);

const method = ref<"role" | "role-template">("role");

const formState = ref<
  Omit<PersonalAccessToken, "spec"> & {
    spec: PatSpec;
  }
>({
  kind: "PersonalAccessToken",
  apiVersion: "security.halo.run/v1alpha1",
  metadata: {
    generateName: "pat-",
    name: "",
  },
  spec: {
    description: "",
    expiresAt: "",
    name: "",
    roles: [],
    tokenId: "",
    username: "",
  },
});

const { permissions } = useRoleStore();

const availableRoleTemplates = computed(() => {
  return permissions.permissions.filter((role) => {
    return (
      role.metadata.labels?.[roleLabels.TEMPLATE] === "true" &&
      role.metadata.labels?.[roleLabels.HIDDEN] !== "true"
    );
  });
});

const availableRoles = computed(() => {
  return permissions.permissions.filter((role) => {
    return (
      role.metadata.labels?.[roleLabels.HIDDEN] !== "true" &&
      role.metadata.labels?.[roleLabels.TEMPLATE] !== "true"
    );
  });
});

const selectedRoleTemplates = ref<Set<string>>(new Set());
const selectedRoles = ref<string[]>([]);

const { copy } = useClipboard({
  legacy: true,
});

const finalRoles = computed(() => {
  return method.value === "role"
    ? selectedRoles.value
    : Array.from(selectedRoleTemplates.value);
});

const { mutate, mutateAsync, isPending } = useMutation({
  mutationKey: ["pat-creation"],
  mutationFn: async () => {
    if (formState.value.spec?.expiresAt) {
      formState.value.spec.expiresAt = utils.date.toISOString(
        formState.value.spec.expiresAt
      );
    }
    formState.value.spec = {
      ...formState.value.spec,
      roles: finalRoles.value,
    };
    const { data } = await ucApiClient.security.personalAccessToken.generatePat(
      {
        personalAccessToken: formState.value,
      }
    );
    return data;
  },
  onSuccess(data) {
    queryClient.invalidateQueries({ queryKey: ["personal-access-tokens"] });
    emit("close");

    const token = data.metadata.annotations?.[patAnnotations.ACCESS_TOKEN];

    setTimeout(() => {
      Dialog.info({
        title: t("core.uc_profile.pat.operations.copy.title"),
        description: token,
        confirmType: "secondary",
        confirmText: t("core.common.buttons.copy"),
        showCancel: false,
        onConfirm: () => {
          copy(token || "");
          Toast.success(t("core.common.toast.copy_success"));
        },
      });
    });
  },
});

function onSubmit() {
  if (finalRoles.value.some((role) => role === SUPER_ROLE_NAME)) {
    Dialog.warning({
      title: t("core.uc_profile.pat.creation_modal.super_role_warning.title"),
      description: t(
        "core.uc_profile.pat.creation_modal.super_role_warning.description"
      ),
      confirmText: t(
        "core.uc_profile.pat.creation_modal.super_role_warning.confirm"
      ),
      confirmType: "danger",
      onConfirm: async () => {
        await mutateAsync();
      },
    });
    return;
  }
  mutate();
}
</script>

<template>
  <VModal
    ref="modal"
    :width="800"
    :title="$t('core.uc_profile.pat.creation_modal.title')"
    @close="emit('close')"
  >
    <div>
      <div class="md:grid! md:grid-cols-4 md:gap-6">
        <div class="md:col-span-1">
          <div class="sticky top-0">
            <span class="text-foreground text-base font-medium">
              {{ $t("core.uc_profile.pat.creation_modal.groups.general") }}
            </span>
          </div>
        </div>
        <div class="divide-border mt-5 divide-y md:col-span-3 md:mt-0!">
          <!-- @vue-ignore -->
          <FormKit
            id="pat-creation-form"
            v-model="formState.spec"
            type="form"
            name="pat-creation-form"
            @submit="onSubmit"
          >
            <FormKit
              validation="required"
              type="text"
              name="name"
              :label="
                $t('core.uc_profile.pat.creation_modal.fields.name.label')
              "
            ></FormKit>
            <FormKit
              type="datetimepicker"
              name="expiresAt"
              :label="
                $t('core.uc_profile.pat.creation_modal.fields.expiresAt.label')
              "
              :help="
                $t('core.uc_profile.pat.creation_modal.fields.expiresAt.help')
              "
            ></FormKit>
            <FormKit
              type="textarea"
              name="description"
              :label="
                $t(
                  'core.uc_profile.pat.creation_modal.fields.description.label'
                )
              "
            ></FormKit>
          </FormKit>
        </div>
      </div>
      <div
        v-if="availableRoleTemplates.length || availableRoles.length"
        class="py-5"
      >
        <div class="border-border border-t"></div>
      </div>
      <div
        v-if="availableRoleTemplates.length || availableRoles.length"
        class="md:grid! md:grid-cols-4 md:gap-6"
      >
        <div class="md:col-span-1">
          <div class="sticky top-0">
            <span class="text-foreground text-base font-medium">
              {{ $t("core.uc_profile.pat.creation_modal.groups.permissions") }}
            </span>
          </div>
        </div>
        <div class="mt-5 md:col-span-3 md:mt-0!">
          <VTabs v-model:active-id="method" variant="outline">
            <VTabItem id="role" :label="$t('core.role.title')">
              <VAlert
                :title="$t('core.common.text.tip')"
                :description="
                  $t(
                    'core.uc_profile.pat.creation_modal.role_alert.description'
                  )
                "
                :closable="false"
              />
              <ul
                v-if="availableRoles.length"
                class="divide-border border-border bg-surface rounded-base text-foreground mt-3 divide-y overflow-hidden border text-sm"
              >
                <li v-for="role in availableRoles" :key="role.metadata.name">
                  <label
                    class="hover:bg-surface-hover flex cursor-pointer items-center gap-3 px-3.5 py-2.5 transition-colors"
                    :class="{
                      'bg-primary-soft/20 hover:bg-primary-soft/30':
                        selectedRoles.includes(role.metadata.name),
                    }"
                  >
                    <input
                      v-model="selectedRoles"
                      :value="role.metadata.name"
                      type="checkbox"
                      name="roles"
                      class="shrink-0"
                    />
                    <span class="text-foreground font-medium">
                      {{
                        $t(
                          `core.rbac.${
                            role.metadata.annotations?.[
                              rbacAnnotations.DISPLAY_NAME
                            ]
                          }`,
                          (role.metadata.annotations?.[
                            rbacAnnotations.DISPLAY_NAME
                          ] || role.metadata.name) as string
                        )
                      }}
                    </span>
                  </label>
                </li>
              </ul>
            </VTabItem>
            <VTabItem
              id="role-template"
              :label="
                $t('core.uc_profile.pat.creation_modal.groups.permissions')
              "
            >
              <RoleTemplateSelector
                v-model="selectedRoleTemplates"
                :role-templates="availableRoleTemplates"
              />
            </VTabItem>
          </VTabs>
        </div>
      </div>
    </div>

    <template #footer>
      <VSpace>
        <SubmitButton
          :loading="isPending"
          color="primary"
          :text="$t('core.common.buttons.submit')"
          @submit="$formkit.submit('pat-creation-form')"
        />
        <VButton @click="modal?.close()">
          {{ $t("core.common.buttons.cancel") }}
        </VButton>
      </VSpace>
    </template>
  </VModal>
</template>
