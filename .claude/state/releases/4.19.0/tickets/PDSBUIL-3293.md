# PDSBUIL-3293 - Sync Prod/QA permission management: refactor RadarBackend auth + config layout, remove Jira integration, fix two SQL migrations, surface user "Active" flag in UI

**Jira:** [PDSBUIL-3293](https://enterprisetools.atlassian.net/browse/PDSBUIL-3293) | Status: **Ready for Testing** | Updated: 2026-04-10T11:30:39.957-0400 | Refreshed: 2026-06-09T12:40:49Z

## Purpose
Bring Radar's authentication / authorization / signup story into a single shape across environments, so the Prod and QA Radar instances stop diverging in who can do what. The Jira ticket frames it as "permission section in Prod and QA are not synced... right now [admin] has to be done page by page." The PRs deliver three coordinated changes that together support that:

1. A backend refactor that splits all `*Configuration` interfaces/impls out of `RadarBackend/Libraries` into their own `RadarBackend/Configuration` namespace and rewires the auth/token flow through a new `ITokenService` + `membershipService.EnsureUser(...)` path (867), gated by a new `IsSignupEnabled` flag that is force-true in Prod (radar-backend-867.diff:489-500).
2. Full removal of the dormant Jira-defects integration so it stops being a per-environment surface (868).
3. Two small DB migration corrections that block clean cross-environment schema reapply (884/885) plus a `PermissionsReset` migration shipped with 867.

The radar-client change (700) surfaces the new `User.active` flag in the Admin > Users table so admins can see deactivated accounts.

The user-visible acceptance criterion this should deliver: after 4.19.0, a user granted "admin" at the product level on Prod can perform product-admin operations across all pages of that product without the root-admin team having to re-grant page-by-page. The deployment ordering (which environment gets the `PermissionsReset` migration first, and whether it runs automatically or behind an operator gate) is not in the diffs and needs to be confirmed with the dev (see Questions for the dev).

## Issue / Core problem
Jira description: "the permission section in Prod and QA are not synced ... it was done to restrict product teams to create Jobs in QA. But ideally that should be planned differently. If we remove ourselves from the root user, we are expecting admin level permission for any product that is given admin permission but right now that has to be done page by page."

Two concrete code-level pain points back this up:

- **SSO users were issued tokens without ever being persisted.** Old MembershipController.SSOCallback called `authService.GetToken(new UserModel(username, email, wwid, costCenter, businessGroup, businessUnit))` with a freshly-constructed UserModel (deleted at radar-backend-867.diff:446). That means per-product permission state had no stable user row to attach to, so admin grants couldn't carry across pages reliably.
- **Two earlier migrations had bugs** (typo in the column-list parentheses, wrong promotion-state value, wrong index name) that would break a clean Prod build of the schema (radar-backend-884.diff:10, 31, 34).

## Requirements (what "done" means)
- After successful LDAP or SSO auth, the user is persisted/updated via `membershipService.EnsureUser(...)` before a token is issued (radar-backend-867.diff:403-410, 447).
- Token issuance is routed through a dedicated `ITokenService.GetToken(userId, username, isServiceAccount)` rather than `authService.GetToken(user)` (radar-backend-867.diff:411, 421, 430, 448).
- `IsSignupEnabled` is honored from `AuthenticationConfiguration` but force-true in Prod (radar-backend-867.diff:489-500). (Inferred from the diff â€” Jira description does not explicitly call out a signup flag.)
- Authorization-failure exception path exists end-to-end: `ForbiddenException` is defined (radar-backend-867.diff: new `RadarBackend/Exceptions/ForbiddenException.cs` at lines 504-520) and mapped to HTTP 403 in `LoggingAndExceptionFilter.cs`.
- All Jira-defect code paths, models, package reference (`Atlassian.SDK 13.0.0`), and tests are removed; build still compiles and `BuildController.BuildRecord` no longer calls `jiraService.*` (radar-backend-868.diff).
- DB migrations `20260330195414_FilteredUsersIndex` and `20260514104619_BuildMilestoneAborted` apply cleanly: the `IX_Users_Username` drop matches the actual existing index name, the `BuildMilestones` INSERT has matching parens, and `PromotionState=0` (not 7) for `BUILD ABORTED` (radar-backend-884.diff:10, 31, 35). (Inferred â€” Jira description doesn't mention migrations.)
- A new `PermissionsReset` migration is included to reset permission state during the Prod/QA sync (Designer snapshot at radar-backend-867.diff:766+; the actual `.cs` body is truncated past the spool â€” see Questions for the dev).
- Radar UI shows the user `active` boolean as an "Active" column on the Admin Users page (radar-client-700.diff:33-55, 65). The backend must serialize `active` in whatever endpoint feeds this grid (no backend DTO change visible in the diffs).
- **BackendStartupSucceedsWithCurrentAppsettings** â€” every `required` property added in 867 on the `Configuration/impl/*.cs` files must be present in appsettings.json on every target environment. Missing keys will throw at DI resolution, not at use-site (see Cross-check.Edge cases).
- **DownMigrationCleanRollback** â€” the `Down()` of `20260330195414_FilteredUsersIndex` still drops `IX_Users_BuildSystemLogin_Unique` / `IX_Users_Email_Unique` / `IX_Users_Wwid_Unique` and recreates the unique versions plus `IX_Users_Username`; on a fresh DB, rollback does not symmetrically reverse Up(). Either treat as accepted-broken or fix.
- **BuildMilestoneAborted Down() case sensitivity** â€” the new `Down()` deletes rows by exact match `BuildMilestoneName = 'BUILD ABORTED'` (radar-backend-884.diff:44). On a case-sensitive collation, any row inserted with different casing won't be deleted.
- **BuildControllerTest coverage for Jira-removal** â€” the three deleted test files (JiraControllerTest, JiraRepositoryTest, JiraServiceTest) leave a coverage gap; at least one BuildControllerTest case should assert that a request containing `BugTrackingProjectName` is silently ignored (no Jira side effect, no exception).
- **`ITokenService` DI registration is present** â€” the diff shows it injected into MembershipController but the interface, impl, and `Dependencies.cs` registration are past the spool truncation. Backend must boot and resolve `ITokenService` at the first login attempt.
- **`PermissionsReset` migration is idempotent** â€” Designer snapshot is visible; the Up()/Down() body is not. Running it twice (e.g. after partial failure) must not corrupt UserPermissions / ProductPermissions tables.

## What dev changed - per PR

### PR #867 [radar-backend]: namespace move from `Libraries` to `Configuration` + auth/token refactor + new `PermissionsReset` migration + `ForbiddenException` + Prod-forced signup
**Files touched (the spooled diff is 1502 lines and is truncated mid-`PermissionsReset.Designer.cs`; there are almost certainly more files past the truncation, including `ITokenService.cs`, `IMembershipService.cs` with the `EnsureUser` definition, and likely test updates for `MembershipControllerTest.cs`):**

- `RadarBackend/Configuration/I*Configuration.cs` (renamed from `RadarBackend/Libraries/I*Configuration.cs`) â€” moves 8 config interfaces (Auth, Ecm, Integration, Network, Radar, Smtp, Taxonomy) into a new `RadarBackend.Configuration` namespace. Pure organization, plus `IAuthenticationConfiguration` gains `bool IsSignupEnabled { get; }`.
- `RadarBackend/Configuration/impl/*Configuration.cs` â€” matching impls moved/recreated in `Configuration.impl`. Properties are now marked `required` on every config class (AuthenticationConfiguration is 13 source lines; the `required` modifier is visible inside each new file). Practical effect: any consumer or appsettings binding missing a key fails at startup instead of returning null at use-site.
- `RadarBackend/Dependencies.cs` â€” at the new file's lines around 180-186 (diff lines 489-500), `IAuthenticationConfiguration` is now built by reading both `AuthenticationConfiguration` and `RadarConfiguration` and OR-ing `radarConfig.IsProd || authConfig.IsSignupEnabled` into `authConfig.IsSignupEnabled` before returning. Net effect: signup is always enabled in Prod regardless of config-file value.
- `RadarBackend/Controllers/MembershipController.cs` â€” `Authenticate` (diff:391-411), `AuthenticateService` (diff:415-422), `RefreshToken` (diff:425-431), and `SSOCallback` (diff:434-451) all rewired. `authService.AuthenticateUserLDAP(...)` now returns a result whose fields are fed to `membershipService.EnsureUser(...)`, then `tokenService.GetToken(user.Id, user.Username, user.IsServiceAccount)` issues the JWT. Note for QA: `AuthenticateService` calls `membershipService.UpdateLastLogin(user.Username)` BEFORE issuing the token (diff:420-421); `Authenticate` does NOT call `UpdateLastLogin`; this asymmetry is preserved from the old code path. Also, in `SSOCallback` the SAML extraction order swapped â€” `username = GetUsername()` now precedes `email = GetNameID()` (diff:439-440); was that fixing an actual SAML attribute mapping bug? See Questions for the dev.
- `RadarBackend/Exceptions/ForbiddenException.cs` (new, diff:504-520) and `RadarBackend/Filters/LoggingAndExceptionFilter.cs` â€” new exception type plus a 403 mapping branch.
- `RadarBackend/Migrations/20260327181535_PermissionsReset.Designer.cs` (new, ~5800 lines of EF model snapshot, starts at diff:766) â€” EF migration designer snapshot for a `PermissionsReset` migration. The non-designer `.cs` body is not visible in the spooled diff.
- Many controller/service/repository/helper files (TagGithub, TriggerJob, RadarAmazonBatch, BackendHelper, etc.) get only a `using RadarBackend.Configuration;` line added because their dependency interfaces moved namespace â€” mechanical follow-ons of the namespace split.

**Spool note:** the diff is 1502 lines and Read returned a truncation marker; the `ITokenService` interface/impl, `EnsureUser` impl, MembershipControllerTest updates, and the actual `PermissionsReset.cs` Up/Down body are all past that boundary. Reviewers should not assume their absence.

**In plain English:** This PR is the structural skeleton for the Prod/QA permission sync â€” it makes every successful login (LDAP or SSO) reconcile the user into the local Users table via `EnsureUser` and centralizes JWT minting in one `ITokenService`, so per-product admin permissions can attach to a real user row rather than to an ephemeral `UserModel`. The namespace move and the `required` modifier across config impls are housekeeping that came along for the ride, but the `required` modifier is a deployment-risk surface.

### PR #868 [radar-backend]: remove the entire Jira-defects integration (controllers, services, repos, client wrapper, models, mocks, tests, package, config keys)
**Files touched:**
- Deleted: `RadarBackend/Controllers/JiraController.cs`, `Services/IJiraService.cs`, `Services/impl/JiraService.cs`, `Libraries/IJiraClientWrapper.cs`, `Libraries/impl/JiraClientWrapper.cs`, `Libraries/impl/JiraInstance.cs`, `Repositories/IJiraRepository.cs`, `Repositories/impl/JiraRepository.cs`, `Models/Output/Jira/JiraDefectDto.cs`, `Mocks/JiraMocks.cs`, `RadarTests/Controllers/JiraControllerTest.cs`, `RadarTests/Repositories/JiraRepositoryTest.cs`, `RadarTests/Services/JiraServiceTest.cs` â€” whole Jira-defect subsystem removed.
- `RadarBackend/Controllers/BuildController.cs` â€” `IJiraService jiraService` constructor parameter removed; `BuildRecord` no longer reads `BugTrackingProjectName/Version/Components`, no longer calls `jiraService.SetJiraDefectsByProjectNameAndVersion[Components]` or `SetJiraOpenDefects`. Roughly 60 lines of defect-sync code deleted, including the two try/catch blocks at radar-backend-868.diff:78-114 that previously swallowed Jira failures.
- `RadarBackend/Configuration/IIntegrationConfiguration.cs` + impl â€” `JiraPass` and `JiraUrl` properties removed.
- `RadarBackend/RadarBackend.csproj` â€” `Atlassian.SDK 13.0.0` package reference removed (source-file line near 62; diff lines 470-481).
- `RadarBackend/appsettings.json` â€” `JiraPass` and `JiraUrl` config keys removed.
- `RadarBackend/Dependencies.cs` â€” JiraInstance, IJiraClientWrapper, IJiraService, IJiraRepository DI registrations removed (around source lines 49, 67, 108, 139 â€” diff hunks `@@ -49,8 @@`, `@@ -67,7 @@`, `@@ -108,7 @@`, `@@ -139,7 @@`).
- `RadarBackend/Mocks/MockContext.cs`, `RadarBackend/Mocks/README.md` â€” mock setup and "46xx" ID range marked `[UNUSED]`.
- `RadarTests/Dependencies.cs` â€” test DI registrations for Jira removed.

**In plain English:** Removes the Atlassian.SDK-based defect-sync that was wired into build-record creation; nothing now hits Jira from the Radar backend. This trims one source of Prod/QA configuration drift (`JiraPass`/`JiraUrl` no longer need to be set per environment) and removes Atlassian.SDK 13.0.0 plus any transitive packages (e.g. RestSharp if it was only pulled in by Atlassian.SDK) â€” confirm none of those packages remain via `dotnet list package --include-transitive`. There is no visible diff for any `/api/Configuration` endpoint that would have exposed `JiraPass`/`JiraUrl`, so this removal is most likely transparent to external consumers.

### PR #884 [radar-backend]: forward-only fix for two broken migrations
**Files touched:**
- `RadarBackend/Migrations/20260330195414_FilteredUsersIndex.cs` â€” `Up()` (diff:10) now drops `IX_Users_Username` (was `IX_Users_Username_Unique`); `Down()` (diff:19) now recreates `IX_Users_Username` (was `IX_Users_Username_Unique`). **Down() is only partially cleaned up** â€” it still drops `IX_Users_BuildSystemLogin_Unique` / `IX_Users_Email_Unique` / `IX_Users_Wwid_Unique` and recreates unique-suffixed versions of indexes that Up() doesn't always match. On a fresh DB, a Down right after Up would not return the schema to its pre-migration state.
- `RadarBackend/Migrations/20260514104619_BuildMilestoneAborted.cs` â€” `Up()` (diff:31) had a missing closing bracket in the column list (`[BuildMilestoneLevel,[PromotionState]` â†’ `[BuildMilestoneLevel],[PromotionState]`) and inserted `PromotionState=7`, which is now `0` (diff:35). `Down()` (diff:44) rewritten to use bracketed identifiers and match the new milestone name casing exactly: `DELETE FROM [dbo].[BuildMilestones] WHERE [BuildMilestoneName] = 'BUILD ABORTED'`.

**In plain English:** Forward-only migration-correctness fix â€” without it, applying the schema from scratch crashes on a syntax error and inserts the wrong promotion-state value. Required for any "reset both environments to the same schema" exercise. **Note**: the rollback path was not symmetrically fixed; treat Down() as best-effort.

### PR #885 [radar-backend]: identical patch to #884
**Files touched:** Byte-for-byte the same changes to `20260330195414_FilteredUsersIndex.cs` and `20260514104619_BuildMilestoneAborted.cs` as PR #884.

**In plain English:** The two patches are byte-identical. Without target-branch metadata in prs.json I cannot tell whether one PR targets `master` and the other targets a `release/4.19` branch (legitimate cherry-pick), or whether one is a redundant resubmission. See Questions for the dev.

### PR #700 [radar-client]: surface `User.active` in Admin > Users grid
**Files touched:**
- `src/redux/slices/permissions/types.ts:19` â€” adds `active: boolean` to the `User` type.
- `src/redux/slices/permissions/index.test.ts:102`, `src/test/mocks/permissions.ts:8, 15, 22` â€” test fixtures updated with `active: true`.
- `src/routes/Admin/Users/index.tsx:13` â€” adds a `.BOOLEAN({ field: 'active' })` column to the Users table builder.
- `src/routes/Admin/Users/__snapshots__/index.test.ts.snap` â€” snapshot updated to include the new "Active" column header and "Yes" cells.

**In plain English:** Surfaces the per-user `active` flag in the Admin Users grid so an admin can see deactivated users. **Coordination risk:** the redux `User` type now declares `active: boolean` as a required field, but every existing test mock had to add `active: true`. Any API response that doesn't include `active` will produce an undefined value rendered through `.BOOLEAN(...)`. Need to confirm the backend's `/api/Membership/AllPermissions` (or whichever endpoint feeds this grid) is shipped in 4.19.0 with `active` populated in its response, otherwise the UI shows blanks or misleading "No" cells.

## What LLM (me) thinks - assessment
Verdict: **minor gap (specify)** â€” the implementation direction is correct and self-consistent, but there are concrete loose ends.

- **The `EnsureUser` + `tokenService` rewiring is correct and addresses the real bug.** Old SSO flow (radar-backend-867.diff:446, deleted) called `authService.GetToken(new UserModel(username, email, wwid, costCenter, businessGroup, businessUnit))` â€” a UserModel constructed inline, never persisted. The new flow (diff:403-411 for LDAP, diff:447-448 for SSO) calls `membershipService.EnsureUser(...)` first and then issues the token using the persisted `user.Id` + `user.IsServiceAccount`. This is what makes "admin permission given at product level" actually attach to a stable user row, which is exactly the symptom the Jira description complains about.
- **`IsSignupEnabled` Prod-override is consistent with the ticket goal, but with a caveat.** `Dependencies.cs` (diff:489-500) does `authConfig.IsSignupEnabled = radarConfig.IsProd || authConfig.IsSignupEnabled;` â€” signup is always on in Prod. This actually aligns with the Jira ask: auto-provisioning a Users row on every successful SSO is precisely what lets `EnsureUser` give per-product admin grants a stable user to attach to. The real question is upstream â€” **what filters who can complete SSO at the IdP layer?** I cannot see anywhere in the truncated diff that *reads* `IsSignupEnabled` to actually gate signup; that read-site is likely past the spool truncation in `EnsureUser` or its callers. Flag for QA, but don't treat as a bug a priori.
- **Jira-defect removal looks atomic in the visible diff.** All references in 868 (controller, service, repo, client wrapper, models, DI registrations, csproj package, appsettings keys, mocks, tests) are removed in a single PR, and `BuildController.BuildRecord` is correctly stripped of both the `setJiraDefects` flag handling (diff:42-66) and the try/catch around `SetJiraDefectsBy*` (diff:78-114). I can't confidently claim "no dangling `using RadarBackend.Services` for `IJiraService` anywhere" â€” many service/repository/helper files are past the spool truncation point â€” but everything I can see is consistent.
- **Migration fixes in 884/885 are correct on Up(), partial on Down().** The `[BuildMilestoneLevel,[PromotionState]` typo is plainly a T-SQL syntax error and the bracket close is right. The `PromotionState 7 â†’ 0` change is a value choice I cannot validate from the diff â€” `0` is presumably the "unset/none" value in the enum, but the enum isn't visible. The `IX_Users_Username_Unique` â†’ `IX_Users_Username` rename is plausible (the migration was broken because the actual index on the table is `IX_Users_Username`). Down() in `FilteredUsersIndex` was not symmetrically cleaned up â€” see per-PR notes above.
- **Duplicate-looking PRs 884/885 may not be duplicates.** Their diffs are byte-identical, but without prs.json metadata (target branch) I can't tell whether one is a cherry-pick to a release branch. If both target the same branch, second-merge is a no-op git-wise. Worth a spot-check on `master` HEAD of radar-backend to confirm there's no third merge that re-introduces the typo.

## Cross-check (security / errors / tests / edges)
- **Security â€” secret-surface reduction:** `JiraPass` was a plaintext field in `appsettings.json`; removing it (radar-backend-868.diff:632-637) reduces secret surface. Vault may still hold the `JiraPass` secret with no consumer after 868; consider rotating it out as a cleanup task. No new secrets in plaintext appear in the diffs I read.
- **Security â€” auth-flow tightening with a counter-risk:** The new `EnsureUser` + persisted-user flow is a net improvement for token issuance (no more JWTs minted from ephemeral UserModels), but **auto-provisioning on SSOCallback widens the Radar user surface** from "whoever has been explicitly added" to "anyone in the enterprise IdP who can reach SSOCallback." Combined with `IsSignupEnabled` being force-true in Prod (Dependencies.cs diff:489-500), this is a meaningful expansion. The mitigation is upstream SAML-response filtering / IdP application scoping; QA should confirm IdP scoping has not changed.
- **Error handling:** The new `ForbiddenException` â†’ 403 path is added correctly in the filter (radar-backend-867.diff `LoggingAndExceptionFilter.cs` hunk). `BuildController.BuildRecord` previously swallowed Jira failures in two try/catch blocks (radar-backend-868.diff:78-114, deleted) â€” removing Jira removes the swallowing, which is fine because there's nothing left to swallow. `EnsureUser` is called unconditionally in the new login paths (radar-backend-867.diff:403-411, 447) â€” if it throws, the user gets no token and login fails. Whether that's desirable depends on the `EnsureUser` impl, which is past the spool truncation.
- **Tests â€” coverage gaps:**
  - PR #867 changes MembershipController's constructor (adds `ITokenService`) but the spooled diff does NOT include `MembershipControllerTest.cs` updates. The truncation may be hiding them; if not, DI construction in the test will fail.
  - PR #868 deletes 3 test files (JiraControllerTest, JiraRepositoryTest, JiraServiceTest) and updates BuildControllerTest. Worth grepping for any `Mock<IJiraService>` left in other test files that would now silently pass without calling Jira.
  - PR #884/885 has zero new tests â€” migration syntax fixes aren't unit-tested, but a smoke-apply against a fresh DB would catch them.
  - PR #700 updates a snapshot only.
- **Edge cases:**
  - **`required` config properties = startup-fail-fast risk.** Adding `required` to every property in `Configuration/impl/*.cs` (AuthenticationConfiguration, EcmConfiguration, IntegrationConfiguration, RadarConfiguration, SmtpConfiguration, TaxonomyConfiguration) means any appsettings drift between Prod and QA that omits a key now manifests as a crash-on-boot instead of silently binding to null. QA should start the backend with deliberately incomplete appsettings to confirm the error message clearly names the missing key.
  - **`BuildController.BuildRecord` empty-string guards deleted.** PR #868 removed the "default to a space" guards for empty `BugTrackingProjectName/Version/Components` (diff:42-66). If the underlying DB column has a NOT NULL constraint and callers send null (rather than empty string), INSERT will now SQL-error. If callers always send empty strings, behavior is unchanged.
  - **`PermissionsReset` migration is named destructively.** Designer is visible at radar-backend-867.diff:766+; the actual `.cs` body is not. A migration that resets permissions could truncate UserPermissions / ProductPermissions / GroupPermissions; needs eyes on the actual SQL before running on QA, and definitely before running on Prod.
  - **EF migration ordering.** PR #867 introduces `20260327181535_PermissionsReset` (earlier timestamp) and PR #884 fixes `20260330195414_FilteredUsersIndex` (later timestamp). EF applies in timestamp order, so `PermissionsReset` runs BEFORE `FilteredUsersIndex` on any DB behind both. The Designer snapshot in `PermissionsReset` must reflect the model state PRECEDING `FilteredUsersIndex`; EF won't catch a mismatch but `dotnet ef migrations add` later will report "pending changes."
  - **Already-applied broken migration won't re-run.** If QA or Prod already applied `20260330195414_FilteredUsersIndex` or `20260514104619_BuildMilestoneAborted` under the old (broken) code, EF's `__EFMigrationsHistory` table thinks the migration ran and won't re-run it. Fixing the C# does not heal an environment that already applied the bad version â€” recovery path is manual SQL (`DELETE FROM __EFMigrationsHistory WHERE MigrationId = '...'` then re-apply).
  - **`BuildMilestoneAborted` Down() and case sensitivity.** New Down() uses exact-case `'BUILD ABORTED'` (radar-backend-884.diff:44). On a case-sensitive SQL collation, any row inserted with mixed casing (e.g. `'Build Aborted'` from the old broken Up()) won't be deleted by the new Down(). Minor but worth a one-line note for ops.
  - **`PromotionState=7 â†’ 0` is a data-meaning change for any environment that already inserted the row.** If a QA env already has `PromotionState=7` for `BUILD ABORTED`, the fix won't update it â€” a manual `UPDATE BuildMilestones SET PromotionState=0 WHERE BuildMilestoneName='BUILD ABORTED'` may be needed.
  - **radar-client `.BOOLEAN({ field: 'active' })` relies on backend serialization.** No backend diff shows the User DTO being updated to emit `active`. Either it was shipped in a prior release, or there's an unlinked backend PR â€” confirm via inspecting the actual `/api/Membership/AllPermissions` response after deploy.

## Questions for the dev
- PR #884 and PR #885 are byte-for-byte the same migration patch. Are they targeting the same branch (one is redundant) or different branches (e.g. `master` vs `release/4.19` cherry-pick)? prs.json in the state dir doesn't carry the target-branch field for me to disambiguate.
- The `PermissionsReset` migration designer file is huge (radar-backend-867.diff:766+) but its non-designer `.cs` Up/Down body is past the spool truncation. What does `Up()` actually do â€” truncate `UserPermissions` / `ProductPermissions` / `GroupPermissions`? Re-seed defaults? This is the load-bearing piece of "sync Prod and QA permissions" and we need to know exactly what it deletes / inserts.
- Where is `ITokenService` defined and where is it registered in `Dependencies.cs`? The diff shows it being injected into MembershipController but neither the interface, impl, nor registration is visible in the spooled 1502 lines. Was it added in this PR or pre-existing?
- Where is `IMembershipService.EnsureUser(...)` defined? It's called from 3 places in MembershipController but the impl isn't in the visible diff. Is it an upsert (idempotent on repeat login) or an insert (would throw on second login)?
- `radarConfig.IsProd || authConfig.IsSignupEnabled` (radar-backend-867.diff:489-500) â€” forcing signup-enabled in Prod was intentional? If so, what upstream control restricts who can complete SSO and trigger auto-provisioning?
- `20260514104619_BuildMilestoneAborted` flipped `PromotionState` from `7` to `0`. What does `0` mean in the `PromotionState` enum (`None` / `Unpromoted`)? Was `7` the right value originally, and on environments where it was already inserted, do we need a manual UPDATE?
- `20260330195414_FilteredUsersIndex` previously dropped `IX_Users_Username_Unique`; now it drops `IX_Users_Username`. If QA or Prod has already applied the old (broken) migration, the fix won't run again â€” is there a manual `__EFMigrationsHistory` cleanup planned, or is the assumption "fresh DB only"?
- The Down() of `20260330195414_FilteredUsersIndex` still drops `_Unique`-suffixed index names that Up() doesn't always match. Intentionally left as best-effort, or should it be fixed for symmetry?
- radar-client PR #700 surfaces `User.active`; does the radar-backend User DTO already include `active` in `/api/Membership/AllPermissions` (or whichever endpoint feeds Admin > Users)? I didn't see a backend serialization change for it in the 867 diff.
- In `SSOCallback`, the SAML extraction order swapped â€” `username = GetUsername()` now precedes `email = GetNameID()` (radar-backend-867.diff:439-440). Was this fixing an actual SAML attribute mapping bug observed in Prod, or pure cosmetic?
- Is `Atlassian.SDK 13.0.0` removal expected to also drop transitive packages (e.g. `RestSharp`)? After deploy, what's the expected `dotnet list package --include-transitive` output?
- What's the deployment ordering across QA and Prod for 4.19.0 â€” does the `PermissionsReset` migration run during the automated EF migration step, or is it gated behind a manual operator playbook?
- On environments that already ran the broken `20260514104619_BuildMilestoneAborted` migration (would have crashed at the syntax error and the row in `__EFMigrationsHistory` would not exist), nothing special is needed. But if it somehow recorded as applied, how is the row supposed to be cleaned up?

## What QA should test - concrete plan
1. **LDAP login persists the user.** On a fresh QA Radar instance, log in via LDAP as a username that does not yet exist in `Users`. Hit `POST /api/Membership/Authenticate` (radar-backend-867.diff:391). After 200 response, query `Users` â€” confirm a new row with the LDAP `username/email/wwid/costCenter/businessGroup/businessUnit` exists.
2. **EnsureUser does NOT double-create on repeat login.** Repeat step 1 with the same username twice. `SELECT COUNT(*) FROM Users WHERE Username=@u` must be exactly 1 after both calls. If it's 2, `EnsureUser` is insert-only and needs to be fixed to upsert.
3. **SSO callback persists the user.** Complete an SSO round-trip to `/api/Membership/SSOCallback` (radar-backend-867.diff:434-451). Confirm (a) `AuthToken` cookie set, (b) `Users` table has the SAML username/email persisted, (c) token decodes to that user's `Id`.
4. **Token claims include `IsServiceAccount`.** Log in as a service-account user via `/api/Membership/AuthenticateService` (radar-backend-867.diff:415-422). Decode JWT; confirm `IsServiceAccount` claim is true. Repeat with a non-service user via `/Authenticate` and confirm it's false. Also confirm `UpdateLastLogin` was called for the service-account user but NOT for the LDAP user (asymmetry called out in the per-PR notes).
5. **`ITokenService` is wired and resolvable at runtime.** Hit `POST /api/Membership/Authenticate` with valid LDAP creds. If response is 500 with "Unable to resolve service for type ITokenService", the DI registration is missing. Confirm 200 + JWT in response body.
6. **`ForbiddenException` returns 403, not 401.** Identify any endpoint that throws `ForbiddenException` (grep `throw new ForbiddenException` in the backend; if none yet, this exception path is dead code on arrival â€” flag to dev). Hit it with a valid but under-privileged token; confirm HTTP 403 with body shape `{"Message":"Forbidden.",...}`.
7. **`IsSignupEnabled` Prod-override gates signup.** On a QA instance with `Radar.Environment=Prod` and `Authentication.IsSignupEnabled=false`, run SSOCallback for a username NOT in `Users`. Expect (a) Users row created (Prod override forces signup), (b) JWT issued. Repeat with `Environment=QA` and `IsSignupEnabled=false`; confirm signup is NOT performed.
8. **Backend boots with current 4.19 appsettings.** Deploy 4.19 RadarBackend to a fresh QA instance with no local overrides, tail container log, confirm `Now listening on:` is reached without `InvalidOperationException` / `RequiredMemberAttribute` errors. Then delete one key at a time from appsettings.json (e.g. `Authentication.IsSignupEnabled`, `Radar.Environment`) and restart â€” confirm the error message clearly names the missing key.
9. **Jira removal â€” BuildRecord still works.** POST `/api/Build/BuildRecord` with `BugTrackingProjectName/Version/Components` populated in the payload (radar-backend-868.diff BuildController.cs:39). Confirm 200, a new build record created, no Jira-defect records written, no "Jira" references in backend logs.
10. **`BuildController.BuildRecord` does not require `BugTrackingProjectName`.** POST `/api/Build/BuildRecord` with `BugTrackingProjectName` omitted, then empty string, then null. None should 400.
11. **Atlassian.SDK transitive dependencies fully gone.** On the built RadarBackend output, run `dotnet list package --include-transitive` and confirm no `Atlassian.*` and (if Atlassian.SDK was its only consumer) no `RestSharp`. Spot-check the deployed Docker image: `docker run --rm <image> ls /app/RadarBackend/runtimes` for any leftover Atlassian DLLs.
12. **Down migration round-trip on `FilteredUsersIndex`.** On a fresh QA SQL Server: `dotnet ef database update 20260330195414_FilteredUsersIndex`, then `dotnet ef database update <previous>` (Down). Query `sys.indexes` and confirm `IX_Users_Username` exists (not `_Unique`-suffixed), and confirm no orphan `_Unique` indexes were created on the way back.
13. **`BuildMilestoneAborted` Down() on case-sensitive collation.** Spin up a QA SQL with collation like `SQL_Latin1_General_CP1_CS_AS`, apply Up, then Down â€” confirm row with `BuildMilestoneName = 'BUILD ABORTED'` is deleted. Then manually insert `'Build Aborted'` (mixed casing) and apply Down â€” confirm whether the row is deleted (current code: it won't be on CS collation).
14. **Migration smoke from clean DB.** Run all EF Core migrations end-to-end against a clean SQL Server. Both `20260330195414_FilteredUsersIndex` and `20260514104619_BuildMilestoneAborted` must apply without SQL errors (radar-backend-884.diff:10, 31). Confirm `BuildMilestones` has a row with `BuildMilestoneName='BUILD ABORTED'`, `PromotionState=0`.
15. **`PermissionsReset` migration is idempotent and non-destructive of root-admin login.** Snapshot `Users` / `UserPermissions` / `ProductPermissions` / `GroupPermissions` on a QA copy. Apply the `PermissionsReset` migration. Log in as the existing root admin and confirm (a) login still works, (b) admin can still reach Admin > Users, (c) snapshot diff identifies exactly what changed. Apply the migration a second time; permissions tables must not corrupt.
16. **BuildMilestones cleanup on pre-existing environment.** On a QA env that previously had the typo'd Up() applied, query `SELECT * FROM BuildMilestones WHERE BuildMilestoneName='BUILD ABORTED'`. If 0 rows (typo crashed), apply the fixed migration; if 1 row with `PromotionState=7`, flag that a manual UPDATE may be needed.
17. **Permission parity Prod-shaped check on QA.** In QA, grant a test user "admin" at the product level for a single product. Confirm that user can hit previously root-only admin endpoints scoped to that product. This is the actual "sync" deliverable.
18. **UI â€” Active column renders correctly.** Open Radar UI > Admin > Users (radar-client-700.diff:65). Confirm a new "Active" column shows "Yes" for active users. Toggle a user's `active=false` in the DB (or via API if one exists), reload â€” confirm column shows "No".
19. **UI â€” Active column when backend omits the field.** Use a network interceptor (or mock backend) to return the Admin Users endpoint with `active` MISSING from each user. Open Admin > Users; flag whether the column renders blank, "No" (misleading), or crashes the page.
20. **Vault â€” JiraPass cleanup.** After deploy, confirm whether `JiraPass` is still in Vault. If yes, file an ops ticket to rotate it out â€” there's no consumer in 4.19 (radar-backend-868.diff removed all reads).

Jenkins jobs to consider: **Auth & SSO Validation** (`jenkins-qa.orbit.corp.entsec.com/product/proteto/job/ProTeTo/job/Generic_Tests/job/AuthValidation/`), **Radar Validation** (.../Generic_Tests/job/RadarValidation/), **BOM Lifecycle** (.../Generic_Tests/job/BomLifecycle/ â€” exercises BuildController.BuildRecord), **Radar UI Smoke** (.../Generic_Tests/job/RadarUiSmoke/ â€” covers Admin/Users), **Vault Validation** (.../Generic_Tests/job/VaultValidation/ â€” credential surface change).

## Questions for QA (you / Deepanshu)
- Is there an existing Jenkins validation job that exercises `POST /api/Membership/SSOCallback` end-to-end with a real SAML response, or does Auth & SSO Validation only cover LDAP `/Authenticate`? The auth refactor in 867 changes SSO behavior more than LDAP behavior â€” if only LDAP is covered, propose adding an SSO scenario that hits SSOCallback and asserts the Users row.
- Is there a "CleanDB" Jenkins job that boots Radar against an empty SQL Server and applies all migrations from scratch? Without it, only environments that hit the buggy migration the first time will benefit from 884/885.
- Does the QA testing doc for 4.19.0 already call out a "destructive migration playbook" for `PermissionsReset` (snapshot tables before, validate after, recovery if it fails partway)? If not, we need one before this migration runs on QA.
- Do we have a QA snapshot of `Users` / `UserPermissions` / `ProductPermissions` / `Groups` / `GroupPermissions` we can restore from if `PermissionsReset` goes sideways? If not, snapshot first.
- Are there appsettings.json contents (or Vault-sourced overrides) for QA that we know provide every newly-required config property? We need a checklist comparing required-properties-added-by-867 against actually-deployed appsettings before declaring "backend boots" â€” if even one is missing, deployment will fail at startup.
- Does the existing BomLifecycle / Generic_Tests / RadarValidation suite assert that `BuildRecord` no longer returns `BugTrackingProjectName` in its response? Removing the Jira side effect may change related endpoint response schemas (e.g. `/api/Build/Get`) â€” confirm snapshots are updated.
- Are there integration tests in `RadarTests` that mocked `IJiraService` and would now silently pass without calling it? Grep `Mock<IJiraService>` to make sure no test expectations were silently deleted with the service.
- Does Vault still hold the `JiraPass` secret? After 868 it has no consumer â€” should it be rotated out as part of this release, or left orphaned?
- What's the rollback plan if `PermissionsReset` corrupts permissions for the root user in QA? Is there a service-account back-door to re-grant admin, or do we need to restore from a DB snapshot?
- For radar-client PR #700: is the backend's Admin Users endpoint (likely `/api/Membership/AllPermissions`) deployed with `active` in its response in 4.19.0? Confirm via actually inspecting the response, not just type definitions.

## Learning notes for QA
The files in this ticket live in Radar's backend repo `repos/radar-backend/RadarBackend/` (controllers, services, repos, libraries, migrations) and frontend `repos/radar-client/src/` (redux slices, routes). On startup Radar runs `Dependencies.Register(builder, mocked_database)` (radar-backend-867.diff:480-503), which is the central DI graph: it reads `appsettings.json` into the `*Configuration` classes, then registers singletons (configurations, AWS clients), scoped services (repositories, services), and request-scoped controllers. The notable runtime behavior changed by 867 is in that DI graph: `IAuthenticationConfiguration` is now constructed by combining two config sections â€” meaning if either `Authentication` or `Radar` section is malformed at startup the whole backend fails to come up.

**Two `required`-related semantics worth internalizing:**

1. **C# `required` modifier:** when a property is `required`, the C# compiler ensures every constructor call sets it, AND the `Microsoft.Extensions.Configuration` binding (used by `IOptions<T>`) will throw at startup if the bound JSON object lacks that key. The shift from `string Foo { get; set; }` to `required string Foo { get; set; }` across every `Configuration/impl/*.cs` is therefore a deployment risk: any appsettings drift between Prod and QA that omits a key now manifests as a crash-on-boot instead of a `null` at use-site. This is fail-fast â€” generally desirable, but it weaponizes config drift.

2. **EF Core migration ordering:** migrations apply in timestamp order, regardless of which PR introduced them. PR #884 fixes `20260330195414_FilteredUsersIndex` and PR #867 introduces `20260327181535_PermissionsReset` â€” the latter has an EARLIER timestamp, so `PermissionsReset` runs BEFORE `FilteredUsersIndex` on any DB that's behind both. The model snapshot baked into `PermissionsReset.Designer.cs` must reflect a state PRECEDING `FilteredUsersIndex`'s changes; if it drifts, EF won't catch it but `dotnet ef migrations add` later will report "pending changes." Operationally, once a row exists in `__EFMigrationsHistory` for a given migration ID, EF will not re-run it â€” so 884/885's fixes only help on a database that has NOT yet applied the broken migration. The Jira-removal PR (868) is the kind of change that also touches the credentials/Vault story (`JiraPass` was previously a Radar-managed secret) â€” fewer secrets to rotate per environment is a small operational win, and any leftover Vault entries are now orphaned.

Finally: most `Controllers/`, `Services/`, `Repositories/`, `Helpers/` files in 867 only get a single `using RadarBackend.Configuration;` line added because the config interfaces moved namespace. If a reviewer sees a build error `IAuthenticationConfiguration is in namespace RadarBackend.Libraries` on a master pull, they should know to swap the using to `RadarBackend.Configuration`.

## Progress

_Last refreshed: 2026-06-09T12:40:49Z_

**Current state:**
- Jira status: **Ready for Testing**
- Risk (deep-review): **med**
- Correctness verdict: draft has minor issues
- Completeness verdict: usable but gappy
- Outstanding Questions for dev: **13**
- Outstanding Questions for QA: **10**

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
2. **Adversarial correctness reviewer** independently re-read the diffs and flagged 5 factual issues / 3 hallucinated citations / 4 weak verdicts / 5 missing concerns.
3. **Adversarial completeness reviewer** flagged 6 missing requirements / 5 weak PR summaries / 12 missing test steps / 11 missing dev-questions / 10 missing QA-questions.

Final verdicts:
- Correctness reviewer: draft has minor issues
- Completeness reviewer: usable but gappy




