<script lang="ts" setup>
import {
  defaultHighlightStyle,
  HighlightStyle,
  syntaxHighlighting,
  type LanguageSupport,
} from "@codemirror/language";
import { Compartment, EditorState } from "@codemirror/state";
import { EditorView } from "@codemirror/view";
import { basicSetup } from "codemirror";
import { onBeforeUnmount, onMounted, shallowRef, watch } from "vue";
import { presetLanguages, type CodemirrorProps } from "./supports";

const props = withDefaults(defineProps<CodemirrorProps>(), {
  modelValue: "",
  height: "auto",
  focusRing: true,
  language: "yaml",
  extensions: () => [],
});

const emit = defineEmits<{
  (e: "update:modelValue", value: string): void;
  (e: "change", value: string): void;
}>();

const wrapper = shallowRef<HTMLDivElement>();
const cmState = shallowRef<EditorState>();
const cmView = shallowRef<EditorView>();

const themeCompartment = new Compartment();
const languageCompartment = new Compartment();

const resolveTagColor = (tagNames: string[]) => {
  if (tagNames.includes("comment") || tagNames.includes("meta")) {
    return "var(--ui-color-foreground-muted)";
  }
  if (tagNames.includes("keyword")) {
    return "color-mix(in oklab, var(--ui-color-primary) 52%, var(--ui-color-foreground))";
  }
  if (tagNames.includes("string") || tagNames.includes("deleted")) {
    return "color-mix(in oklab, var(--ui-color-danger) 60%, var(--ui-color-foreground))";
  }
  if (tagNames.includes("literal") || tagNames.includes("inserted")) {
    return "color-mix(in oklab, var(--ui-color-success) 60%, var(--ui-color-foreground))";
  }
  if (tagNames.includes("regexp") || tagNames.includes("escape")) {
    return "color-mix(in oklab, var(--ui-color-warning) 60%, var(--ui-color-foreground))";
  }
  if (tagNames.includes("invalid")) {
    return "var(--ui-color-danger)";
  }
  if (
    tagNames.includes("typeName") ||
    tagNames.includes("namespace") ||
    tagNames.includes("className")
  ) {
    return "color-mix(in oklab, var(--ui-color-success) 60%, var(--ui-color-foreground))";
  }
  if (
    tagNames.includes("definition(variableName)") ||
    tagNames.includes("local(variableName)")
  ) {
    return "color-mix(in oklab, var(--ui-color-primary) 52%, var(--ui-color-foreground))";
  }
  return "color-mix(in oklab, var(--ui-color-info) 60%, var(--ui-color-foreground))";
};

// Reuse the default highlight tags so the editor does not need an extra
// @lezer/highlight dependency, and rebind their colors to semantic tokens.
const tokenHighlightStyle = HighlightStyle.define(
  defaultHighlightStyle.specs.map((spec) => {
    const tagNames = (Array.isArray(spec.tag) ? spec.tag : [spec.tag]).map(
      (tag) => tag.toString()
    );
    return { ...spec, color: resolveTagColor(tagNames) };
  })
);

// Every editor chrome color references a semantic token, so the editor
// follows the host theme without reading data-theme in JavaScript.
const createCustomTheme = (height: string) => {
  return EditorView.theme({
    "&": {
      height,
      width: "100%",
      color: "var(--ui-color-foreground)",
      backgroundColor: "var(--ui-color-surface)",
      colorScheme: "inherit",
    },
    "&.cm-focused": {
      outline: props.focusRing ? "1px solid var(--ui-color-ring)" : "none",
    },
    ".cm-scroller": {
      fontFamily: "var(--ui-font-mono)",
      fontSize: "var(--ui-control-font-size-md)",
    },
    ".cm-content": {
      caretColor: "var(--ui-color-foreground)",
    },
    ".cm-cursor, .cm-dropCursor": {
      borderLeftColor: "var(--ui-color-foreground)",
    },
    "&.cm-focused > .cm-scroller > .cm-selectionLayer .cm-selectionBackground, .cm-selectionBackground, .cm-content ::selection":
      {
        backgroundColor:
          "color-mix(in oklab, var(--ui-color-primary) 30%, transparent)",
      },
    ".cm-activeLine": {
      backgroundColor: "var(--ui-color-surface-muted)",
    },
    // The active line is painted above the selection layer, so its opaque
    // background would hide the selection highlight.
    "&:has(.cm-selectionBackground) .cm-activeLine": {
      backgroundColor: "transparent",
    },
    ".cm-gutters": {
      backgroundColor: "var(--ui-color-surface-subtle)",
      color: "var(--ui-color-foreground-muted)",
      border: "none",
    },
    ".cm-gutters-before": {
      borderRight: "1px solid var(--ui-color-border)",
    },
    ".cm-gutters-after": {
      borderLeft: "1px solid var(--ui-color-border)",
    },
    ".cm-activeLineGutter": {
      backgroundColor: "var(--ui-color-surface-muted)",
      color: "var(--ui-color-foreground)",
    },
    ".cm-matchingBracket": {
      backgroundColor:
        "color-mix(in oklab, var(--ui-color-primary) 12%, transparent)",
      outline: "1px solid var(--ui-color-primary)",
    },
    ".cm-nonmatchingBracket": {
      backgroundColor:
        "color-mix(in oklab, var(--ui-color-danger) 12%, transparent)",
      outline: "1px solid var(--ui-color-danger)",
    },
    ".cm-panels": {
      backgroundColor: "var(--ui-color-surface-subtle)",
      color: "var(--ui-color-foreground)",
    },
    ".cm-panels-top": {
      borderBottom: "1px solid var(--ui-color-border)",
    },
    ".cm-panels-bottom": {
      borderTop: "1px solid var(--ui-color-border)",
    },
    ".cm-tooltip": {
      backgroundColor: "var(--ui-color-surface-elevated)",
      color: "var(--ui-color-foreground)",
      border: "1px solid var(--ui-color-border)",
    },
    ".cm-searchMatch": {
      backgroundColor:
        "color-mix(in oklab, var(--ui-color-warning) 12%, transparent)",
      outline: "1px solid var(--ui-color-warning)",
    },
    ".cm-searchMatch.cm-searchMatch-selected": {
      backgroundColor:
        "color-mix(in oklab, var(--ui-color-warning) 60%, var(--ui-color-foreground))",
    },
    ".cm-selectionMatch": {
      backgroundColor:
        "color-mix(in oklab, var(--ui-color-warning) 12%, transparent)",
    },
    ".cm-specialChar": {
      color: "var(--ui-color-danger)",
    },
    ".cm-button": {
      backgroundImage: "none",
      backgroundColor: "var(--ui-color-surface-muted)",
      border: "1px solid var(--ui-color-border)",
      borderRadius: "var(--ui-radius-sm)",
      color: "var(--ui-color-foreground)",
    },
    ".cm-button:hover": {
      backgroundColor: "var(--ui-color-surface-subtle)",
    },
    ".cm-button:active": {
      backgroundColor: "var(--ui-color-surface-elevated)",
    },
    ".cm-textfield": {
      backgroundColor: "var(--ui-color-surface)",
      border: "1px solid var(--ui-color-border)",
      borderRadius: "var(--ui-radius-sm)",
      color: "var(--ui-color-foreground)",
    },
    ".cm-tooltip-section:not(:first-child)": {
      borderTop: "1px solid var(--ui-color-border)",
    },
    ".cm-tooltip-above .cm-tooltip-arrow:before": {
      borderTopColor: "var(--ui-color-border)",
    },
    ".cm-tooltip-above .cm-tooltip-arrow:after": {
      borderTopColor: "var(--ui-color-surface-elevated)",
    },
    ".cm-tooltip-below .cm-tooltip-arrow:before": {
      borderBottomColor: "var(--ui-color-border)",
    },
    ".cm-tooltip-below .cm-tooltip-arrow:after": {
      borderBottomColor: "var(--ui-color-surface-elevated)",
    },
    ".cm-foldPlaceholder": {
      backgroundColor: "var(--ui-color-surface-muted)",
      border: "1px solid var(--ui-color-border)",
      color: "var(--ui-color-foreground-muted)",
    },
  });
};

const createCmEditor = () => {
  let extensions = [
    basicSetup,
    EditorView.lineWrapping,
    syntaxHighlighting(tokenHighlightStyle),
    themeCompartment.of(createCustomTheme(props.height)),
    languageCompartment.of([]),
    EditorView.updateListener.of((viewUpdate) => {
      if (viewUpdate.docChanged) {
        const doc = viewUpdate.state.doc.toString();
        emit("update:modelValue", doc);
        emit("change", doc);
      }
    }),
  ];

  if (props.extensions) {
    extensions = extensions.concat(props.extensions);
  }

  cmState.value = EditorState.create({
    doc: props.modelValue,
    extensions,
  });

  cmView.value = new EditorView({
    state: cmState.value,
    parent: wrapper.value,
  });

  loadLanguage();
};

async function loadLanguage() {
  let language: LanguageSupport;

  if (!props.language) {
    return;
  }

  if (typeof props.language === "string") {
    const loader = presetLanguages[props.language];
    if (!loader) {
      throw new Error(`Language ${props.language} not found`);
    }
    language = await loader();
  } else {
    language = props.language;
  }

  cmView.value?.dispatch({
    effects: languageCompartment.reconfigure(language),
  });
}

onMounted(() => {
  createCmEditor();
});

// Update the codemirror editor doc when the model value changes.
watch(
  () => props.modelValue,
  (newValue) => {
    if (!cmView.value) {
      return;
    }

    if (newValue !== cmView.value.state.doc.toString()) {
      cmView.value.dispatch({
        changes: {
          from: 0,
          to: cmView.value.state.doc.length,
          insert: newValue,
        },
      });
    }
  }
);

watch(
  () => props.height,
  (newHeight) => {
    if (cmView.value) {
      cmView.value.dispatch({
        effects: themeCompartment.reconfigure(createCustomTheme(newHeight)),
      });
    }
  }
);

watch(
  () => props.language,
  () => {
    loadLanguage();
  }
);

// Destroy codemirror editor when component unmounts
onBeforeUnmount(() => {
  cmView.value?.destroy();
});
</script>
<template>
  <div ref="wrapper" class="codemirror-wrapper w-full"></div>
</template>
