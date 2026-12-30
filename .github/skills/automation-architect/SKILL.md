---
name: automation-architect
description: Extend Calibo DPS transformation automation in Java, Playwright and TestNG. Use for matrix-driven scenarios, wizard steps, target readers, code reviews and QA handoffs.
---

# Transformation engineering rules

Read [the execution skill](../data-transformation-e2e-tests/SKILL.md) for case selection and [validation](../data-transformation-validation/SKILL.md) for pass criteria. Scope work to DPS transformations. Preserve uncommitted changes. Do not edit crawler, ingestion tests, ingestion fixtures or the shared ingestion implementations for a transformation task.

## Decide how much to change

1. Trace the nearest **passing** case from the workbook through the factory, reader, flow, helper, SQL builder, comparator and writer. Compare all matrix settings, including disabled toggles. Identify what is already supported and what is missing.
2. Use a configuration-only change where the flow and every requested feature already exist. Preserve unrelated sheets, header names, styles and row order. Confirm the saved workbook is the one the Java provider reads. Never modify it while Maven is running. Keep original fixtures and S3 objects intact. Attach the precise source version used.
3. For a new operation, implement the smallest reusable wizard step and matching independent calculation. For a new route, implement source selection, job configuration, target retrieval, validation and result persistence before enabling routing. Update the preflight with the same eligibility rules. Never just remove the skip guard or map a new route to S3.
4. For a supported scenario, run the scoped selection, verify the output and examine cleanup. For a new family, prove one representative case before scaling. Preserve a passing baseline case when shared logic changes.

## Ownership

| Responsibility | Existing location or pattern |
|---|---|
| Selection and factory | `src/test/java/tests/dataProviders/DPS/DPSDataTransformationMatrixDataProvider.java`, `src/test/java/tests/ui/DPS/DPStransformationMatrixTest.java` |
| Matrix to scenario | `DPSDataTransformationMatrixReader`, `DtConfigSheetReader`, `UI/DPS/dataHelper/DataTransformationData`, `PartitionConfig` |
| Scenario sequence | `UI/DPS/Flows/DataTransformationFlows`. Keep TestNG orchestration and browser lifecycle in the test. |
| Canvas, S3 validation | `UI/DPS/BuildingBlocks/DataTransformationBuildingBlocks`. Reuse existing feature, product, portfolio and pipeline operations. |
| Job and target configuration | `UI/DPS/helpers/DataPipeline/DataTransformationNodeConfiguration/{DatabricksTransformationHelper,DatabricksNodeConfigurationHelper}` |
| Selectors | `pages/DPS/DataPipeline/DataTransformationNodeConfiguration/DatabricksTransformationJobPage` or the owning DT page |
| Expected results | `UI/DPS/utils/{DataTransformationSourceResolver,DuckDBUtil,TransformationSqlBuilder,DataTransformationValidationUtil}` |
| Result | `testdatamanager/dps/DpsTransformationExecutionWriter` after assertions and before cleanup |

Paths without a source root are under `src/main/java`. The similarly named `DataIntegrationNodeConfiguration` classes belong to ingestion. Reuse existing public operations without changing their behavior. Keep new capabilities in the DT classes. No new framework, database service, duplicated helper or per-ID Java switch. Store business choices in the matrix. Read environment properties through ConfigManager and keep secrets out of code, reports and prompts.

## UI and execution rules

- Inspect the live editable wizard when a new control is needed. Published nodes are read-only. Use `ResilientLocator` and independent strategies where available, preferring stable attributes, accessible roles, scoped labels and structural relationships. Use plain locators for nonthrowing visibility/count probes. Keep selectors in page objects and actions in helpers.
- Scope repeated controls to the active row or visible menu. Escape dynamic selector literals. Verify the selected state, added row or generated query before advancing. Use bounded condition waits, with context in failures. Remove temporary probes and console dumps.
- Reuse suite login/logout, per-thread browser isolation and shared prerequisites. Do not add a new tenant, use production, promote to UAT or send real notifications as a side effect of QA. Use authorized QA destinations for workflow tests. Preserve failed-run evidence and name leftover resources. Do not delete someone else's resources.
- Never run concurrent Maven builds against one checkout. Use TestNG instance parallelism only for isolated targets. A retry is appropriate after a diagnosed fix or a transient outage has cleared. Limit a case to two attempts per task before reporting the step and evidence. Never change expectations, skip assertions or hide first failures to obtain green results.

## Handoff

Report case IDs, route, environment, command, reused and changed components, evidence, limitations and leftovers. Keep a current coverage record in [the roadmap](../data-transformation-e2e-tests/coverage.md) after verified changes. Keep output workbooks, temporary scripts, lock files, local settings and report artifacts out of the PR. Review `git status --short` and `git diff --check`. Never commit or push without a request.

## Mandatory locator rule for every UI test

- Audit every new and reused locator on the execution path before push. For each required element, use the owning page object's `new ResilientLocator(page, "descriptive name")` with at least two independent strategies and finish with `.resolve()`. Supply three meaningful strategies where the DOM supports them. Fix single-strategy locators even when they predate the test.
- Prefer stable attributes, exact accessible roles and names, scoped labels and structural XPath. A selector repeated in another syntax or a combined selector in one strategy does not count as a fallback. Scope duplicate controls to their active dialog or menu. Keep selectors out of tests, flows and building blocks.
- For optional presence checks and collections that can be empty, use nonthrowing alternatives in the page object. Resolve required actions before clicking. Reuse the captured locator when waiting for it to disappear. Verify primary and fallback behavior, then run the relevant tests.
