export function assignHeadingDepths<T extends { level: number }>(
  headings: T[]
): (T & { depth: number })[] {
  const ancestors: number[] = [];

  return headings.map((heading) => {
    while (
      ancestors.length > 0 &&
      ancestors[ancestors.length - 1] >= heading.level
    ) {
      ancestors.pop();
    }

    const depth = ancestors.length;
    ancestors.push(heading.level);

    return { ...heading, depth };
  });
}
