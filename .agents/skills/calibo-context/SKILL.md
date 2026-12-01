---
name: calibo-context
description: Build and refresh reusable repository context for Calibo Swift PRO UI test creation and changes.
---

# Calibo test context

Read this file on every Calibo test creation request, including when invoked by calibo-create-test. This is the shared source of conventions; verify implementation details against current source instead of relying on conversation memory. Repository: `/Users/sid/Documents/calibo-swift` (use the current checkout if moved). Read applicable AGENTS.md instructions first.

## Source map

Paths below are relative to the repository root. Inspect the relevant implementations and their callers before editing:

- Tests: `src/test/java/tests/ui/PRO/DefineTest.java`, `ProductTest.java`, `PortfolioTest.java`; base setup: `src/test/java/tests/base/BaseUITest.java`.
- Define orchestration: `src/main/java/UI/PRO/Features/Define/Flows/DefineFlows.java`.
- Define actions: `src/main/java/UI/PRO/Features/Define/BuildingBlocks/DefineBuildingBlock.java`.
- Define assertions: `src/main/java/UI/PRO/Features/Define/Validations/DefineValidation.java`.
- Locators: `src/main/java/pages/PRO/Features/Define/`, related Product and Feature page classes under `pages/PRO`.
- Product reuse: `src/main/java/UI/PRO/Product/Flows/ProductFlows.java`, `BuildingBlocks/ProductBuildingBlock.java`; trace `ProductTest.createPrivateProductWithMandatoryFields` to its reusable helpers. Do not call a TestNG test as a helper.
- Data model: `src/main/java/UI/PRO/datahelper/DefineData.java`; loader: `src/main/java/testdatamanager/pro/DefineTestData.java`.
- Environment data: `src/test/resources/testdata/files/Pro/define.json` (QA), `define_UAT.json` (UAT).
- Execution tracking: `src/main/java/testdatamanager/pro/ProExecutionData.java`, `ProExecutionResultWriter.java`; follow the existing Excel writer and scenario sheet mapping.
- Resilient locator implementation: `src/main/java/selfhealingHandler/ResilientLocator.java`.
- Runner: `pom.xml`, `testng-ui.xml`; environment configuration: `src/test/resources/config/envConfig/ui/qa.properties`, `uat.properties`. Inspect property names without exposing secret values.

## Working rules

Reuse existing actions, navigation, locators, data loaders, assertions, unique-name generation and result writers. Add methods only for genuinely new steps. Do not change existing method/function behavior for a new scenario; compose existing helpers in separate methods. If a shared method cannot support a required step without modification, explain the concrete gap and ask a focused question.

Select the category from the current request; do not infer it from the attached editor file. Keep tests thin, orchestration in the category Flows, actions in its BuildingBlock, assertions in its validation layer, and all locators in the respective page classes. Define uses DefineFlows/DefineBuildingBlock; Feature uses FeatureFlows/FeatureBuildingBlock. Reuse Product/Portfolio helpers for actual prerequisites; remove unused imports and references only in touched code. Keep needed dependencies.

Keep inputs, validation text and expected messages in both category JSON files by default. Define uses define.json and define_UAT.json; new Feature scenarios require feature.json and feature_UAT.json. Mirror schema additions in QA and UAT, preserving environment-specific values. Runtime-created resource names belong to the active environment only: never copy a QA resource name into UAT or vice versa. Persist only the intended scenario keys using existing utilities, preserving unrelated data.

Use existing locators wherever suitable. For new locators and existing locators actually used/touched by the new flow, provide more than four meaningful resilient candidates (at least five), following ResilientLocator's supported API. Prefer stable IDs, test attributes, semantic roles with stable scope, labels and structural relationships over mutable visible text, generated classes, position or guessed selectors. Inspect the DOM to establish real alternatives; do not fabricate fallbacks just to meet the count. Keep all candidates in the page class and scope them so fallback resolution cannot select an unrelated control. If the DOM cannot support five reliable candidates, report the limitation and request guidance rather than adding unreliable selectors.

Create fresh scenario data per execution using existing generators, except explicitly reusable prerequisites such as the configured feature. Record the actual entity ID (feature ID for Feature tests, story ID for story tests) and results through ProExecutionData and the existing Excel writer; do not build a second workbook mechanism.

## Build context before implementation

Produce a compact reuse map: requested step → existing method/page/data key → missing behavior. Check whether the requested test already exists. `CreateNewUserStoryWithMandatoryFields` already exists in the inspected checkout; recheck before treating it as new. Identify environment selection, headed browser setting, test selection and retry behavior from actual code before proposing a run command. Read only relevant source and references. Report unknowns without guessing. Refresh this file only for verified durable conventions, never credentials or transient run results.

## Feature category routing

For Feature work, read `../calibo-create-test/references/create-feature.md` only when that scenario applies. Existing source anchors:

- `src/main/java/UI/PRO/Features/Feature/Flows/FeatureFlows.java`.
- `src/main/java/UI/PRO/Features/Feature/BuildingBlocks/FeatureBuildingBlock.java`.
- `src/main/java/UI/PRO/Features/Feature/Validations/FeatureValidation.java`.
- `src/main/java/pages/PRO/Features/Feature/` and `src/main/java/UI/PRO/datahelper/FeatureData.java` (distinct from utils.FeatureData).
- `ProTestData.getFeature` currently supplies existing feature data; inspect its loading and serialization before adding a category loader.
- Reuse existing `src/test/resources/testdata/files/Pro/feature.json` for QA and use `feature_UAT.json` in the same directory for UAT. Preserve unrelated scenarios and existing consumers; do not create capitalized Feature JSON variants.

Feature test names and steps are supplied per request. Do not apply Define's Jira login, reusable-feature lifecycle, story ID output or Others-tab fields to Feature tests unless explicitly requested. Reuse existing Feature layers rather than creating parallel packages. New category tests belong in FeatureTest; an attached DefineTest.java does not change this. Preserve existing method bodies: if an existing locator method needs new candidates, add a separate page locator method and use it from the new flow rather than changing behavior for existing callers.

## Feature test method pattern

Follow the thin, sequential method style in DefineTest: @Step, @Test with PRO_REGRESSION and PRO_FEATURE, a public void method named for the requested case, start logging, the FeatureFlows scenario call, ProExecutionResultWriter.write, the FeatureFlows cleanup call, and completion logging. Keep navigation, validations and deletion internals out of the test body. Load scenario data through FeatureTestData. Do not put a try/catch/finally cleanup implementation in each Feature test method; follow the requested straight-line style. A failed flow or writer stops the method before cleanup, so report any resources left behind instead of claiming they were deleted.

For Feature cases that create a product and feature, complete the scenario and assertions first, persist and verify post-execution data second, then delete the created feature and verify deletion, then delete the created product and verify deletion. Cleanup must use the same executionData instance and only resources created by the current case. Keep execution records after cleanup and retain the existing portfolio. Completion logging comes after both deletions succeed. Future names and steps vary; this ordering and structure remain the default for Feature creation tests.

ResilientLocator.resolve() returns candidate.first(). For collection assertions, resolve a unique container first, then obtain its child collection with a page-object method; do not resolve a collection directly and expect all matches. Multi-select assertions must target the value label, excluding remove-icon text.

## Feature phase locator stability

Locate a phase by its exact heading inside the Feature sheet (`#menu`) and its enclosing `card` element. Keep identity independent of selection: `np-card` and `default-card` can change or disappear after a click, and restricted-phase forms may omit `project-type-section`. Use selection classes only in assertions, not in the locator used to find the card. Verify the same locator before and after selection, including a product that exposes only one phase. Enumerate phase headings from the resolved sheet container so collection assertions include selected and unselected cards. Preserve assertion failures as failures; do not weaken expected phases to compensate for a locator problem.
