<script lang="ts" setup>
import { consoleApiClient, ucApiClient } from "@halo-dev/api-client";
import {
  Dialog,
  IconAddCircle,
  IconRiPencilFill,
  Toast,
  VAvatar,
  VButton,
  VDropdown,
  VDropdownItem,
  VLoading,
  VModal,
  VSpace,
} from "@halo-dev/components";
import { stores, utils } from "@halo-dev/ui-shared";
import { useQuery, useQueryClient } from "@tanstack/vue-query";
import { useFileDialog } from "@vueuse/core";
import { computed, defineAsyncComponent, ref, toRefs, type Ref } from "vue";
import { useI18n } from "vue-i18n";
import { rbacAnnotations } from "@/constants/annotations";

const props = withDefaults(
  defineProps<{
    name?: string;
    isCurrentUser?: boolean;
  }>(),
  {
    name: "-",
    isCurrentUser: false,
  }
);

const { isCurrentUser, name } = toRefs(props);
const { fetchCurrentUser } = stores.currentUser();

const queryClient = useQueryClient();
const { t } = useI18n();

const { data: avatar, isFetching } = useQuery({
  queryKey: ["user-avatar", name, isCurrentUser],
  queryFn: async () => {
    const user = props.isCurrentUser
      ? (await ucApiClient.user.currentUser.getMyUserDetail()).data.user
      : (await consoleApiClient.user.getUserDetail({ name: props.name })).data
          .user;

    const annotations = user.metadata.annotations;

    // Check avatar has been updated. if not, we need retry.
    if (
      annotations?.[rbacAnnotations.AVATAR_ATTACHMENT_NAME] !==
      annotations?.[rbacAnnotations.LAST_AVATAR_ATTACHMENT_NAME]
    ) {
      throw new Error("Avatar is not updated");
    }

    return user.spec.avatar || "";
  },
  retry: 5,
  retryDelay: 1000,
});

const UserAvatarCropper = defineAsyncComponent(
  () => import("./UserAvatarCropper.vue")
);

interface IUserAvatarCropperType extends Ref<
  InstanceType<typeof UserAvatarCropper>
> {
  getCropperFile(): Promise<File>;
}

const { open, reset, onChange } = useFileDialog({
  accept: ".jpg, .jpeg, .png",
  multiple: false,
});

const userAvatarCropper = ref<IUserAvatarCropperType>();
const visibleCropperModal = ref(false);
const originalFile = ref<File>() as Ref<File>;

onChange((files) => {
  if (!files) {
    return;
  }
  if (files.length > 0) {
    originalFile.value = files[0];
    visibleCropperModal.value = true;
  }
});

const uploadSaving = ref(false);
const handleUploadAvatar = () => {
  userAvatarCropper.value?.getCropperFile().then((file) => {
    uploadSaving.value = true;

    const uploadAvatar = props.isCurrentUser
      ? ucApiClient.user.currentUser.uploadMyAvatar({ file })
      : consoleApiClient.user.uploadUserAvatar({
          name: props.name,
          file,
        });
    uploadAvatar
      .then(() => {
        queryClient.invalidateQueries({ queryKey: ["user-avatar"] });
        queryClient.invalidateQueries({ queryKey: ["user-detail"] });
        if (props.isCurrentUser) {
          fetchCurrentUser();
        }
        handleCloseCropperModal();
      })
      .catch(() => {
        Toast.error(t("core.components.user_avatar.toast_upload_failed"));
      })
      .finally(() => {
        uploadSaving.value = false;
      });
  });
};

const handleRemoveCurrentAvatar = () => {
  Dialog.warning({
    title: t("core.components.user_avatar.remove.title"),
    description: t("core.common.dialog.descriptions.cannot_be_recovered"),
    confirmType: "danger",
    confirmText: t("core.common.buttons.confirm"),
    cancelText: t("core.common.buttons.cancel"),
    onConfirm: async () => {
      const deleteAvatar = props.isCurrentUser
        ? ucApiClient.user.currentUser.deleteMyAvatar()
        : consoleApiClient.user.deleteUserAvatar({
            name: props.name,
          });
      deleteAvatar
        .then(() => {
          queryClient.invalidateQueries({ queryKey: ["user-avatar"] });
          queryClient.invalidateQueries({ queryKey: ["user-detail"] });
          if (props.isCurrentUser) {
            fetchCurrentUser();
          }
        })
        .catch(() => {
          Toast.error(t("core.components.user_avatar.toast_remove_failed"));
        });
    },
  });
};

const handleCloseCropperModal = () => {
  visibleCropperModal.value = false;
  reset();
};

const changeUploadAvatar = () => {
  reset();
  open();
};

const hasAvatar = computed(() => {
  return !!avatar.value;
});
</script>

<template>
  <VLoading v-if="isFetching" class="h-full w-full" />
  <div v-else class="group h-full w-full">
    <VAvatar
      :src="avatar"
      :alt="props.name"
      circle
      width="100%"
      height="100%"
      class="shadow-xl ring-4 ring-white"
    />
    <VDropdown
      v-if="utils.permission.has(['system:users:manage']) || isCurrentUser"
    >
      <button
        type="button"
        class="avatar-trigger absolute inset-0 flex h-full w-full cursor-pointer items-center justify-center rounded-full border-0 bg-black/60 p-0 text-center opacity-0 transition-opacity duration-300 group-hover:opacity-100 focus-visible:opacity-100 focus-visible:ring-2 focus-visible:ring-primary focus-visible:outline-none"
        :class="{
          'opacity-100': !hasAvatar,
        }"
        :aria-label="$t('core.components.user_avatar.actions.change_avatar')"
      >
        <IconAddCircle
          v-if="!hasAvatar"
          class="inline-block text-2xl text-white"
        />
        <IconRiPencilFill v-else class="inline-block text-2xl text-white" />
      </button>
      <template #popper>
        <VDropdownItem @click="open()">
          {{ $t("core.common.buttons.upload") }}
        </VDropdownItem>
        <VDropdownItem v-if="hasAvatar" @click="handleRemoveCurrentAvatar">
          {{ $t("core.common.buttons.delete") }}
        </VDropdownItem>
      </template>
    </VDropdown>
  </div>

  <VModal
    :visible="visibleCropperModal"
    :width="1200"
    :title="$t('core.components.user_avatar.cropper_modal.title')"
    mount-to-body
    @update:visible="handleCloseCropperModal"
  >
    <UserAvatarCropper
      ref="userAvatarCropper"
      :file="originalFile"
      @change-file="changeUploadAvatar"
    />
    <template #footer>
      <VSpace>
        <VButton
          v-if="visibleCropperModal"
          :loading="uploadSaving"
          type="secondary"
          @click="handleUploadAvatar"
        >
          {{ $t("core.common.buttons.submit") }}
        </VButton>
        <VButton @click="handleCloseCropperModal">
          {{ $t("core.common.buttons.cancel") }}
        </VButton>
      </VSpace>
    </template>
  </VModal>
</template>

<style scoped>
@media (pointer: coarse) {
  .avatar-trigger {
    opacity: 1;
  }
}
</style>
