export const CLASSIC_SCROLLBAR_CLASS = "has-classic-scrollbars";

/**
 * Whether the page always reserves layout space for its scrollbar. When it
 * does, locking body scroll does not change the content width, so Reka UI
 * must not compensate for the scrollbar with additional body padding.
 */
export function hasStableScrollbarGutter() {
  if (typeof document === "undefined") {
    return false;
  }

  const { scrollbarGutter } = getComputedStyle(document.documentElement);

  return (
    typeof scrollbarGutter === "string" && scrollbarGutter.includes("stable")
  );
}

/**
 * Detects whether the platform reserves layout space for scrollbars.
 *
 * Styling a native scrollbar disables overlay scrollbars in Chromium, so Halo
 * only customizes scrollbars when they already use a classic gutter.
 */
export function hasOverlayScrollbars() {
  const probe = document.createElement("div");
  probe.style.cssText =
    "position: absolute; top: -9999px; left: -9999px; width: 100px; height: 100px; overflow: scroll; visibility: hidden;";
  (document.body ?? document.documentElement).appendChild(probe);
  const overlay = probe.offsetWidth - probe.clientWidth === 0;
  probe.remove();
  return overlay;
}

export function setupScrollbarStyles() {
  document.documentElement.classList.toggle(
    CLASSIC_SCROLLBAR_CLASS,
    !hasOverlayScrollbars()
  );
}
