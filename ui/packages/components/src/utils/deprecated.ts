const warned = new Set<string>();

export function warnDeprecatedProp(
  component: string,
  usage: string,
  replacement: string
) {
  if (!import.meta.env.DEV) {
    return;
  }

  const key = `${component}:${usage}`;
  if (warned.has(key)) {
    return;
  }
  warned.add(key);

  console.warn(
    `[${component}] ${usage} is deprecated and will be removed in 2.31. ${replacement}`
  );
}
