import type { ButtonColor } from "../button";

export interface ListToolbarAction {
  label: string;
  color?: ButtonColor;
  onClick: () => void;
}
