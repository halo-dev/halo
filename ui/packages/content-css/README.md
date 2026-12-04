# @halo-dev/content-css

CSS-only typography for Halo rich text rendered outside the editor.

Use it wherever Halo content is displayed as HTML: themes, comment widgets,
plugins, notifications, snapshots and any other integration that needs the
same content presentation.

## Installation

```bash
pnpm add @halo-dev/content-css
```

## Usage

Load the stylesheet and add `halo-content` to the element that contains the
rendered HTML:

```css
@import "@halo-dev/content-css/content.css";
```

```html
<div class="halo-content" th:utext="${post.content.content}"></div>
```

If the host uses Tailwind CSS, import this package after Tailwind so the
`components` layer is already ordered before `utilities`. Untrusted HTML must
be sanitized by the integration; this package does not include a sanitizer.

### Compact content

Comments, notifications and snapshots usually need a denser rhythm. Add
`halo-content-sm` next to the base class:

```html
<div class="halo-content halo-content-sm">...</div>
```

The variant only changes spacing and font scale. It does not change the HTML
structure or the tokens that themes can override.

### Dark mode

`content.css` includes a default dark token set. It activates when the content
element or any ancestor uses `data-theme="dark"` or the `dark` class:

```html
<div data-theme="dark">
  <article class="halo-content">...</article>
</div>
```

```html
<article class="halo-content dark">...</article>
```

The host still owns the page background and text color. The default dark tokens
only change links, borders, surfaces and muted text. Override them the same way
as the light tokens when a theme needs its own palette.

### Console and User Center

The Halo UI preset maps content tokens to Halo's `--ui-*` design tokens, so
content follows the Console/UC theme and dark mode automatically:

```ts
import "@halo-dev/content-css/content.css";
import "@halo-dev/content-css/presets/halo-ui.css";
```

## Theme integration

The default palette is neutral and inherits the host text color. Map the
public tokens to theme values to make content match the site:

```css
@import "@halo-dev/content-css/content.css";

.halo-content {
  --halo-content-font-sans: var(--theme-font-body);
  --halo-content-text: var(--theme-text);
  --halo-content-heading: var(--theme-heading);
  --halo-content-link: var(--theme-accent);
  --halo-content-border: var(--theme-border);
}
```

The main tokens are:

| Token                            | Purpose                           |
| -------------------------------- | --------------------------------- |
| `--halo-content-font-sans`       | Body font family                  |
| `--halo-content-font-mono`       | Code and keyboard font family     |
| `--halo-content-font-size`       | Base font size                    |
| `--halo-content-line-height`     | Base line height                  |
| `--halo-content-text`            | Body text color                   |
| `--halo-content-heading`         | Heading color                     |
| `--halo-content-muted`           | Secondary text color              |
| `--halo-content-link`            | Link color                        |
| `--halo-content-border`          | Borders and rules                 |
| `--halo-content-surface`         | Table headers and subtle surfaces |
| `--halo-content-code-bg`         | Inline code background            |
| `--halo-content-code-text`       | Inline code text color            |
| `--halo-content-code-block-bg`   | Code block background             |
| `--halo-content-code-block-text` | Code block text color             |
| `--halo-content-radius`          | Content block radius              |
| `--halo-content-paragraph-gap`   | Paragraph spacing                 |
| `--halo-content-heading-gap`     | Space above headings              |
| `--halo-content-block-gap`       | Space after blocks                |

The complete contract lives in `src/tokens.css`.
The default dark overrides live in `src/tokens-dark.css`.

## Scope

The package covers Markdown typography and Halo editor nodes, including:

- headings, paragraphs, lists, task lists, blockquotes and rules
- links, emphasis, highlights, keyboard keys and footnotes
- tables, including automatic horizontal scrolling and the editor's
  `.halo-table-wrapper`
- inline code, code blocks, and block-level audio, video, iframe and picture
  media, including media inside figures
- `details` disclosures, galleries and columns

This release intentionally does not override the editor's inline layout styles
for galleries, columns and tables. Those blocks keep the layout saved by the
editor. Semantic block classes and full theme control are planned for a later
release.

## Migrating from `.markdown-body`

`.markdown-body` is kept as a temporary alias so existing integrations can
migrate without changing their markup first. New code should use
`halo-content`. Remove `github-markdown-css` when migrating; loading both
packages on the same element will produce conflicting rules.

The alias will be removed in the next major version.

## License

MIT. The structure is inspired by
[github-markdown-css](https://github.com/sindresorhus/github-markdown-css),
which is also MIT licensed.
