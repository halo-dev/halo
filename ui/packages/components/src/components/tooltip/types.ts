export type TooltipTheme = "tooltip" | "dropdown" | (string & {});

export type TooltipPlacement =
  | "auto"
  | "auto-start"
  | "auto-end"
  | "top"
  | "top-start"
  | "top-end"
  | "right"
  | "right-start"
  | "right-end"
  | "bottom"
  | "bottom-start"
  | "bottom-end"
  | "left"
  | "left-start"
  | "left-end";

export type TooltipTrigger = "hover" | "focus" | "click" | "touch" | "pointer";

export interface TooltipDelayOptions {
  show: number;
  hide: number;
}

export type TooltipContent =
  | string
  | number
  | false
  | null
  | undefined
  | (() => string | number | Promise<string | number>);

export interface TooltipOptions {
  content?: TooltipContent;
  html?: boolean;
  theme?: TooltipTheme;
  placement?: TooltipPlacement;
  distance?: number | string;
  skidding?: number | string;
  delay?: number | string | Partial<TooltipDelayOptions>;
  triggers?: TooltipTrigger[];
  showTriggers?:
    | TooltipTrigger[]
    | ((triggers: TooltipTrigger[]) => TooltipTrigger[]);
  hideTriggers?:
    | TooltipTrigger[]
    | ((triggers: TooltipTrigger[]) => TooltipTrigger[]);
  popperTriggers?: TooltipTrigger[];
  popperClass?: string | string[] | Record<string, boolean>;
  container?: string | HTMLElement | false;
  boundary?: Element | Element[];
  disabled?: boolean;
  shown?: boolean;
  arrow?: boolean;
  autoHide?: boolean | ((event: Event) => boolean);
  handleResize?: boolean;
  instantMove?: boolean;
  eagerMount?: boolean;
  positioningDisabled?: boolean;
  ariaId?: string;
  loadingContent?: string;
  strategy?: "absolute" | "fixed";
  overflowPadding?: number | string;
}

export interface TooltipDirectiveEntry {
  id: number;
  reference: Element;
  options: TooltipOptions;
  shown: boolean;
}
