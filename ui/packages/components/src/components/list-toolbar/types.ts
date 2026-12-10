import type { Component } from "vue";
import type { ButtonColor, ButtonVariant } from "../button";

export interface ListToolbarAction {
  label: string;
  color?: ButtonColor;
  variant?: ButtonVariant;
  icon?: Component;
  onClick: () => void;
}
