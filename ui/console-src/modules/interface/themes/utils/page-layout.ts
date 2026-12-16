import type { PageLayout, Theme } from "@halo-dev/api-client";
import type { StatusDotColor } from "@halo-dev/components";

export type PageLayoutState = NonNullable<PageLayout["state"]>;
export type PageLayoutDotColor = StatusDotColor;

export function getPageLayout(theme?: Theme): PageLayout | undefined {
  return theme?.status?.pageLayout;
}

export function getPageLayoutLabelKey(state?: PageLayoutState): string {
  switch (state) {
    case "SUPPORTED":
      return /* @x18n-key */ "core.theme.page_layout.status.supported";
    case "MISSING":
      return /* @x18n-key */ "core.theme.page_layout.status.missing";
    case "INVALID":
      return /* @x18n-key */ "core.theme.page_layout.status.invalid";
    default:
      return "core.common.text.none";
  }
}

export function getPageLayoutDescriptionKey(state?: PageLayoutState): string {
  switch (state) {
    case "SUPPORTED":
      return /* @x18n-key */ "core.theme.page_layout.description.supported";
    case "MISSING":
      return /* @x18n-key */ "core.theme.page_layout.description.missing";
    case "INVALID":
      return /* @x18n-key */ "core.theme.page_layout.description.invalid";
    default:
      return "core.common.text.none";
  }
}

export function getPageLayoutDotColor(
  state?: PageLayoutState
): PageLayoutDotColor {
  switch (state) {
    case "SUPPORTED":
      return "success";
    case "INVALID":
      return "danger";
    case "MISSING":
      return "warning";
    default:
      return "neutral";
  }
}

export function getPageLayoutDiagnostic(
  layout?: PageLayout
): string | undefined {
  return layout?.message || layout?.reason;
}
