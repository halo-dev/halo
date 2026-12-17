<script lang="ts" setup>
import type { Role } from "@halo-dev/api-client";
import { VButton, VModal, VSpace } from "@halo-dev/components";
import { cloneDeep } from "es-toolkit";
import { onMounted, ref, shallowRef, watch } from "vue";
import { useI18n } from "vue-i18n";
import SubmitButton from "@/components/button/SubmitButton.vue";
import RoleTemplateSelector from "@/components/permission/RoleTemplateSelector.vue";
import { useRoleForm } from "@/composables/use-role";
import { rbacAnnotations } from "@/constants/annotations";
import { setFocus } from "@/formkit/utils/focus";
import { resolveDeepDependencies } from "@/utils/role";
import { useFetchRoleTemplates } from "../../users/composables/use-role";

const { t } = useI18n();

const props = withDefaults(
  defineProps<{
    role?: Role;
  }>(),
  {
    role: undefined,
  }
);

const emit = defineEmits<{
  (event: "close"): void;
}>();

const modal = ref<InstanceType<typeof VModal> | null>(null);

const { data: roleTemplates } = useFetchRoleTemplates();

const selectedRoleTemplates = ref<Set<string>>(new Set());
const initializedRoleTemplates = shallowRef(false);

const { formState, isSubmitting, handleCreateOrUpdate } = useRoleForm();

if (props.role) {
  formState.value = cloneDeep(props.role);
  formState.value.metadata.annotations ??= {};
}

watch(
  () => selectedRoleTemplates.value,
  (newValue) => {
    formState.value.metadata.annotations ??= {};
    formState.value.metadata.annotations[rbacAnnotations.DEPENDENCIES] =
      JSON.stringify(Array.from(newValue));
  }
);

watch(
  roleTemplates,
  (templates) => {
    if (!props.role || !templates || initializedRoleTemplates.value) {
      return;
    }
    selectedRoleTemplates.value = new Set<string>(
      resolveDeepDependencies(props.role, templates)
    );
    initializedRoleTemplates.value = true;
  },
  { immediate: true }
);

onMounted(() => {
  setFocus("displayNameInput");
});

const editingModalTitle = props.role
  ? t("core.role.editing_modal.titles.update")
  : t("core.role.editing_modal.titles.create");

const handleCreateOrUpdateRole = async () => {
  await handleCreateOrUpdate();
  modal.value?.close();
};
</script>
<template>
  <VModal
    ref="modal"
    :title="editingModalTitle"
    :width="760"
    @close="emit('close')"
  >
    <div>
      <div class="md:grid! md:grid-cols-4 md:gap-6">
        <div class="md:col-span-1">
          <div class="sticky top-0">
            <span class="text-foreground text-base font-medium">
              {{ $t("core.role.editing_modal.groups.general") }}
            </span>
          </div>
        </div>
        <div class="divide-border mt-5 divide-y md:col-span-3 md:mt-0!">
          <FormKit
            v-if="formState.metadata.annotations"
            id="role-form"
            name="role-form"
            :actions="false"
            type="form"
            :config="{ validationVisibility: 'submit' }"
            @submit="handleCreateOrUpdateRole"
          >
            <FormKit
              id="displayNameInput"
              v-model="
                formState.metadata.annotations[rbacAnnotations.DISPLAY_NAME]
              "
              :label="$t('core.role.editing_modal.fields.display_name')"
              type="text"
              validation="required|length:0,50"
            ></FormKit>
            <FormKit
              v-model="
                formState.metadata.annotations[
                  rbacAnnotations.DISALLOW_ACCESS_CONSOLE
                ]
              "
              on-value="true"
              off-value="false"
              type="checkbox"
              :label="
                $t(
                  'core.role.editing_modal.fields.disallow_access_console.label'
                )
              "
              :help="
                $t(
                  'core.role.editing_modal.fields.disallow_access_console.help'
                )
              "
            ></FormKit>
          </FormKit>
        </div>
      </div>
      <div class="py-5">
        <div class="border-border border-t"></div>
      </div>
      <div class="md:grid! md:grid-cols-4 md:gap-6">
        <div class="md:col-span-1">
          <div class="sticky top-0">
            <span class="text-foreground text-base font-medium">
              {{ $t("core.role.editing_modal.groups.permissions") }}
            </span>
          </div>
        </div>
        <div class="mt-5 md:col-span-3 md:mt-0!">
          <RoleTemplateSelector
            v-model="selectedRoleTemplates"
            :role-templates="roleTemplates"
            show-plugin-link
          />
        </div>
      </div>
    </div>
    <template #footer>
      <VSpace>
        <SubmitButton
          :loading="isSubmitting"
          color="primary"
          :text="$t('core.common.buttons.submit')"
          @submit="$formkit.submit('role-form')"
        >
        </SubmitButton>
        <VButton @click="modal?.close()">
          {{ $t("core.common.buttons.cancel") }}
        </VButton>
      </VSpace>
    </template>
  </VModal>
</template>
