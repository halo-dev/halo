const COMPACT_COUNT_THRESHOLD = 10_000;

export interface SegmentedControlBadge {
  display: string;
  label?: string;
}

export function formatBadgeCount(
  badge: string | number | null | undefined,
  locale: string
): SegmentedControlBadge | undefined {
  if (badge === undefined || badge === null || badge === "") {
    return undefined;
  }

  if (typeof badge === "string") {
    return { display: badge };
  }

  if (!Number.isFinite(badge)) {
    return undefined;
  }

  const exact = new Intl.NumberFormat(locale, {
    maximumFractionDigits: 0,
  }).format(badge);

  if (Math.abs(badge) < COMPACT_COUNT_THRESHOLD) {
    return { display: exact };
  }

  return {
    display: new Intl.NumberFormat(locale, {
      notation: "compact",
      maximumFractionDigits: 1,
    }).format(badge),
    label: exact,
  };
}
