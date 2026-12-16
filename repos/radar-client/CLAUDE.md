# radar-client

**Language**: TypeScript (React + Vite) — **Primary purpose**: Web UI for Radar — browses build records, BOMs, signing artifacts, coverity reports.
**Orbit role**: User-facing Radar interface; talks to `radar-backend` API.

## Architecture

React 18 + TypeScript, routing via [Wouter](https://github.com/molefrog/wouter). State management with Redux Toolkit + Redux Observable (RxJS). UI components use React Bootstrap + custom SCSS. Vite for bundling with multiple entry points (highcharts, vendor, app). Yarn 3 PnP — `.yarn/` is checked in; no `node_modules` directory.

## Build & test

| Action | Command | Notes |
|---|---|---|
| Install | `yarn install` | Yarn 3 PnP — `.yarn/` is checked in |
| Dev server | `yarn start` | Vite on `localhost:9090` (local-development mode) |
| Build | `yarn create-build` | Vite production build; `yarn build` also runs TypeScript check |
| Test | `yarn test` | Vitest watch mode |
| CI test | `yarn ci` | Vitest with coverage (Istanbul, 75% threshold required) |
| Lint | `yarn lint` | ESLint + Prettier; husky pre-commit hook |

## Key folders

- `src/` — React components (`hooks/`, `images/`, `redux/`, `routes/`, `types/`, `utilities/`); test setup in `src/test/`
- `public/` — static assets
- `.yarn/` — Yarn PnP cache (do not delete; required for offline install)
- `.orbit/` — CI Groovy pipelines (ci, coverage, docker, standard, auto-merge)

## Dependencies on other Orbit repos / services

- `radar-backend` — primary API
- `pipeline-common` — CI infrastructure

## Gotchas

- Yarn PnP — `node_modules` doesn't exist; runtime resolves via `.pnp.cjs`. Some tools (IDE, scripts) need a PnP plugin or `yarn dlx`.
- Husky pre-commit hook — staged commits run lint + prettier (`lint-staged`).
- Code coverage floor: PRs must not drop below 75%.
- All commits in PRs must be squashed on merge.

## Owners

Radar Team (see CONTRIBUTING.md for contact/wiki links).
