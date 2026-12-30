---
name: data-transformation-validation
description: Compute independent expected DPS results, check DuckDB and Playwright output, diagnose row and partition mismatches and verify per-case TestNG and workbook evidence.
---

# Prove the transformation result

Use [execution](../data-transformation-e2e-tests/SKILL.md) for selection and [engineering](../automation-architect/SKILL.md) for ownership. Distinguish a successful job from a verified output. Separate current checks from new acceptance requirements.

## Current S3 path

1. Resolve the source files named by the matrix through `DataTransformationSourceResolver` under `src/test/resources/testdata/files/DPS/DataTransformation/parquetTestData`. Check that they represent the same immutable data as the remote inputs. If provenance is unknown, report it.
2. `DataTransformationValidationUtil.computeExpected` uses `DuckDBUtil` for Parquet. One embedded connection per scenario creates local views. `TransformationSqlBuilder` builds independent SQL from matrix rules and the input schema. Read generated aliases for naming only. Never use the application's query or actual values as the sole expected calculation.
3. Parquet validation uses DuckDB directly. CSV scenarios use the Java calculator with independent fixtures in `csvTestData`. For a new family, independently check counts, output names, nulls, duplicates and representative values using the same source snapshot, for example with pandas. An offline match is preflight evidence only.
4. `DataTransformationBuildingBlocks.validateOutput` reads the generated folder via the S3 browser. `TableValidationUtil.readAllRowsFromCurrentView` reads all pages of each selected part. Confirm expected headers, row count, every file and every expected partition. Keep track of additional folders or unexpected columns separately. The existing expected-path traversal alone cannot rule out stray partitions.
5. `assertRowsMatch` compares unordered rows with duplicate multiplicity. The platform ID is excluded. Current normalization collapses blank, null, NaN and None, lowercases booleans, compares numbers to six fractional places, normalizes timestamp separators and seconds, and sorts bracketed lists. Preserve a list's duplicates. Audit precision, epoch units, leading zeros, literal pipes in strings, order-sensitive lists and null versus empty when extending to new types. Add type-specific checks where the current comparator could hide differences.
6. Validate configured custom values separately and require the Delta commit check for Delta targets. Collect and report differences by column, missing and extra records, multiplicity, partition and case ID. Redact sensitive records from shared reports.

## Transformation rules

| Family | Required calculation and edge cases |
|---|---|
| Join | Qualify columns by source stem. Drop the right key only for inner equality. Preserve both keys on outer joins, duplicate matches and unmatched-side nulls. SQL null keys do not match under equality. Exercise unmatched and repeated keys. A left join with every key matched cannot distinguish inner from left behavior. |
| Advanced | Wait for the complete ON condition before switching. The existing case edits the generated text back unchanged. New custom SQL needs an independent business definition. |
| Union | Two compatible schemas, first-source output prefixes, distinct full rows. Test duplicates across files. Only UNION ALL guarantees the sum of input counts. |
| Aggregation | Scalar result or one row per distinct group including null keys. Preserve function order and mapped aliases. Check null handling, count versus count distinct, sum/avg all versus distinct, min/max, boolean any/or/and, sample standard deviation (n−1), numeric list all/distinct. A grouped projection includes the key before the aggregate aliases. |
| Filter and specialized joins (planned) | Define predicate and null behavior. Prove accepted and rejected records, boundary and empty output. Semi and anti joins preserve left multiplicity without multiplying by right matches. Check Cartesian counts for cross joins and both unmatched sides for full joins. |
| Snowflake and custom work (planned) | Verify dialect-specific semantics. For ANY_VALUE check allowed membership and null rules. For arrays compare order only when guaranteed. Check median for odd and even inputs. Use independently approved examples or invariants for custom repositories. |

## Output and state

- Output folder patterns are `<left>-<right>-JOIN`, `<first>-<second>-UNION` and `<file>-Aggregation`. Use the actual timestamped subfolder. Search from bucket root without a trailing slash. Reopen the browser and reset the breadcrumb between paths.
- For column partitions reinsert the folder value before comparing. Check zero-based position against the output schema. A blank key uses `__HIVE_DEFAULT_PARTITION__`. Yearly partitions use `lazsa-year=<run year>`. Handle time-zone boundaries explicitly. Verify newly encountered names in the wizard and target.
- Check each static literal exactly and Calibo user against the configured UI property. Databricks username and ID currently must be nonblank and consistent across rows. This does not verify account identity independently. Compare with a trusted identity fixture if available. System creation time uses the selected format, zero delta days and current UTC or local date. A date-only assertion does not prove the exact timestamp.
- For fresh Delta targets, verify the numbered JSON commit under `_delta_log` and output rows. For existing Delta tables, obtain the active snapshot via an authorized UI export or Delta-aware reader. Never concatenate historical data files as a current snapshot.
- Timestamped folders verify first writes. For real append, merge or overwrite semantics, capture the target before the run and use a dedicated disposable QA destination. Compare prior multiset plus new rows for append. For merge, define matching keys, duplicates, null handling and update/insert/delete rules. Prove changed, new and untouched rows. For overwrite, demonstrate stale records disappeared. Do not overwrite a shared target.
- For table and repository flows, use authorized source and target UI exports or versioned fixtures. A limited preview proves only sampled values. Missing independent evidence means report the limitation and leave full validation open. Test schema, tags, masking, constraint and notification outcomes where specified. Avoid exposing PII.

## Evidence checklist

For each requested ID, correlate the same attempt and TestNG instance across the log, Allure UUID and execution row. Do not sum interleaved threads.

1. The requested ID ran, the pipeline completed and TestNG reports a passed test with no corresponding setup failure. Retain the Maven exit status and totals for failures, errors and skips.
2. Confirm partition configuration, actual headers and total rows read against the expected multiset. Verify custom columns and the Delta log where applicable. Distinguish a missing dialog handled by the framework from a real failure.
3. Compare `src/test/resources/output/dps/DPS-DataTransformation-ExecutionData.xlsx`, sheet `DPS Data`, with the pre-run state. Match the full TestCase and verify PortfolioName, ProductName, FeatureName, DataLake, DataLakeCofigurationType, DataTransformation, DatabricksInstanceName, SourceFiles and TargetPath for S3. Require this attempt's timestamp and correct destination. For new routes adapt the writer to their applicable identifiers. Never hand-fill results.
4. Report PASS, PARTIAL, FAILED, BLOCKED, SKIPPED or NOT RUN for every ID. Identify the first failed step and preserve the initial and final outcomes. A cleanup warning is separate. Give the exact leftover resource name and do not assume it was removed.

## Mandatory locator rule for every UI test

- Audit every new and reused locator on the execution path before push. For each required element, use the owning page object's `new ResilientLocator(page, "descriptive name")` with at least two independent strategies and finish with `.resolve()`. Supply three meaningful strategies where the DOM supports them. Fix single-strategy locators even when they predate the test.
- Prefer stable attributes, exact accessible roles and names, scoped labels and structural XPath. A selector repeated in another syntax or a combined selector in one strategy does not count as a fallback. Scope duplicate controls to their active dialog or menu. Keep selectors out of tests, flows and building blocks.
- For optional presence checks and collections that can be empty, use nonthrowing alternatives in the page object. Resolve required actions before clicking. Reuse the captured locator when waiting for it to disappear. Verify primary and fallback behavior, then run the relevant tests.
