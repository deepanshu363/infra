# PDSBUIL-3504 - Add a "danger zone" to the product page so product admins can disable their own product from the UI

**Jira:** [PDSBUIL-3504](https://enterprisetools.atlassian.net/browse/PDSBUIL-3504) | Status: **Ready for Testing** | Updated: 2026-05-26T15:10:20.252-0400 | Refreshed: 2026-06-09T12:40:49Z

## Purpose
Adds a self-service way for a product admin to disable (decommission) their product directly from the Radar UI, instead of filing a Jira ticket. The Jira description says: "With the removal of the active flag from the launchpad product management page, there is no way for a product admin to disable their product... We should give them the ability to do it, similar to how a github repository settings page has a 'danger zone'." The implementation adds a new `/Advanced` tab inside the per-product route tree, a "Danger zone" panel with a `Disable` button, a confirmation modal, a new `POST product/Disable` backend endpoint, Redux plumbing (action / slice flag / epic / toasts / post-action redirect), and an EF Core migration named `DisableProductPermission`.

Why this exists at all: product lifecycle. Products get created (sometimes mistakenly, sometimes during proof-of-concept work, sometimes for projects that get cancelled), and there's now no in-app way for the product owner to take them down. The Jira description explicitly observes that requiring users to file a ticket means "they are not very likely to do it." The intended user persona is a product admin (any user with the `ProductAction` permission against a specific product id). **Uncertain - the actual permission name / group membership in QA env is not visible in this diff** - QA needs to confirm which account+product pair has the permission before exercising the positive path.

Historical note: the writeup references an "Active flag" that was previously visible in the launchpad product-management page and was removed in some prior change. The diff under review does not contain that earlier change; QA should check whether any *other* Active-flag UIs still exist (admin tools, etc.) that need regression coverage.

## Issue / Core problem
The launchpad product-management page no longer surfaces the `Active` flag, so once a product exists there is no UI path for a product admin to take it down themselves. The Jira description notes that requiring users to file a ticket to decommission "they are not very likely to do it." This ticket fills that gap with a deliberately scary-looking UI control modeled on GitHub's danger-zone pattern.

## Requirements (what "done" means)
- A new `Advanced` page under the per-product route, reachable from the product menu via a settings-gear icon (`MdSettingsSuggest` tab added in `src/routes/Product/Menu.tsx`).
- A visually distinctive "Danger zone" panel with a `Disable` button gated by an authorization check on the new `product/disable` API (`src/routes/Product/Advanced/index.tsx` + `Action.tsx` using `IfAllowed`).
- Clicking `Disable` opens a confirmation modal naming the product, then on confirm dispatches `DISABLE_PRODUCT` which POSTs to `product/disable`.
- On success: toast, close the modal, refresh navigation, and navigate the user to `/` (`reloadEpics.ts` + `toastEpics.ts`).
- On failure: error toast (`toastEpics.ts`).
- Backend `POST Product/Disable` accepts a product id, returns 204, requires the `ProductAction` permission against that product id, and sets the product Active flag to 0 (`radar-backend-866.diff:17-24`).
- A new EF Core migration `DisableProductPermission` seeds the data needed by the new permission check. **Uncertain - the migration `.cs` Up/Down body is not in the spooled diff** (only the 5804-line Designer snapshot is visible; the snapshot length is normal for EF Core).

Additional requirements that are *implied* but not explicitly visible in code (QA must verify):
- A disabled product must be filtered out of the launchpad / sidenav product list. The post-disable redirect to `/` assumes a clean view; if the launchpad still lists `Active=0` products, the UX is broken.
- The `Advanced` tab itself should reasonably be invisible or guarded for users without `ProductAction` permission - currently `Menu.tsx` appears to render the tab unconditionally, and only the Disable button inside is `IfAllowed`-wrapped. Worth confirming with the dev whether this is by design.
- The `DisableProductPermission` migration must apply cleanly and idempotently on QA and PROD databases that already have prior permission rows - no FK conflicts, no duplicate-row errors on re-run.
- The disable operation should be auditable - some persistent record of who disabled what, when. Not visible in the diff.
- After redirect to `/`, the disabled product should not still appear in the user's favorites / recently-viewed widgets with broken links.

## What dev changed - per PR

### PR #699 [radar-client]: "[PDSBUIL-3504] Add Advanced tab with Disable product"
**Files touched:**
- `src/redux/actions/url.ts` - adds a `NAVIGATE` action that takes a path string (`radar-client-699.diff:7-12`); used to move the user away from a product page once it's been disabled. Sibling to the pre-existing `OPEN_URL` action (which opens an external link / new tab); the naming distinction matters but is undocumented in the file.
- `src/redux/epics/navigateEpic.ts` - new epic that listens for `NAVIGATE` and calls wouter's `navigate(path)` then swallows the action (`filter(() => false)`; `radar-client-699.diff:69-86`). Side-effect-only by design - downstream epics cannot chain off `NAVIGATE`.
- `src/redux/epics/navigateEpic.test.ts` - verifies the epic calls `navigate('/home')` exactly once and emits nothing (`radar-client-699.diff:45-67`).
- `src/redux/epics/index.ts` - registers `navigateEpic` in the root epic list (`radar-client-699.diff:26, 36`).
- `src/redux/epics/product/disableProductEpic.ts` - new epic built via `ajaxPostEpicFactory` against `POST product/disable` (lowercase in the action constant; `radar-client-699.diff:114-136`).
- `src/redux/epics/product/disableProductEpic.test.ts` - uses the shared `ajaxPostEpicTester` helper to assert the POST/FULFILLED/REJECTED triangle (`radar-client-699.diff:101-107`). The test delegates entirely to the helper and does **not** assert the request body shape - if the action payload contract drifts (e.g. `ProductId` is renamed), this test will silently still pass.
- `src/redux/epics/product/reloadEpics.ts` - on `DISABLE_PRODUCT_FULFILLED`, dispatches both `FETCH_NAVIGATION` (refresh the product list in the sidenav) and `NAVIGATE('/')` (kick the user back to the launchpad) (`radar-client-699.diff:181-198`).
- `src/redux/epics/product/reloadEpics.test.ts` - tests both reload epics (`radar-client-699.diff:161-180`). Uses an `index++` counter to assert against array positions in the epic list - fragile if the array gets reordered.
- `src/redux/epics/product/toastEpics.ts` - adds success and error toasts for `DISABLE_PRODUCT_FULFILLED` / `_REJECTED` (`radar-client-699.diff:206-225`).
- `src/redux/epics/product/index.ts` - registers `disableProductEpic` + spreads `reloadEpics` into the product epics array (`radar-client-699.diff:142-155`).
- `src/redux/slices/product/index.ts` - adds `disabling: boolean` to `initialState` (`radar-client-699.diff:289-292`) and three new reducer cases (`DISABLE_PRODUCT`, `DISABLE_PRODUCT_FULFILLED`, `DISABLE_PRODUCT_REJECTED`) toggling `state.disabling` (`radar-client-699.diff:304-312`); exports the new action creators (`radar-client-699.diff:316-322`).
- `src/redux/slices/product/types.ts` - adds `disabling: boolean` to `ProductState` (`radar-client-699.diff:334`).
- `src/redux/slices/product/index.test.ts` - updates two existing reducer tests to include the new `disabling: false` field in the test state (`radar-client-699.diff:255-280`).
- `src/redux/slices/modals/index.ts` - imports `DISABLE_PRODUCT_FULFILLED` and adds it to the modal-hide reducer cases so the confirmation modal closes on success (`radar-client-699.diff:235, 243`).
- `src/routes/App.tsx` - registers the new `Advanced` route under the per-product subtree (`radar-client-699.diff:346, 354`).
- `src/routes/Product/Menu.tsx` - imports `MdSettingsSuggest` and adds a `<Tab>` linking to `/Advanced` (`radar-client-699.diff:462, 470`). Note: visually distinct from the existing `FaCogs` icon used elsewhere in the same menu - worth a quick UX check that two gear-style icons don't get confused.
- `src/routes/Product/Advanced/index.tsx` - new page: renders a red-bordered card titled "Danger zone" with an `Action` that opens `SHOW_CONFIRMATION_WITH_ACTION_MODAL` whose `action` dispatches `DISABLE_PRODUCT()` (`radar-client-699.diff:421-453`).
- `src/routes/Product/Advanced/Action.tsx` - new **generic, reusable** danger-action component: red `<hr>`, title, subtitle, `IfAllowed`-gated red `Button` that dispatches the action prop, plus a `NoPermission` fallback (`radar-client-699.diff:381-406`). Designed for *future* danger actions beyond Disable - the `name`, `title`, `subtitle`, `api`, `action` props are all parameterised. Signal: more danger actions likely land in subsequent releases.
- `src/test/network/configuration.ts` - mocks `BuildConfiguration/GetValuesForGroup` returning `{RADAR_BANNER: ''}` (`radar-client-699.diff:482-484`); the link to the Disable feature is not visible in the diff - likely needed because the Advanced page mounts under product and triggers a banner/config fetch elsewhere in the app. **Uncertain**.
- `src/test/network/products.ts` - mocks `POST product/disable -> 'okay'` (`radar-client-699.diff:506`); also collapses `getAllProducts` to a one-liner.
- `src/utilities/__snapshots__/breadcrumbs.test.ts.snap` - regenerated to include the new `/Product/:product/Advanced` route (`radar-client-699.diff:518-530`).

**API path / case-sensitivity note for QA**: the client constant uses `controller: 'product'`, `action: 'disable'` (lowercase), the MSW mock uses `product/disable` (lowercase), and the backend route is `[HttpPost("Disable")]` on `ProductController` (capital `D`). ASP.NET Core routing is case-insensitive by default so this works in practice, but if you `curl` the endpoint directly, either case will hit it. Document this so future tests don't assume case-sensitivity.

**In plain English:** Adds the new `Advanced` (danger-zone) tab under each product in Radar, with a `Disable` button that confirms, calls the new API, then toasts + closes the modal + refreshes the nav + navigates back to `/`. The danger-zone component is built generic so future destructive actions can reuse it.

### PR #866 [radar-backend]: "[PDSBUIL-3504] Add Disable endpoint" (PR title not in prs.json - inferred from commit metadata)
**Files touched:**
- `RadarBackend/Controllers/ProductController.cs` - new `Disable` action method with the full attribute stack `[HttpPost("Disable")] / [ValidateModelFilter] / [ProducesResponseType(204)] / [ProductAction(AuthorizationArgumentsType.ProductIdInModel, "ProductId")]` (`radar-backend-866.diff:13-16`). Takes `ActionByProductIdModel`, checks `productService.ProductExistsById(model.ProductId)` (throws `NotFoundException("product", model.ProductId)` if missing; `radar-backend-866.diff:19-22`), then `await UpdateActiveFlag(new ActiveFlagModel { ProductID = model.ProductId, Active = 0 })` (`radar-backend-866.diff:23`).

  Notable: `Disable` is declared `async Task` and uses `await` when delegating to `UpdateActiveFlag`. The visible diff context shows `UpdateActiveFlag` is *itself* `async Task` (`radar-backend-866.diff:5`) but its body calls `productService.UpdateActiveFlag(model);` **without** await (`radar-backend-866.diff:6`). This is a latent async-without-await on the existing method that the new `Disable` inherits - if the underlying `productService.UpdateActiveFlag` is genuinely async and throws asynchronously, the exception will become an unobserved task exception rather than reaching the HTTP error pipeline as a 500. Not introduced by this PR but worth flagging. **Uncertain - the signature of `productService.UpdateActiveFlag` is not in the diff**; if it's truly synchronous (`void` return), then the wrappers' `async` keyword is purely cosmetic and there is no exception-handling concern.
- `RadarBackend/Migrations/20260323205905_DisableProductPermission.Designer.cs` - new EF Core snapshot file (5804 lines, which is the normal full-schema snapshot every migration regenerates - not suspicious). The actual `Up`/`Down` migration body file (`20260323205905_DisableProductPermission.cs`) is referenced by the snapshot but is **not present in the spooled diff** (spool truncation cap). The migration name strongly implies a new permission row is seeded. QA should also confirm whether `RadarContextModelSnapshot.cs` was updated in the same PR - if the snapshot was added but `RadarContextModelSnapshot.cs` wasn't bumped to match, the migration toolchain will complain.

**In plain English:** Adds `POST product/Disable` which 404s if the product doesn't exist, otherwise sets `Active=0` via the existing `UpdateActiveFlag` path, gated by `ProductAction` authorization. A new EF Core migration seeds a permission row whose contents I couldn't read in the truncated diff.

## What LLM (me) thinks - assessment
**Minor gap (specify)**: the feature is wired end-to-end and the code reads as consistent, but there is one substantive concern and a few smaller ones.

The substantive concern: **UI promise vs. backend behavior**. The Advanced page subtitle reads "We will delete the server and hide the product in Radar" (`radar-client-699.diff:444-446`). The backend endpoint (`radar-backend-866.diff:23`) only flips `Active=0` via `UpdateActiveFlag`. Nothing in the visible diff destroys a server or cascades the disable into provisioning teardown. If "delete the server" is supposed to happen, it must live behind an `Active=0` side-effect elsewhere - a DB trigger, a queued message in `ProvisioningService`, an event handler watching `Active` changes, or a sibling PR under a different ticket in this release (`DestroyProcessor.cs` was touched by PDSBUIL-3612/3605 work). This is the single most important question for QA and dev.

Smaller concerns:
- `radar-backend-866.diff:5-7` - The existing `UpdateActiveFlag` is `async Task` but does not await its inner `productService.UpdateActiveFlag(model)` call. Inherited by `Disable`. See PR-866 notes above. Latent, not new.
- `radar-backend-866.diff:19-23` - The "exists" check and the update are not atomic. A product deleted by another admin between line 19 and line 23 could produce a different error than the clean 404. Low-impact in practice.
- The backend ships **no unit test** for the new `Disable` action - prs.json lists only `ProductController.cs` and migration files for PR #866, no `RadarTests/...` change. The existing `UpdateActiveFlag` is presumably tested; mirroring that test for `Disable` would be cheap.
- The Advanced page renders the danger zone unconditionally - it does not check whether the product is already disabled. A user who navigates back to `/Product/<p>/Advanced` after disabling will see a "Disable" button for an already-disabled product. The backend will accept it as a no-op (idempotent), but the UX is misleading.
- Authorization is asserted in the UI by `<IfAllowed api={DISABLE_PRODUCT_API} productId={productId}>` (`radar-client-699.diff:392-401`) and on the backend by `[ProductAction(AuthorizationArgumentsType.ProductIdInModel, "ProductId")]` (`radar-backend-866.diff:16`). The same `[ProductAction]` attribute is *presumably* on the existing `UpdateActiveFlag` since it accepts `ActiveFlagModel` with a product id, but **that attribute is not visible in the diff context** (only the method signature on line 5 is visible) - so this is an inference, not a verified equivalence.
- Modal contract: the Advanced page binds `loading: state => state.product.disabling` into `SHOW_CONFIRMATION_WITH_ACTION_MODAL`. The modals slice diff doesn't show that the modal infrastructure consumes this selector - I'm assuming the shared modal supports a `loading` prop. **Uncertain** until verified at runtime.

## Cross-check (security / errors / tests / edges)
- **Security**: The endpoint is gated by `[ProductAction(AuthorizationArgumentsType.ProductIdInModel, "ProductId")]` (`radar-backend-866.diff:16`). The UI gates the button with `<IfAllowed api={DISABLE_PRODUCT_API} productId={productId}>` (`radar-client-699.diff:392-401`). The `ProductId` is sent in the request body (`ActionByProductIdModel`), not in the route - so CSRF protection depends entirely on whatever global antiforgery middleware is registered; worth confirming antiforgery is enabled for state-changing POSTs on this controller. No new secrets, no widened IAM, no token logging. Disable is irreversible from the UI per the subtitle text "Only an Orbit administrator can re-enable a disabled product" (`radar-client-699.diff:446`); the confirmation modal mitigates accidents, but there is no GitHub-style typed-product-name confirmation as a second gate (product opinion, not a correctness issue).
- **Error handling**:
  - Backend throws `NotFoundException` for missing product (`radar-backend-866.diff:21`); other failures bubble up through exception middleware (not in this diff).
  - UI has `DISABLE_PRODUCT_REJECTED` reducer (`radar-client-699.diff:310-312`) + error toast (`radar-client-699.diff:221-225`). The `disabling` flag is correctly reset on both fulfilled and rejected (`radar-client-699.diff:307-312`).
  - **Latent async-without-await**: `UpdateActiveFlag` (existing) is `async Task` but calls its inner method without await (`radar-backend-866.diff:6`). If the inner call is genuinely async and throws, the exception is unobserved. New `Disable` inherits this path. Recommend dev confirm `productService.UpdateActiveFlag` is sync or fix the wrapper.
  - **TOCTOU**: `ProductExistsById` check (line 19) and `UpdateActiveFlag` call (line 23) are not atomic; a deletion in between yields a different error shape than 404.
- **Tests**:
  - `radar-client-699.diff:40-67` - `navigateEpic.test.ts` (new).
  - `radar-client-699.diff:88-107` - `disableProductEpic.test.ts` (new, delegates to `ajaxPostEpicTester` - doesn't assert request body shape).
  - `radar-client-699.diff:156-180` - `reloadEpics.test.ts` (new, uses `index++` array-position pattern - fragile to reorders).
  - `radar-client-699.diff:247-282` - two existing slice tests updated for the new `disabling` field.
  - `radar-client-699.diff:506` - MSW handler added for `POST product/disable`.
  - **Zero new tests on the backend side** in the visible diff. The new `Disable` controller action has no unit test in `RadarTests/Controllers/ProductControllerTest.cs`. This is the most concrete test gap.
  - No E2E / integration test exercises the new tab. The shared `RadarUiSmoke` Jenkins job covers it generically.
- **Edge cases**:
  - Disabling a product the current user is currently "in" - the UI navigates to `/` (`radar-client-699.diff:197`), correct.
  - Disabling an already-disabled product - backend re-calls `UpdateActiveFlag(..., Active=0)`, presumably idempotent (**uncertain** - body of `productService.UpdateActiveFlag` not in diff).
  - **Already-disabled product still shows Disable button**: the Advanced page doesn't check current Active state (`radar-client-699.diff:421-453`).
  - Race: `FETCH_NAVIGATION` and `NAVIGATE('/')` are dispatched together on FULFILLED (`radar-client-699.diff:181-198`); if `FETCH_NAVIGATION` is slow, the user may land on `/` with a stale sidenav momentarily. Low risk.

## Questions for the dev
- The UI subtitle says "We will delete the server and hide the product in Radar" (`radar-client-699.diff:444-446`) but the backend `Disable` only flips `Active=0` (`radar-backend-866.diff:23`). Is the server-deletion side-effect happening elsewhere (DB trigger, queued message in `ProvisioningService`, event handler watching `Active` changes, sibling PR in this release), or does the UI copy overstate what the endpoint does?
- The EF migration `20260323205905_DisableProductPermission` `.cs` (Up/Down) is not in the spooled diff - what does it seed? A new `Permission` row, an `ActionAccess` mapping, both? Does the `Permissions` table already include a row that grants `product/disable` to existing product-admin groups, or is a manual seeding step needed post-migration in PROD?
- Is the new `Advanced` tab supposed to be visible to users without `ProductAction` permission (currently it appears unconditionally in `Menu.tsx`), or should the tab itself be wrapped in `<IfAllowed>` so unauthorized users don't see a tab that leads to a `NoPermission` page?
- Is `productService.UpdateActiveFlag` synchronous (`void` return) or async? The wrapper at `radar-backend-866.diff:5-7` is `async Task` but does not await; if the inner call is async, this swallows async exceptions. If it's sync, the wrapper's `async` is cosmetic but harmless.
- Why no backend unit test for the new `Disable` action in `RadarTests/Controllers/ProductControllerTest.cs`?
- What is the rollback story if a PROD admin disables the wrong product? Is there a documented Orbit-admin runbook to flip `Active=1`, or do they file a DBA ticket?
- Does the migration timestamp `20260323205905` (March 23, 2026) play well with PROD DB state from after that date? EF should skip-by-timestamp correctly, but worth confirming nothing in the snapshot conflicts with later migrations like `20260501142036_DroppedIpConfig` / `20260514181629_ServerVmNameIsNotNull` from PDSBUIL-3605.
- Why does this PR add a `BuildConfiguration/GetValuesForGroup` mock returning `{RADAR_BANNER: ''}` (`radar-client-699.diff:482-484`) - is the Advanced page (or some parent route) fetching banner config on mount?

## What QA should test - concrete plan
1. **Tab visibility / positive auth**: On `https://radar-qa.<env>/Product/<test-product>/Advanced`, confirm the red "Danger zone" panel renders with a `Disable` button when the logged-in user has `ProductAction` permission.
2. **Tab visibility / negative auth (URL direct)**: As a user WITHOUT `ProductAction` permission on the test product, navigate to `/Product/<product>/Advanced` directly via URL. Confirm the page renders the `NoPermission` fallback (not 404, not blank, not the Disable button). Separately check whether the gear `MdSettingsSuggest` tab in `Menu.tsx` is still visible to that user - file a UX bug if it is, since clicking leads nowhere useful.
3. **Modal Cancel**: With a permitted user, click `Disable`. Verify the modal opens with: (a) title is "Disable product", (b) message includes the product shortname (in `<code>` per the JSX), (c) primary button label - capture exact string (likely "Confirm" or "Disable" depending on shared modal default), (d) clicking X/Cancel closes the modal and no POST fires.
4. **Modal Confirm + happy path**: Click `Disable`, confirm. Observe in browser devtools Network tab: `POST <api-base>/product/disable` with `{ProductId: <id>}`. Response 204. Then verify (a) success toast appears - capture exact string and compare against the `createSuccessToastPayload('product', 'updated')` template used by sibling product actions, (b) modal closes, (c) page redirects to `/`, (d) on hard refresh the sidenav, launchpad product grid, favorites widget, and recently-viewed list no longer include the disabled product.
5. **Double-click guard**: Try double-clicking the Confirm button - expect exactly one POST, not two. The `disabling` flag in state should prevent the second.
6. **API direct - 404**: `curl -X POST <api-base>/product/disable -d '{"ProductId": 99999}'` for a non-existent id; expect 404 with body matching the `NotFoundException("product", ...)` shape.
7. **API direct - 403**: As a user without `ProductAction` permission, hit the API directly for a real product; expect 403 (or whatever the `ProductAction` attribute returns - capture and document).
8. **Idempotency**: Disable an already-disabled product (re-run the same call). Expect 204. Verify the DB row still has `Active=0` and no audit-log corruption.
9. **API case-sensitivity**: `curl POST product/disable` and `curl POST product/Disable` should both work (ASP.NET routing is case-insensitive). Document for future test authors.
10. **Critical - server-deletion side-effect**: Pick a test product that has at least one provisioned server (verify via `GET /Server/GetByProductId/<id>` or Servers tab). Note the server row in `Server` table and the GCE VM name. Disable the product. Within 60s, re-query the server row - expect `Active=0` or destroy-queued. Within 10 min, check the GCE project for the VM - expect gone or destroy-marked. If neither happens, the UI subtitle "We will delete the server" is misleading and must be fixed (code or copy). Capture findings either way.
11. **Re-enable path**: The UI claims "Only an Orbit administrator can re-enable a disabled product." Identify the actual mechanism: (a) SQL `UPDATE Product SET Active=1`, (b) admin-only endpoint, (c) separate Orbit admin tool. Document the path with exact steps and verify it works to flip the test product back. Without this, disable is a one-way trip in QA.
12. **Concurrent disable / two-admin race**: Open the product in two browser sessions (admin A and admin B). Click Disable in A, confirm. Before A's POST completes, click Disable in B, confirm. Expect both to return 204, no crash, no audit-log corruption. Verify `disabling: true` is per-session (client state), not a server lock.
13. **Migration applies cleanly**: Before deploy, snapshot QA `RadarDB` Permissions table row count. Apply `20260323205905_DisableProductPermission` (auto-migrate on startup or `dotnet ef database update`). Diff row counts. Confirm the new permission row(s) exist with expected ProductAction/api name matching `DISABLE_PRODUCT_API = {controller:'product', action:'disable'}`. Verify on a DB that already had a partial run that re-applying is a no-op (no FK error, no duplicate-row error).
14. **Snapshot regen didn't break unrelated UI**: Run `npm test` / `npx vitest` on `radar-client` locally with PR #699 checked out and confirm `breadcrumbs.test.ts` passes (snapshot regenerated; stale snapshot from concurrent PR could conflict). Visually smoke-test 2-3 unrelated product subtabs (Triggers, Vault, Docker) to confirm no regression from route table changes.
15. **Snapshot regen Jenkins**: Run the `Radar UI Smoke` Jenkins job to catch regressions in unrelated UI routes.

**Manual / visual checks not covered by automation:**
- Verify red border / `text-danger` styling renders correctly in light and (if supported) dark themes.
- Confirm `MdSettingsSuggest` (gear) is visually distinct from any pre-existing `FaCogs` icon already in the product menu - two similar gear icons in the same menu is a UX smell.
- Take before/after screenshots of `/Product/<p>/Advanced` for the PDSI testing doc evidence section.
- Open browser devtools Console while mounting the Advanced page - check for any React warnings (`Action.tsx` nests `<IfAllowed>` and `<NoPermission>` as siblings - verify no duplicate-key or mount-order warnings).
- Accessibility quick pass: tab-key navigation reaches the Disable button, the button has a proper aria-label, screen reader announces "Danger zone" as a region (the `<h3>` should suffice but worth a NVDA/VoiceOver pass given this is destructive).
- Migration smoke on a fresh container: deploy a fresh `RadarBackend` container to a clean QA DB and confirm startup logs show the migration applied without error.

Jenkins jobs to consider: `Radar UI Smoke` (`https://jenkins-qa.orbit.corp.entsec.com/product/proteto/job/ProTeTo/job/Generic_Tests/job/RadarUiSmoke/`), `Radar Validation` (`https://jenkins-qa.orbit.corp.entsec.com/product/proteto/job/ProTeTo/job/Generic_Tests/job/RadarValidation/`).

## Questions for QA (you / Deepanshu)
- Which QA user account has `ProductAction` permission on which test products? We need an explicit account+product pair for both the positive (can-disable) and negative (cannot-disable) test paths.
- Is there a `proteto-disable-sandbox` or similar throwaway product in QA we're explicitly allowed to disable/re-enable repeatedly? If not, who can provision one?
- Is there an existing Jenkins / `pdsValidation` test that hits `POST product/disable`, or a generic Radar-controller endpoint enumerator that asserts 204 + auth check? If not, add one to `pdsValidation` under the radar/product area.
- Is there an existing UI test (Playwright / Cypress / whatever the team uses) that exercises product-tab navigation? If yes, it needs a new case for `/Advanced`; if no, `Radar UI Smoke` is our only safety net.
- Does our UI test framework support the `IfAllowed` conditional rendering pattern, or will we need a custom helper to assert the `NoPermission` fallback?
- Do we have a screenshot/text fixture from a prior product-action test (e.g. UpdateActiveFlag-style smoke) we can diff against for the toast strings?
- Does the QA testing doc on PDSI already cover prior product-state changes (e.g. `UpdateActiveFlag` smoke)? If so, extend it rather than write parallel steps.
- Do we have a staging DB snapshot we restore from for migration dry-runs in isolation before the full backend deploy?

## Learning notes for QA
This change touches two layers of Radar: the **C# backend** (`radar-backend`, ASP.NET Core controller + EF Core migration) and the **TypeScript SPA** (`radar-client`, React + Redux Toolkit + redux-observable epics + wouter router).

**Pattern for product-scoped actions (well-trodden):** define an `Api` constant for the controller/action pair, factory-build an ajax epic with `ajaxPostEpicFactory`, add three action types to the slice (`X`, `X_FULFILLED`, `X_REJECTED`) and a transient boolean (`disabling`) on state to drive the modal loading indicator. The "open modal then trigger action on confirm" pattern is `SHOW_CONFIRMATION_WITH_ACTION_MODAL` from the `modals` slice - that's the standard danger-action wrapper across Radar.

**Authorization (client + server both gate, test both):** the client uses `<IfAllowed api={...} productId={...}>` to conditionally render the action button, falling back to `<NoPermission/>`. The server uses `[ProductAction(AuthorizationArgumentsType.ProductIdInModel, "ProductId")]` on the controller method. Both layers must be tested independently - a user can have stale client permissions cached (or hand-craft a request bypassing the UI), and the server attribute is the real gate. **How `IfAllowed` actually checks permissions client-side (e.g. does it call `/me/permissions` once at login or per-component) is not visible in this diff** - worth a follow-up to document this once authoritatively in `.knowledge/`.

**EF Core migrations in this repo** are applied automatically on `RadarBackend` startup (the standard `db.Database.Migrate()` pattern); **uncertain - the actual call site is not in this diff**. This is a recurring question across PRs in this release and we should answer it authoritatively in `.claude/knowledge/` once by grepping `Program.cs` / `Startup.cs`. The `Designer.cs` file every migration generates is a full schema snapshot (5804 lines here is normal, not a code smell). The `.cs` (Up/Down) sibling file is the actual migration body - in this diff it's truncated; on a real env, both files need to exist and `RadarContextModelSnapshot.cs` needs to be bumped to match.

**Relationship between `Active=0` and server teardown (orbit-provisioner):** The UI subtitle "We will delete the server" implies the disable action cascades into the provisioner. The provisioner side (`Provisioner/Processors/impl/DestroyProcessor.cs`) is touched in sibling PRs (PDSBUIL-3612 / -3605) in this same 4.19.0 release. The mechanism connecting them is **not visible in this diff** - it could be a DB trigger, a polling worker, a message-bus event, or simply that nothing connects them and the UI copy is aspirational. QA's job is to find out empirically by running test 10 above and grepping the provisioner logs for the test product id around the disable timestamp. Once verified, the answer belongs in `.claude/knowledge/orbit-lifecycle.md` so we don't have to re-discover next release.

**The reusable `Action.tsx`** is a signal: more danger actions (delete builds? hard-delete products? rotate vault?) likely land in future releases. When they do, the work will be 1-2 lines in the new Advanced page + new redux slices/epics + new backend endpoint + new migration row - no UI component work needed.

## Progress

_Last refreshed: 2026-06-09T12:40:49Z_

**Current state:**
- Jira status: **Ready for Testing**
- Risk (deep-review): **med**
- Correctness verdict: draft has minor issues
- Completeness verdict: usable but gappy
- Outstanding Questions for dev: **8**
- Outstanding Questions for QA: **8**

**Initial refresh - baseline established. Future refreshes will show new comments / status changes here.**

**QA validation log (fill in as you test):**

- [ ] Reviewed deep-review writeup
- [ ] Asked dev outstanding questions
- [ ] Ran proposed Jenkins jobs for this ticket
- [ ] Manual validation steps completed
- [ ] Signed off


---
## Review provenance

This writeup was produced by a 3-stage cross-validated pipeline:
1. **Primary reviewer** drafted the writeup from the diffs.
2. **Adversarial correctness reviewer** independently re-read the diffs and flagged 3 factual issues / 2 hallucinated citations / 4 weak verdicts / 6 missing concerns.
3. **Adversarial completeness reviewer** flagged 5 missing requirements / 2 weak PR summaries / 9 missing test steps / 6 missing dev-questions / 6 missing QA-questions.

Final verdicts:
- Correctness reviewer: draft has minor issues
- Completeness reviewer: usable but gappy




