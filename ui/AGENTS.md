# Frontend Guidelines

`ui/` is the Vue 3 + TypeScript + TailwindCSS frontend, managed with pnpm workspaces.

## Structure

- `ui/console-src/` — console application (entry: `console.html`, alias `@console`).
- `ui/uc-src/` — user center application (entry: `uc.html`, alias `@uc`).
- `ui/src/` — shared code: build-time Vite helpers (`src/vite/`), locales, assets, and shared views (alias `@`); not an application entry point.
- `ui/packages/` — shared workspace packages (`@halo-dev/api-client`, `@halo-dev/components`, `@halo-dev/console-shared`, `@halo-dev/design-tokens`, `@halo-dev/editor`, `@halo-dev/shared`, `@halo-dev/ui-plugin-bundler-kit`).
- Unit tests: `*.spec.ts` files, usually under `__tests__/` next to the code they cover.

## Commands

Run from the repo root:

- `pnpm -C ui install` — install dependencies.
- `pnpm -C ui build` — production build.
- `pnpm -C ui build:dev` — development diagnostics build with source maps and Vue dev runtime.
- `./gradlew :application:bootRun -PuiDev --args="--spring.profiles.active=dev"` — build the diagnostics UI into the backend and serve it on one port.
- `pnpm -C ui typecheck` — `vue-tsc` type checking.
- `pnpm -C ui lint` — ESLint (fails on any warning).
- `pnpm -C ui format` / `pnpm -C ui format:check` — Prettier formatting.
- `pnpm -C ui test:unit` — Vitest unit tests.
- `pnpm -C ui i18n:check` — x18n validation for locale keys and usages.
- `./gradlew generateOpenApiDocs && pnpm -C ui api-client:gen` — regenerate `ui/packages/api-client` after backend contract changes.

## Conventions

- Follow existing component and composable patterns; match surrounding code rather than introducing new stylistic islands.
- Never hand-edit `ui/packages/api-client/src/` — it is generated; regenerate it instead.
- Keep application dependency versions in `ui/package.json`. For dependencies shared by workspace packages, define versions in the catalog in `ui/pnpm-workspace.yaml` and reference them with `catalog:`; never duplicate version declarations across packages.
- Payload or UX changes usually ship together with the backend change that defines the contract.

## Boundaries

- New npm dependencies require approval.
