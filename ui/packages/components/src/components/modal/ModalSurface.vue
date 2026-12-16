<script lang="ts" setup>
// The dialog body lives in its own component so the Teleport shell in
// Modal.vue never has to re-render for open/close updates. It reads all modal
// state from the context provided by VModal and renders the user's slots
// through ModalSlot.
//
// Do not add props here: Modal.vue caches this vnode (see ModalPortal), so
// props would not be patched. Keep DialogRoot inside this component as well;
// the whole subtree must mount under the stable shell, not under VModal's
// render effect.
import {
  DialogContent,
  DialogOverlay,
  DialogRoot,
  DialogTitle,
  VisuallyHidden,
} from "reka-ui";
import { computed, defineComponent, inject, renderSlot, type Slots } from "vue";
import { IconClose } from "../../icons/icons";
import { VButton } from "../button";
import { VScrollArea } from "../scroll-area";
import { modalContextKey } from "./context";

const context = inject(modalContextKey);

if (!context) {
  throw new Error("ModalSurface must be used inside a VModal.");
}

const {
  open,
  rootVisible,
  layerFeedback,
  unmountOnHide,
  showClose,
  title,
  hasHeader,
  hasVisibleTitle,
  resolvedAriaLabel,
  closeLabelText,
  wrapperClasses,
  wrapperAttrs,
  contentStyles,
  contentAttrs,
  bodyClasses,
  slotsVersion,
} = context;

// ModalSurface is rendered from a cached vnode and receives no slot children.
// Read the caller's slots from context and render them here so slot content
// still follows the caller's scope.
const ModalSlot = defineComponent({
  name: "ModalSlot",
  props: {
    name: {
      type: String,
      default: "default",
    },
  },
  setup(props, { slots }) {
    const modalContext = inject(modalContextKey);

    if (!modalContext) {
      throw new Error("ModalSlot must be used inside a VModal.");
    }

    return () =>
      renderSlot(
        modalContext.slots as Slots,
        props.name,
        {},
        () => slots.default?.() ?? []
      );
  },
});

const hasCenterSlot = computed(() => {
  void slotsVersion.value;
  return !!context.slots.center;
});

const hasFooterSlot = computed(() => {
  void slotsVersion.value;
  return !!context.slots.footer;
});
</script>

<template>
  <DialogRoot
    :open="open"
    :unmount-on-hide="unmountOnHide"
    @update:open="context.handleOpenChange"
  >
    <div
      v-show="rootVisible"
      :class="wrapperClasses"
      class="modal-wrapper"
      v-bind="wrapperAttrs"
    >
      <DialogOverlay
        class="modal-layer"
        @pointerdown="context.handleLayerPointerDown"
      />
      <DialogContent
        :class="['modal-content', { 'modal-focus': layerFeedback }]"
        :style="contentStyles"
        v-bind="contentAttrs"
        data-halo-overlay="modal"
        @escape-key-down="context.handleEscapeKeyDown"
        @open-auto-focus="context.handleOpenAutoFocus"
        @pointer-down-outside="context.handlePointerDownOutside"
        @focus-outside="context.handleFocusOutside"
      >
        <VisuallyHidden v-if="!hasVisibleTitle">
          <DialogTitle as="h2">{{ resolvedAriaLabel }}</DialogTitle>
        </VisuallyHidden>

        <div v-if="hasHeader" class="modal-header group">
          <ModalSlot name="header">
            <DialogTitle as="h2" class="modal-header-title">
              {{ title }}
            </DialogTitle>
            <div v-if="hasCenterSlot" class="modal-header-center">
              <ModalSlot name="center" />
            </div>
            <div class="modal-header-actions">
              <ModalSlot name="actions" />
              <VButton
                v-if="showClose"
                :aria-label="closeLabelText"
                variant="ghost"
                shape="circle"
                size="sm"
                @click="context.requestClose()"
              >
                <template #icon>
                  <IconClose aria-hidden="true" />
                </template>
              </VButton>
            </div>
          </ModalSlot>
        </div>

        <VScrollArea class="modal-body" :content-class="bodyClasses">
          <ModalSlot />
        </VScrollArea>

        <div v-if="hasFooterSlot" class="modal-footer">
          <ModalSlot name="footer" />
        </div>
      </DialogContent>
    </div>
  </DialogRoot>
</template>
