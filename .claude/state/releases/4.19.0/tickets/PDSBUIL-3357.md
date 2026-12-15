# PDSBUIL-3357 - Make Radar backend code coverage consistent between Visual Studio and CI

**Jira:** [PDSBUIL-3357](https://enterprisetools.atlassian.net/browse/PDSBUIL-3357) | Status: **Done** | Updated: 2026-05-26T11:56:03.830-0400 | Refreshed: 2026-06-09T12:40:49Z | Assignee: Gabriela Entcheva

## Purpose
Unify how RadarBackend code coverage is collected so the numbers a developer sees locally in Visual Studio match the numbers reported by the Jenkins build. Previously, CI used AltCover with an OpenCover-shaped XML report while local VS used the built-in Microsoft Code Coverage data collector, so the two tooling chains produced two different numbers for the same code. The CI gate was therefore untrustworthy and developer self-checks against it were misleading â€” when CI blocked a merge on coverage, the developer had no way to reproduce that number on their workstation.

This ticket switches CI to coverlet/Cobertura, adds a `.runsettings` + `fccsettings.json` so VS uses the same module/source filter set, and teaches `radar-uploader` plus the `.orbit/coverage.groovy` step to read Cobertura. The change is presented as a tooling-parity change; it is NOT framed as changing the gate threshold, but it is unclear from the ticket whether a numeric drift in the reported percentage (which is plausible â€” different instrumentation can count different statements) is in or out of scope. Flag this in QA.

## Issue / Core problem
From the Jira description: "The code coverage metrics are not being collected in the same way or even using the same tools when executing the unit tests in Visual Studio or via the continuous integration job for Radar backend." Two different tooling chains produced two different numbers for the same code, making the CI gate untrustworthy and developer self-checks misleading.

## Requirements (what "done" means)
- CI and VS apply the same module / source filter set (include `RadarBackend.dll`, exclude `RadarTests.dll` and `Migrations`) â€” covered in CI via `/p:Exclude="[*]*.Migrations.*"` in the Dockerfile and in VS via `.runsettings` `ModulePath` / `Source` include/exclude regexes. Note: VS still uses MS Code Coverage as the instrumentation engine and CI uses Coverlet, so only the *filter set* is shared, not the instrumentation. Numeric parity is therefore a best-effort, not a guarantee.
- CI uses Cobertura (via coverlet) end-to-end, with both the Groovy pipeline step and `radar-uploader` reading the new format.
- The reported coverage number should not regress materially vs the AltCover-era number for the same commit (writeup-implicit; ticket should confirm tolerance).
- `[ExcludeFromCodeCoverage]`-annotated methods (`/p:ExcludeByAttribute="ExcludeFromCodeCoverage"`, Dockerfile line 128 of the diff) must be honored.
- `radar-uploader` is able to parse Cobertura XML and produce the four metrics (function coverage, uncovered functions, decision coverage, uncovered decisions) â€” `radar-uploader-11.diff` `src/parsers/coverage_parsers/cobertura.go`.
- The `.orbit/coverage.groovy` step computes total coverage from Cobertura attributes instead of OpenCover attributes â€” `radar-backend-889.diff` `.orbit/coverage.groovy` lines 25-26 in the diff.
- The uploader's `mincov` flag changes from `String` to `Int` â€” `radar-uploader-11.diff` `radar-uploader.go` line 40 of the diff, `src/coverage/coverage.go` line 73 of the diff. **All other repos in the org that call `radar-uploader coverage -mincov=...` must continue to pass a bare integer**; any caller passing `""` or `50.0` will now break.
- `go test -v ./test/...` (the new recursive form, `.orbit/Jenkinsfile` line 41 of the diff) must succeed against the new `test/parsers/...` layout â€” discovery of the new nested test packages is itself a requirement.
- The deployment order must be uploader-first: a built `radar-uploader` binary that supports `-xml=cobertura` must be present in whatever registry / artifact store the radar-backend Jenkins job pulls from before the radar-backend Dockerfile change goes live, or `standard.groovy` line 40 (now `-xml=cobertura`) will be sent to an uploader that doesn't understand it.
- Existing parser tests still pass and new Cobertura tests cover the new path â€” `radar-uploader-11.diff` `test/parsers/coverage/cobertura/cobertura_test.go`.

## What dev changed - per PR

### PR #889 [radar-backend]: coverage rework v2 (Cobertura + .runsettings)
**Files touched:**
- `Dockerfile` (lines 81-128 of the diff) - swap CI from `dotnet test --logger junit /p:AltCover=true ...` to `dotnet test ... /p:CollectCoverage=true /p:CoverletOutputFormat=cobertura /p:CoverletOutput="./coverage.cobertura.xml" /p:Exclude="[*]*.Migrations.*" /p:ExcludeByAttribute="ExcludeFromCodeCoverage"`. Also drops the `dotnet add package altcover` step. **Note:** this PR also restructures the `build` stage â€” it now COPYs both `.csproj` files up front and runs two `dotnet restore`s, then runs `dotnet test` in `/src/RadarTests` rather than `/src`. That changes the Docker layer-caching profile of the build, not just the coverage tool.
- `Dockerfile` (~line 53 in old / 137 in new of diff) - publish stage now copies `coverage.cobertura.xml ./coverage.xml` instead of `coverage.xml .` â€” i.e. the file is *renamed* on the way out so downstream consumers that look for `coverage.xml` still find one.
- `.orbit/coverage.groovy:25-26` - replace OpenCover XPath (`coverage.Summary['@visitedSequencePoints']`) with Cobertura attribute reads (`coverage.'@lines-covered'`, `coverage.'@branches-covered'`, `lines-valid`, `branches-valid`). Adds a `println "DEBUG: Backend calculated Covered: ..."` line that will fire on every CI build.
- `.orbit/standard.groovy:40` - flips uploader flag from `-xml=nunit` to `-xml=cobertura`.
- `.runsettings` (new, 29 lines) - VS-side data-collector config: include `.*RadarBackend\.dll$`, exclude `.*RadarTests\.dll$` and `.*\\Migrations\\.*`. Note the Windows `\\` path separators â€” irrelevant on CI since `.runsettings` is consumed by VS, but only matches Windows-formatted paths.
- `fccsettings.json` (new, 7 lines) - enables Fine Code Coverage in VS using MS Code Coverage and `thresholdForMainProgressBar: 0`.
- `RadarBackend.csproj` (lines 145-163) - cosmetic only: collapses two `<Target>...</Target>` MSBuild blocks onto single lines.
- `RadarTests.csproj` - drops the `altcover` package, adds `coverlet.msbuild 6.0.2` and `<IncludeTestAssembly>false</IncludeTestAssembly>`. Also still references `coverlet.collector` â€” the two packages target different runners (`coverlet.collector` for the VS data-collector path / `dotnet test --collect`; `coverlet.msbuild` for `/p:CollectCoverage=true`), so both are needed.
- `.gitignore:9` - adds `*.cobertura.xml`.

**In plain English:** flips RadarBackend CI from AltCover/OpenCover to coverlet/Cobertura, restructures the Docker build to do the restore step earlier, and adds matching VS-side configuration (`.runsettings` + Fine Code Coverage config) so developers get the same *filters* locally (instrumentation is still different).

### PR #863 [radar-backend]: coverage rework v1 â€” possibly superseded by #889
**Files touched:** Nearly identical file list to PR #889 (same Dockerfile, same `.runsettings`, same `RadarTests.csproj` etc.). The one meaningful behavioral delta is `.orbit/coverage.groovy:28`: PR #863's `getCoverage` returns `[covered: covered, total: total]` (a Map), while PR #889's returns `(covered / total * 100).round(2)` (a Float).

**Status (unresolved):** the writeup cannot tell from diffs alone which one shipped in 4.19.0. If PR #889 wins, downstream code that does arithmetic on the return value (e.g. `.round(2)`) works. If PR #863 wins, downstream arithmetic breaks because the return is a Map. **This is a hard blocker** â€” verify against `git log` on `radar-backend/main` for `.orbit/coverage.groovy` before any further analysis. Step 3 in QA's plan below resolves this.

### PR #11 [radar-uploader]: Cobertura parser + per-format refactor
**Files touched:**
- `radar-uploader.go:40` (diff offset) - `mincov` flag type changes from `String` to `Int`. **Semantic widening:** the old code only enforced `mincov` for the `nunit`/`opencover` branch (clover branch ignored it because clover had no `totalcov` computation); the new dispatch enforces `mincov` for all three formats uniformly. Any clover caller that was relying on mincov being silently ignored will now start to fail builds.
- `src/coverage/coverage.go` - `Reporter` signature: `mincov string` -> `mincov int`; `FunctionCoverage`/`DecisionCoverage` struct fields go from `int` to `float64` (this is a wire-level schema change visible to the Radar API). The old `if (xml == "clover" || xml == "nunit")` dispatch is replaced by a call to `coverage_parsers.Coverage(xml, file, mincov)`.
- `src/parser/parser.go` - **deleted** (273 lines, the old combined parser).
- `src/parsers/coverage_parsers/coverage.go` (new, 55 lines) - new dispatch with cases `clover`, `cobertura`, `opencover`, `nunit`, plus `default`. **Bug:** `case "opencover":` has an empty body. In Go, cases do NOT fall through by default, so `format="opencover"` matches the case, `report` stays `nil`, and `report.Parse()` at diff line 544 will panic with a nil pointer dereference. The new `opencover_test.go` calls with `"nunit"` so the bug is not caught by tests. Either change to `case "opencover", "nunit":` on a single line, or duplicate the body.
- `src/parsers/coverage_parsers/cobertura.go` (new, 51 lines) - new `CoberturaReport` struct + `Parse()`. Method-coverage is computed by walking `packages>package > classes>class > methods>method` (file lines ~23-32) and counting any method with `LineRate > 0` as "covered". `totalCoverage` (file line ~49) is computed as `(CoveredDecisions + coveredFunctions + CoveredLines) / (Decisions + totalFunctions + Lines) * 100`.
- `src/parsers/coverage_parsers/clover.go` (new, 40 lines) - clover parser extracted unchanged.
- `src/parsers/coverage_parsers/opencover.go` (new, 38 lines) - opencover parser extracted; uses `Summary.numMethods` / `visitedMethods` attributes (not a per-method visited walk).
- `src/parsers/test_parsers/test.go` (new, 133 lines) - test-results parser moved out of `parser/` into its own package; logic appears unchanged.
- `src/test/test.go` - imports updated from `radar-uploader/src/parser` to `radar-uploader/src/parsers/test_parsers`.
- `test/parsers/coverage/*/...` - new per-format test directories with XML fixtures and `*_test.go` files (clover, cobertura, opencover, plus a top-level `coverage_test.go`). **Cosmetic bug:** all three `*_test.go` files declare `package clover_test` (copy-paste); cobertura and opencover should declare their own package names. Compiles fine (different directories) but is misleading.
- `test/parsers/coverage/coverage_test.go` (`TestParserFailureError`) hard-codes the expected error string `"Failed to parse XML file EOF."`. Depends on Go's `encoding/xml` returning exactly `io.EOF` on a Go source file; fragile across Go versions.
- Old `test/assets/*.xml` and `test/parser_test.go` deleted.
- `.orbit/Jenkinsfile:41` - `go test -v ./test` becomes `go test -v ./test/...` so the nested test packages run.
- `.gitignore` - adds `.DS_Store` and `/radar-uploader` (compiled binary).

**In plain English:** rewrites `radar-uploader`'s coverage subsystem to support Cobertura natively, refactors the single parser file into a strategy-per-format layout, and uniformly enforces the `mincov` threshold across all formats. The `mincov` flag becomes an integer. Three new format test suites land; an `opencover` dispatch bug ships unnoticed.

## What LLM (me) thinks - assessment
**Verdict: minor gaps + one functional bug (the opencover dispatch).**

- **Opencover dispatch is broken** (`radar-uploader-11.diff` `src/parsers/coverage_parsers/coverage.go` diff lines 533-540). The new switch has `case "opencover":` with an empty body followed by `case "nunit":` with the parsing logic. Go cases do not fall through by default, so `-xml=opencover` matches the first case, does nothing, and falls out leaving `report` as `nil`. `report.Parse()` at diff line 544 then nil-panics. The test `TestOpenCoverCoverage` (`opencover_test.go` line 1208 in the diff) calls with `"nunit"`, masking the bug. Real call sites that pass `opencover` will crash. Fix: combine into `case "opencover", "nunit":` on one line, OR duplicate the parsing block.
- **Coverage groovy uses different math than the uploader** (`radar-backend-889.diff` `.orbit/coverage.groovy:25-26`): the Jenkins step computes `(lines-covered + branches-covered) / (lines-valid + branches-valid) * 100`. The uploader's Cobertura parser (`cobertura.go` file line ~49) computes `totalCoverage = (CoveredDecisions + coveredFunctions + CoveredLines) / (Decisions + totalFunctions + Lines) * 100` â€” a *third* term (function count via `<method>` elements with `line-rate > 0`). The uploader's `totalCoverage` is used only for the `mincov` threshold check (never stored back) while the groovy value goes onto the Radar build record, so the two are likely serving different purposes â€” but it's unclear which value Radar considers canonical, and the ticket's promise of "consistent metrics" is weakened by having two formulae in the same pipeline. Worth asking the dev rather than asserting either is wrong.
- **`CoberturaReport.Functions.LineRate > 0` is a coarse "method covered" proxy** (`cobertura.go` file lines ~30-32). Coverlet emits per-method `line-rate` as a ratio; any method with at least one covered line counts as 100% covered for this metric. A method with 1/100 lines hit reads as "covered." The new `OpencoverReport` parser (`opencover.go`) does not do better â€” it just reads `Summary.numMethods` / `visitedMethods` from the rolled-up attributes â€” but the underlying OpenCover data model has a true per-method visited/unvisited bit, so the data was at least available before. The new pipeline cannot reproduce that semantic without a more careful walk.
- **PR #889 vs PR #863** â€” both touch the same files in the same area; only the `getCoverage` return type differs (Float vs Map). If #889 is the kept implementation (Float), downstream `.round(2)` arithmetic works. If #863 is the kept implementation (Map), downstream arithmetic fails on type mismatch. Must verify on `main`.
- **Numeric drift is unbounded by this ticket.** Switching from AltCover/OpenCover to Coverlet/Cobertura instruments differently â€” even with the same filter set, the percentage can shift by several points. The ticket doesn't state a tolerance. Without a captured pre-merge baseline, "parity" is unverifiable historically.
- **Test coverage for the new Cobertura parser is thin** (`cobertura_test.go`): two tests â€” happy path + threshold failure. No edge for "method with 1 line covered out of 100 counts as covered" or for the totalCoverage formula vs the groovy-side formula. No test asserts that `<method>`-walk consistency is preserved when an `<unprintable-character>` or unusual nesting appears.

## Cross-check (security / errors / tests / edges)
- **Security:** `RadarBackend.csproj:153` still hardcodes `JWT_SECRET=wQ+nEXBri8jZWWHN2Bk0U/3MI8H0N3WWLK88ez5aDLQ=` as a literal in MSBuild's `EnvironmentVariables` attribute. This is pre-existing, not introduced here â€” the diff just collapses the surrounding XML block onto one line. Flag to the dev only because the diff touches the line; it should be a Vault lookup.
- **Error handling:**
  - `src/coverage/coverage.go` diff lines 104-106 wraps the parser error and calls `error.Exit`, which kills the process with non-zero exit. Net result: an insufficient-coverage build aborts the uploader before the POST, so **Radar never sees the failed build's coverage number** â€” exactly the data point you'd want to track. Behavior is preserved from before but worth noting.
  - `coverage.go` diff line 542 returns `"Unsupported format: %s"` â€” same semantics as the old `error.Exit("Unsupported xml value", xml)` but surfaced through the new dispatch.
  - `cobertura.go` returns explicit errors for `"Found 0 decisions"` (file line ~30) and `"Found 0 functions"` (file line ~46), but the `Lines` divisor on file line ~49 is unguarded. A degenerate report with zero lines, zero branches, and zero functions would div-by-zero â€” unlikely but possible.
  - **Regression risk:** the `"Found 0 decisions"` early-return aborts the whole upload if the project has zero branchable code. AltCover/OpenCover did not abort in that case. Pure-data assemblies or trivial codebases will fail under the new pipeline.
- **Tests:**
  - 4 new test packages in radar-uploader (`clover`, `cobertura`, `opencover`, top-level `coverage_test`). Happy + threshold-failure per format.
  - The Groovy `getCoverage` change has zero tests â€” no `.orbit/coverage_test.groovy` exists. The Jenkins-side formula switch is shipped untested.
  - All three new `*_test.go` files declare `package clover_test` (copy-paste leftover).
  - `TestParserFailureError`'s exact-string assertion (`"Failed to parse XML file EOF."`) is fragile vs Go-stdlib evolution.
  - No new C# unit tests â€” reasonable, since no RadarBackend production code logic changed.
- **Edge cases:**
  - **Cross-repo consistency:** `.orbit/standard.groovy:40` sends `-xml=cobertura`; the uploader's switch accepts it. The legacy `nunit` -> OpenCover alias is preserved for old callers.
  - **`debug println` ships:** `coverage.groovy:27` prints `DEBUG: Backend calculated Covered:` on every build. Should be removed or downgraded to `echo` before release.
  - **Cobertura file path:** Dockerfile (~line 137 of diff) renames `coverage.cobertura.xml` to `coverage.xml` so old consumers that look for `coverage.xml` keep working.
  - **`.runsettings` ModulePath regex:** `.*RadarBackend\.dll$` would match `RadarBackend.Worker.dll` if such an assembly were added â€” currently safe because of the explicit `RadarTests.dll` exclude.
  - **Filter syntax mismatch:** Dockerfile uses `/p:Exclude="[*]*.Migrations.*"` (assembly-namespace pattern); `.runsettings` uses `<Source>.*\\Migrations\\.*</Source>` (Windows-path regex). The two target the same intent through different mechanisms â€” that's fine because `.runsettings` only runs in VS â€” but the "same filters" framing is approximate.
  - **Rollback coupling:** reverting either repo without the other breaks the build. Old uploader cannot parse cobertura; new uploader expects integer mincov. Flag for ops.

## Questions for the dev
- **Which PR shipped in 4.19.0 â€” #889 (returns Float) or #863 (returns Map)?** The `getCoverage` return types are incompatible. Hard blocker.
- **The new `switch` in `src/parsers/coverage_parsers/coverage.go` has `case "opencover":` with no body.** Go cases do not fall through by default â€” was this intentional? The `TestOpenCoverCoverage` test passes `-xml=nunit` so the bug is hidden. Any real caller passing `opencover` will nil-panic.
- **`.orbit/coverage.groovy` divides `(lines-covered + branches-covered)` by `(lines-valid + branches-valid)`; the uploader's `cobertura.go` includes a third "functions" term.** Are the two consumers intentionally reporting different numbers, or is one of them stale? Which is canonical for Radar's build record?
- **`cobertura.go` counts a function as "covered" if its `line-rate > 0`.** Coverlet emits fractional `line-rate`; should a method with 1/100 lines covered count as fully covered? OpenCover's data model had a true visited/unvisited bit.
- **Three test files (`clover_test.go`, `cobertura_test.go`, `opencover_test.go`) all declare `package clover_test`.** Intentional, or copy-paste oversight?
- **Other repos call `./radar-uploader coverage -mincov=...`.** Did you sweep them to confirm none send a non-integer or empty value now that the flag type changed from string to int?
- **Was the `mincov` semantic widening (now enforced on clover too) intentional?** Old code skipped clover; new code enforces uniformly. Any clover caller relying on the skip will now start failing builds.
- **Does any consumer outside this PR distinguish report format by filename** (e.g., a tool that auto-detects clover vs cobertura by extension)? The Dockerfile renames `coverage.cobertura.xml -> coverage.xml`.
- **`/p:VSTestUseMSBuildOutput=false`** â€” added because of a specific symptom (duplicate logging?) or recipe copy-paste?
- **Is the `println "DEBUG: Backend calculated Covered: ..."` in `coverage.groovy` left over from local debugging,** or intentional for the release?
- **Numeric tolerance:** what coverage-number drift between AltCover-era and Coverlet-era builds counts as a regression vs as expected tooling difference?

## What QA should test - concrete plan
1. **Trigger the radar-backend standard build on QA Jenkins** (`jenkins-qa.orbit.corp.entsec.com`). In the console, confirm: `dotnet test ... /p:CoverletOutputFormat=cobertura` runs (not `altcover`); a file named `coverage.cobertura.xml` is produced under `/src/RadarTests/`; and the publish stage shows `COPY --from=build /src/RadarTests/coverage.cobertura.xml ./coverage.xml`.
2. **Confirm uploader exit code 0 and float coverage values.** In the same console, locate the `./radar-uploader coverage -xml=cobertura ...` invocation. Confirm exit 0 and that the upload-to-Radar POST contains `FunctionCoverage` and `DecisionCoverage` as floats (e.g. `66.67`) rather than ints â€” proves the intâ†’float64 schema change took effect on the wire.
3. **Resolve PR #889 vs #863 first.** On github.trellix.com run `pwsh .claude/skills/pr-context/scripts/pr.ps1 radar-backend 889` and `... 863`. Capture merged_at and target branch. Then `git -C repos/radar-backend log --oneline -5 .orbit/coverage.groovy` to confirm which `getCoverage` return type is on `main` HEAD. Block remaining steps until resolved.
4. **Verify the Groovy-side formula** by capturing `DEBUG: Backend calculated Covered:` (added in `.orbit/coverage.groovy:27`) from the Jenkins console. Independently compute `(lines-covered + branches-covered) / (lines-valid + branches-valid) * 100` from the raw `coverage.xml` artifact and confirm match.
5. **Compare Groovy vs uploader totals.** Compute the uploader formula `(lines-covered + branches-covered + coveredFunctions) / (lines-valid + branches-valid + totalFunctions) * 100` from the same `coverage.xml`. Flag the delta in the QA report; ask the dev which is canonical.
6. **Visual Studio numeric parity (the entire promise of the ticket).** On a VS Windows machine with Fine Code Coverage installed: open RadarBackend.sln, Test > Configure Run Settings â†’ confirm `.runsettings` auto-selected, Run All. Capture the total coverage percent. Pull the same commit's CI build, capture its reported number. Expect difference within ~1-5% (note that VS uses MS Code Coverage and CI uses Coverlet â€” instrumentation differs; the writeup's "consistent" framing is filter-set parity, not instrumentation parity). Document the delta.
7. **`.runsettings` filter correctness.** In the VS coverage report, confirm `RadarTests.dll` and `RadarBackend/Migrations/*` are NOT in the report.
8. **`[ExcludeFromCodeCoverage]` honored.** Pull `coverage.xml` from CI build artifacts. `Grep -r "[ExcludeFromCodeCoverage]" repos/radar-backend/RadarBackend/` for an annotated method, then grep `coverage.xml` for that method's name â€” expected: not present.
9. **Coverage-number drift vs baseline.** Pull the last green Jenkins build before the merge and the first after; capture both reported total-coverage numbers. If drift > 5 percentage points, flag â€” exceeds "tooling parity" framing.
10. **Run new radar-uploader test packages.** `cd repos/radar-uploader && go test -v ./test/...` â€” confirm all 4 packages pass.
11. **Trigger opencover dispatch bug.** Run `./radar-uploader coverage -xml=opencover -file=test/parsers/coverage/opencover/opencover.xml -mincov=10 -env=qa -id=test -url=... -token=...` directly. Expected (if bug ships): nil-pointer panic. Confirms `case "opencover":` empty-body issue.
12. **Backward-compat sweep for `mincov`.** `Grep -r 'radar-uploader coverage' repos/` â€” for every hit, capture the `-mincov=` argument and confirm it's a bare integer. Any `-mincov=""` or `-mincov=50.0` or omitted-flag caller now breaks.
13. **Negative test â€” malformed Cobertura.** Feed `radar-uploader` a Cobertura XML with `branches-valid` deleted; confirm it exits with the `"Found 0 decisions"` message rather than crashing.
14. **JUnit test-results file path.** After the build, confirm `TestResults.xml` exists at the new path `/src/RadarTests/TestResults/TestResults.xml` (Dockerfile changed `--results-directory ./TestResults`). The test-result upload path is unchanged but the directory moved â€” verify the COPY at Dockerfile line 138 succeeds.
15. **Radar API consumer sanity.** Pull a post-merge Radar build record (via Radar API or UI) and confirm `FunctionCoverage` / `DecisionCoverage` are floats, not ints â€” confirms the wire-level schema change end-to-end.
16. **Compiled binary stays out of git.** After `go build` locally in radar-uploader, run `git status` â€” confirm `/radar-uploader` is untracked thanks to the new `.gitignore` entry.

**Jenkins jobs to consider:** `ArtifactoryUploadDownload` (qa-doc baseline; flagged as exercising radar-uploader changes per `plan.json`); `Radar Validation` (qa-doc baseline; exercises radar-backend API surface). No dedicated coverage-pipeline job is in the plan â€” propose a manual trigger of the radar-backend Jenkinsfile and a Windows VS smoke as steps 1-9 above.

## Questions for QA (you / Deepanshu)
- Is there an existing Jenkins job that asserts coverage numbers against an expected baseline (e.g. fails if total drops > X%)? If not, the formula change in `.orbit/coverage.groovy` could silently shift the reported number with no alert.
- Do we have a captured pre-merge baseline coverage number for radar-backend? Without it, the "parity" check at step 9 above is unverifiable historically.
- Is there a documented procedure for opening RadarBackend.sln in Visual Studio and running tests with `.runsettings` selected? If not, this PR needs one â€” step 6 above is the only way to verify the central promise of the ticket.
- Is `Fine Code Coverage` an installed/approved VS extension on the standard QA Windows VM image, or do we install manually per machine? The `fccsettings.json` file only matters if FCC is installed.
- Is there a validation test that asserts the JSON payload `radar-uploader` POSTs to Radar parses cleanly when `FunctionCoverage` is `float64` instead of `int`? The schema change at `src/coverage/coverage.go` is a wire-level change.
- Does the radar-backend Jenkins job pull `radar-uploader` from a registry/folder that already contains the cobertura-capable build, or do we need to publish radar-uploader first? Deploy ordering matters because the legacy uploader cannot parse cobertura.
- Is there a separate validation suite that hits the Radar `/CodeCoverageResults` endpoint with crafted payloads? We could re-run it with the new float64 schema.
- When `radar-uploader` errors with `"Total coverage X% is less than the required minimum of Y%."`, does the Jenkins step return non-zero and fail the build, or log-and-continue? Need to confirm the surrounding `sh "./radar-uploader"` step behavior in `standard.groovy`.

## Learning notes for QA
The radar-backend repo lives at `repos/radar-backend/`. The `.orbit/` directory in each Orbit-onboarded repo contains the per-repo Groovy steps loaded by the standard pipeline-common pipeline â€” `coverage.groovy` defines two CPS-friendly functions (`runTests`, `getCoverage`) called by the Jenkinsfile's coverage stage, and `standard.groovy` defines the standard build including the upload step. The CI build runs inside the Dockerfile at the repo root: `dotnet test` is executed in the `build` stage and the resulting `coverage.cobertura.xml` is consumed in the `final` stage by `radar-uploader`. Visual Studio reads `.runsettings` (auto-detected when located next to the .sln) for its built-in MS Code Coverage data collector, and `fccsettings.json` for the Fine Code Coverage VS extension â€” both apply the same `RadarBackend.dll`-only + Migrations-excluded filter set the CI uses, but the *instrumentation engine* differs (VS = MS Code Coverage, CI = Coverlet). So numeric parity is an approximation, not a guarantee.

`pipeline-common` (`repos/pipeline-common/`) is the shared Groovy library. It loads each onboarded repo's `.orbit/coverage.groovy` and `.orbit/standard.groovy` and calls them from a common pipeline scaffold â€” `coverage.groovy` is called during the test stage, `standard.groovy` during build/publish. The `coverage.xml` produced inside the Dockerfile leaves the container via the standard Docker publish path (the `final` stage of the multi-stage build copies it into the image layer, then the Jenkins-side `dockerExtractArtifact` step pulls it out â€” confirm against the actual standard.groovy if precision is needed).

The radar-uploader is a small Go binary (`repos/radar-uploader/`) invoked from `.orbit/standard.groovy` in many repos to push test results and coverage to Radar (the central build-record store). It has two subcommands, `test` and `coverage`. The coverage subcommand parses an XML report (now: clover / cobertura / opencover / nunit-as-alias-for-opencover) and POSTs a `codeCoverageResultsData` JSON to a Radar `/CodeCoverageResults` endpoint via `request.Post`. The `BUILD_RECORD_ID` and `ORBIT_TOKEN` it uses come from environment variables injected by the standard pipeline (look at `standard.groovy` for the exact env block). A schema change in the Go struct (here, `int -> float64` for two coverage fields) is a wire-level change visible to RadarBackend's repository layer. The uploader runs late in the build pipeline (after `dotnet test`, before the build is marked green), so any uploader regression fails the build with a non-zero exit and stops promotion to the next milestone â€” meaning Radar will not receive the coverage record for builds that fail the mincov gate.

**Manual reproduction shortlist QA may need:**
- Sweep `Grep -r 'radar-uploader coverage' repos/` for backward-compat scan of `-mincov` callers.
- Open the produced `coverage.xml` and visually confirm `<class>` entries for `Migrations/*` are absent (the new `/p:Exclude="[*]*.Migrations.*"` syntax differs from the old AltCover regex).
- Locally run `dotnet test` on a dev box (not just in Docker) and confirm `coverage.cobertura.xml` is produced â€” proves the `.csproj` + `coverlet.msbuild` combination works outside the Docker build.
- Hex-dump (`Get-Content -Encoding Byte`) Dockerfile and RadarTests.csproj to confirm whether the leading `?` in the diff is a real UTF-8 BOM or a diff-render artifact; if real, confirm dotnet SDK 8.0 tolerates it.
- Manually trigger the radar-uploader Jenkinsfile on QA Jenkins so `go test -v ./test/...` runs in CI (not just locally), under the CI Go version, against the new directory layout.
- Diff `<method>` (Cobertura) vs `<Method>` (OpenCover) counts for the same commit â€” if the instrumented method set differs significantly, the "consistent" framing is wrong.

## Progress

_Last refreshed: 2026-06-09T12:40:49Z_

**Current state:**
- Jira status: **Done**
- Risk (deep-review): **med**
- Correctness verdict: draft has minor issues
- Completeness verdict: usable but gappy
- Outstanding Questions for dev: **11**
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
2. **Adversarial correctness reviewer** independently re-read the diffs and flagged 3 factual issues / 5 hallucinated citations / 4 weak verdicts / 7 missing concerns.
3. **Adversarial completeness reviewer** flagged 5 missing requirements / 5 weak PR summaries / 9 missing test steps / 9 missing dev-questions / 6 missing QA-questions.

Final verdicts:
- Correctness reviewer: draft has minor issues
- Completeness reviewer: usable but gappy

## Verification warnings
- **Open functional bug, high severity:** `src/parsers/coverage_parsers/coverage.go` (diff lines 533-540) has `case "opencover":` with an empty body in a Go `switch`. Go does NOT fall through by default. The `opencover` dispatch will nil-panic at runtime; the new tests do not catch it because they call with `"nunit"`. Confirmed by re-reading the diff. Must be fixed before release OR QA must confirm that no live caller anywhere in the org passes `-xml=opencover`.
- **Unresolved hard blocker:** which of PR #889 vs PR #863 actually shipped in 4.19.0 cannot be answered from diffs alone. The two return incompatible types from `getCoverage` (Float vs Map). Step 3 in the QA plan resolves this.




