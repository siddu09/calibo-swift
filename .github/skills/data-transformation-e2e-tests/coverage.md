# DPS transformation coverage and implementation order

Reviewed 2026-12-28 against the run manager and Java runner. Refresh the inventory with `python3 .github/skills/data-transformation-e2e-tests/scripts/inspect_cases.py all` before each batch. The workbook is authoritative for current IDs. Update this record when evidence or routing changes.

## Baseline

128 distinct matrix IDs. DT-055, DT-102, DT-103 and DT-104 are absent. Do not create placeholder cases. [Historical QA results](baseline.md) cover DT-001–021 on 2026-12-23 and DT-022–027 on 2026-12-24. Those 27 prior passes leave **101 remaining**, including three manual tags. A request for 105 more needs four additional definitions or a different workbook revision. Continue with known IDs without waiting.

Fourteen earlier passes have gaps against the current matrix. DT-001, DT-003, DT-004 and DT-006–016 enable custom columns without corresponding config. DT-001 also declares a position partition with no partition rule. These are remediation items within the 27, not additional IDs. Confirm intended output columns and position before changing existing acceptance criteria. Rerun affected cases and report the new evidence separately.

## Work queue

These are implementation batches, not Maven ranges. Use the exact IDs in each batch. DT-031, DT-035 and DT-096 are marked manual. Review their scope with the owner before changing their tags. Of 101 remaining rows, 100 use routes outside the current Java guard. DT-028 uses the supported S3 route but has no custom operation implementation. All 101 have blank source path and filename cells. Table and workflow cases need their own bindings, not fabricated file paths.

| Order | IDs | Rows | Pilot and definition of done |
|---|---|---:|---|
| 1 | DT-105–123, DT-128 | 20 | ADLS Parquet. Start with DT-105 Avg All. Reuse DT-007 calculation, inspect Azure datastore, base path, target and partition browser. Prove a complete export against local source before adding 14 more aggregates, four join/advanced rows and union. |
| 2 | DT-124–127, DT-129 | 5 | ADLS Delta Merge. Start with DT-124. Confirm actual Delta source versions, key rules and active target snapshot. Exercise changes and inserts on isolated data. Keep the original Delta format. |
| 3 | DT-074–089, DT-090–097, DT-062–073 | 36 | Unity Catalog. Pilot DT-075 using a numeric source and comparable export. Implement catalog/schema/table selection and target mapping. Prove 16 aggregates, eight join/union cases including semi, anti, full and manual cross, then 12 distinct predicates. |
| 4 | DT-036–053 | 18 | Native Snowflake. Pilot DT-039. Add table snapshot validation, appropriate system/object/custom tags, dialect-specific aggregates, joins and union. Compare results independent of generated SQL. |
| 5 | DT-029–031 | 3 | S3 through Databricks to Snowflake. QA 2026-12-30: DT-029 Append (20) and DT-031 Overwrite (10) passed with Parquet employee_2 and employee_batch2, excluding updated_at from both mappings due to TimestampNTZType. DT-030 switched to Delta Append because QA offered only Append and Overwrite. Verified 10 vehicles seed rows. The dealers pipeline reported success with 0 records processed. Two Snowflake reads returned only the 10 seed rows, missing O2010–O2019. Output validation failed (10 of 20). |
| 6 | DT-028, DT-032–035, DT-054, DT-056–061, DT-098–101 | 16 | Custom work. Begin DT-028 once its contract exists. Cover S3, both cross-store directions, native Snowflake, Snowpark and UC cluster/warehouse variants. Separate new and existing repositories and isolate writes. |
| 7 | DT-130–132 | 3 | DBT single-node workflows. Identify distinct models, jobs and outcomes. Check notification evidence in an authorized QA sink. Treat QA-to-UAT promotion as a separately authorized action. |

The batches total 101. If a dependency is unavailable, continue with the next independent pilot. Build the first working scenario per route and add exact selection and target evidence to the preflight before enabling bulk runs. Keep another route's baseline green.

## Resolve missing information once per family

Check the matrix, module properties, existing UI fixtures, available QA wizard and authorized test data first. Persist agreed nonsecret values in the appropriate case configuration. Ask only for unresolved business choices. Do not request raw passwords or tokens.

- **ADLS** — resolve the container, source prefix, local snapshot, matching schema and destination. The S3 sibling files are candidates only after confirming the remote dataset. Template cases DT-007, DT-022–026 show calculation and partition patterns.
- **Unity Catalog** — resolve catalog, schema, source, disposable target, compute and comparable snapshots. Confirm tags, Not Null on ID, Secure PII, continue-on-constraint behavior and generated/static columns. DT-062–073 have identical workflow fields after the name. Recover distinct filter predicates and expected boundaries as a batch before treating these as separate tests.
- **Snowflake** — resolve the QA warehouse, database, schema, source and disposable target through configured UI access. Identify input columns, join keys, array ordering, tag expectations, deterministic and nondeterministic outputs. Preserve the route's actual Data Lake and Data Transformation cell values even where the name suggests another direction.
- **Custom and Snowpark** — recover repository alias, branch or revision, entry point, job parameters, runtime, fixtures and independent output contract. DT-056–058, DT-059–061, DT-098–099 and DT-100–101 repeat settings within those groups. Identify the difference before copying an implementation.
- **DBT** — DT-130–132 repeat the same visible settings. Recover each model/selector, profile alias, environment, expected artifacts, notification and promotion boundary. Verify status and artifacts even when there is no row-level target.

Proposed new inputs, only when needed, include table bindings, filter predicates, repository job parameters, schema rules and notification assertions. Add one keyed row per item using the full Test Case Name, map it in the reader and validate required fields before browser setup. No such sheets are currently consumed.

## Close a batch

Record exact IDs and attempt date, environment, feature and target identifiers, source snapshot, expected and actual counts, test totals, limitations, retry causes and cleanup warnings. Split mixed outcomes. Keep only sanitized, reusable facts here. Update the corresponding wizard and validation rules after real verification. The flow lookup and supported formats in the preflight must evolve with the Java code.
