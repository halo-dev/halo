import { enableAutoUnmount, mount } from "@vue/test-utils";
import { afterEach, beforeEach, describe, expect, it } from "vite-plus/test";
import { nextTick } from "vue";
import { VModal } from "../index";
import modalSource from "../Modal.vue?raw";

enableAutoUnmount(afterEach);

type NestedStyleRule = CSSStyleRule & { cssRules?: CSSRuleList };

function getStyleBlock(source: string) {
  return source.match(/<style>([\s\S]*?)<\/style>/)?.[1] ?? "";
}

function normalizeStyleBlock(source: string) {
  return source.replace(/@reference[^;]*;/g, "").replace(/@apply[^;]*;/g, "");
}

function flattenRules(rules: CSSRuleList, parents: string[] = []): string[] {
  const flattened: string[] = [];

  for (const rule of Array.from(rules)) {
    if (rule instanceof CSSStyleRule) {
      const styleRule = rule as NestedStyleRule;
      const selectors = styleRule.selectorText.split(",").map((s) => s.trim());
      const resolvedSelectors = parents.length
        ? selectors.flatMap((selector) =>
            parents.map((parent) =>
              selector.includes("&")
                ? selector.replace(/&/g, parent)
                : `${parent} ${selector}`
            )
          )
        : selectors;
      const declarations = Array.from(styleRule.style)
        .map(
          (property) =>
            `${property}: ${styleRule.style.getPropertyValue(property)};`
        )
        .join(" ");

      if (declarations) {
        flattened.push(`${resolvedSelectors.join(", ")} { ${declarations} }`);
      }

      if (styleRule.cssRules?.length) {
        flattened.push(...flattenRules(styleRule.cssRules, resolvedSelectors));
      }

      continue;
    }

    if (rule instanceof CSSMediaRule) {
      const nested = flattenRules(rule.cssRules, parents);

      if (nested.length) {
        flattened.push(`@media ${rule.conditionText} { ${nested.join(" ")} }`);
      }
    }
  }

  return flattened;
}

let cleanupStyles: (() => void) | undefined;

beforeEach(() => {
  const rawStyle = document.createElement("style");
  rawStyle.dataset.test = "modal-raw-style";
  rawStyle.textContent = normalizeStyleBlock(getStyleBlock(modalSource));
  document.head.appendChild(rawStyle);

  const sheet = rawStyle.sheet;

  if (!sheet) {
    throw new Error("Unable to parse Modal.vue styles");
  }

  // jsdom parses the nested rules but does not apply them when calculating
  // styles. Flatten them so getComputedStyle sees the real cascade.
  const flatStyle = document.createElement("style");
  flatStyle.dataset.test = "modal-flat-style";
  flatStyle.textContent = flattenRules(sheet.cssRules).join("\n");
  document.head.appendChild(flatStyle);

  cleanupStyles = () => {
    rawStyle.remove();
    flatStyle.remove();
  };
});

afterEach(() => {
  cleanupStyles?.();
  cleanupStyles = undefined;
});

async function mountModal(fullscreen = false) {
  const wrapper = mount(VModal, {
    attachTo: document.body,
    props: {
      visible: true,
      title: "Modal title",
      fullscreen,
    },
    slots: {
      default: `<div data-test="long-content">${"<p>Content</p>".repeat(8)}</div>`,
      footer: '<button data-test="footer">Close</button>',
    },
  });

  await nextTick();

  return wrapper;
}

describe("Modal body content sizing", () => {
  // jsdom does not run a layout engine. Assert the CSS contract that lets the
  // scroll content grow instead of clipping its bottom padding at 100% height.
  it("lets regular content grow so the bottom padding is not clipped", async () => {
    const wrapper = await mountModal();
    const content = wrapper.get(".modal-body-content").element;
    const style = getComputedStyle(content);

    expect(style.minHeight).toBe("100%");
    expect(style.height).not.toBe("100%");
    expect(style.paddingBottom).toBe("12px");
  });

  it("keeps fullscreen content at the dialog height", async () => {
    const wrapper = await mountModal(true);
    const content = wrapper.get(".modal-body-content").element;
    const style = getComputedStyle(content);

    expect(style.height).toBe("100%");
    expect(style.minHeight).toBe("100%");
  });
});
