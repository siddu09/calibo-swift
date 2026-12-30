---
name: data-transformation-e2e-tests
description: Plan, implement, run, resume or verify Calibo DPS transformation cases by DT ID, range, flow or next case. Resolve the Excel matrix, exact TestNG selection, QA wizard and report evidence.
---

# Run or extend a DPS transformation

Read [engineering](../automation-architect/SKILL.md) and [validation](../data-transformation-validation/SKILL.md). Use [coverage and flow recipes](coverage.md) for the next family and [wizard notes](wizard.md) for UI details. All commands use the repository root.

## Start with the user's intent

- “Run DT-025” means execute that configured case and verify it. “Implement and verify DT-105” includes missing scenario work. “Review” or “plan” starts no browser or remote job. A pasted result or a report link alone does not request a rerun.
- “Next case” in an implementation request means the first unblocked pilot in the roadmap. “Resume” means use the latest scoped results, preserve earlier passes and select only unfinished IDs. Recheck the matrix and current code before relying on a previous handoff.
- Default authorized execution to QA, Chromium headless, one thread and DuckDB on local Parquet. Honor explicit overrides. No external DB connection is assumed. Use existing ConfigManager keys. Do not ask for credentials in chat.
- Resolve facts in order from explicit instructions, the current workbook and config sheets, existing fixtures and equivalent verified cases, environment configuration and the live wizard. Document meaningful assumptions. Ask once per family only for a business rule, fixture or permission that cannot be recovered. Continue independent work.

## Read-only preflight

```sh
python3 .github/skills/data-transformation-e2e-tests/scripts/inspect_cases.py 22-27 --detail
python3 .github/skills/data-transformation-e2e-tests/scripts/inspect_cases.py DT-105
python3 .github/skills/data-transformation-e2e-tests/scripts/inspect_cases.py all
```

The helper uses Python 3 and openpyxl, reads the workbook without saving, and never executes Maven. If unavailable, inspect with Apache POI and follow the same checks. No Python dependency is required for the Java test. A comma list, single ID or inclusive range is accepted. Missing IDs fail rather than silently shrinking the selection. Use only IDs present in the workbook.

- **CANDIDATE** means the known S3 route, source files and config references passed static checks. Check actual UI support, source parity and business expectations before execution.
- **PARTIAL** means the existing flow can run with a known config gap. For a regression request, identify exactly which setting is uncovered. For full coverage, supply and verify the missing behavior first. Never count a partial run as proof of omitted settings.
- **REVIEW** means an unsupported flow, manual tag, missing source, missing key or config issue. Inspect the reason and the roadmap. An explicit selection containing a REVIEW case exits 2 without a command. Split mixed batches, run the eligible subset when authorized, and account for every excluded ID. Invalid input exits 1. The all-row inventory is read-only even when some rows need review.

## Run manager first

Use `src/test/resources/testdata/files/DPS/runManager/DPSDataTransformationMatrix.xlsx`. Read `Data_Transformation_Workflow` by the first token of `Test Case Name`, never row number or S.NO. Match secondary sheets by the **entire** test case name. Inspect every setting including tags, schema constraints, partitions, notifications and promotion. An empty optional-sheet result can mask a misspelled key. Check sheet presence and content directly.

| Input | How to use it |
|---|---|
| DPS Flow, Data Lake, Data Transformation | Compare to the actual route guard and node names. Only S3 → Databricks → S3 is currently enabled. The Java test can create shared prerequisites before skipping unsupported flows. |
| Source Format, Source Files, Source File Name | For S3 use the configured parent folder, exact case-sensitive file names separated by semicolons, and matching local fixtures. Resolve every base path. Never substitute a CSV for a Delta snapshot. |
| Join_Config | Left and right file stems, type, operator and keys. Advanced mode currently re-enters the unchanged generated join. |
| Union_Config | Partition/File 1 and 2 in order. Verify matching schemas and UNION distinct semantics. |
| Aggregation_Config | One row per function with the same File and Group By. Confirm the offered column type. Operation names such as Mean can route through config alone. |
| Custom_Column_Config | One row per column. Match Column Name, Type, Value, Expected UI Property to the workflow mode. Explicit Disable means turn off the toggle. |
| Target Format, Operation Type, Unique Key Column | For Merge, select each semicolon-separated output key. Check uniqueness and null handling against the source. Never infer a business key from a similarly named field alone. |
| Partition_Config | One configured strategy per output. Use the exact output name or zero-based position. Verify Yearly against the observed folder. |

For new scenarios, save and reopen the run manager before starting QA. Compare unaffected cells against the starting version. Do not silently translate Delta sources into Parquet. No Delta creation script is required for DT-022–027.

## Execute and verify

Check `mvn -version` against the JDK required by pom.xml and the installed Playwright browser. Check existing processes and logs before resuming. Use the exact command printed by the helper. For example:

```sh
mvn test -DsuiteXmlFile=testng-dps-transformation.xml -Ddps.testCases=DT-022,DT-027 -Denv=qa -Dheadless=true -DthreadCount=1
```

Use `-o` only when dependencies are cached. The plural property takes comma-separated exact uppercase IDs, **not ranges**. The singular `dps.testCase` matches substrings. Group and substring filters apply before exact selection. Do not combine them by default. Limit parallelism to a proven isolated batch, initially at most three threads. Keep one Maven process. Capture the exit status and separate attempt logs. A broad group includes unimplemented rows.

Confirm the actual `Running DPS transformation matrix case` entries, not the initial 128-row provider listing. Track setup, wizard, publish, pipeline, target comparison, workbook write and cleanup separately. Wait for terminal status. Verify the case-level criteria in the validation skill. A stopped run, login error, skip or zero-test build never counts as a pass. Preserve unrelated output and report retries separately.

For a requested Allure report use one run-specific results directory or filter by exact IDs, run timestamps, UUIDs and linked attachments. Verify the resulting summary against TestNG. Label final-attempt reports explicitly. Keep raw reports local and review attachments for sensitive data before sharing.

## Mandatory locator rule for every UI test

- Audit every new and reused locator on the execution path before push. For each required element, use the owning page object's `new ResilientLocator(page, "descriptive name")` with at least two independent strategies and finish with `.resolve()`. Supply three meaningful strategies where the DOM supports them. Fix single-strategy locators even when they predate the test.
- Prefer stable attributes, exact accessible roles and names, scoped labels and structural XPath. A selector repeated in another syntax or a combined selector in one strategy does not count as a fallback. Scope duplicate controls to their active dialog or menu. Keep selectors out of tests, flows and building blocks.
- For optional presence checks and collections that can be empty, use nonthrowing alternatives in the page object. Resolve required actions before clicking. Reuse the captured locator when waiting for it to disappear. Verify primary and fallback behavior, then run the relevant tests.
