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
