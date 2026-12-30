# S3 wizard observations from QA

**Wizard** (Databricks Transformation, 7 steps): Job Name, Source, Transformations, Schema Mapping, Target, Metadata Store,
Cluster Configuration (All Purpose Cluster `QA_Automation_New_Cluster`, ends with Complete). Pipeline: Data Lake stage first,
Data Transformation stage second; connect Lake -> Databricks AND Databricks -> Lake or the panel shows "Target node should
be connected...". After a run the canvas shows "Pipeline is running...." then "Pipeline completed successfully".
**Source step:** datastore `dps.aws.storage.instance`, Source Format (Parquet), "Add Base Path" dialog (prefix search,
one checkbox per folder). The search is a prefix search and the unfiltered list does not show every dataset: always search
(`DatabricksTransformationHelper.commonPrefix`) and tick each folder by exact name; the typed search can be lost when the
list reloads, so retype until the first folder is listed.
**S3 node:** pick datastore, Browse, select `<folder>/<folder>.<format>`; `dps.aws.root.prefix` is the bucket.
**Join:** output columns `ID`, `<leftFile>_<col>`..., `<rightFile>_<col>`...; output folder `<left>-<right>-JOIN`. Inner
equality join drops the right key column; left/right outer joins keep both key columns. Dropdowns, in order:
Partition/File, Join Type, Partition/File 2, On (right file fields), Join Operator, Field (left file fields), then Add, Next.
**Switch to advanced mode:** a toggle in the Join form; the generated SQL moves to an editable `textarea` (rows=5). Wait
until the generated query contains its `ON` condition and is stable before switching, otherwise the typed query is a cross join
(100 rows instead of 16, DT-004). The switch can show a "leave screen" Yes/No modal (`dps-export-modal`); the same modal
appears when changing operation type (Join/Union/Aggregation) after the form was filled.
**Union:** `input[name=unionName]` (default `<f1>-<f2>-UNION`), two file dropdowns, a read-only query
`SELECT ... FROM f1 UNION SELECT ... FROM f2` (SQL UNION = distinct). Output columns are `<file1>_<col>`. Add is blocked with
"File schema must be same" when schemas differ. No "Union All" option was seen.
**Aggregation:** file dropdown, "New Function" (+), function dropdown (Any, Avg All, Avg Distinct, Bool And, Bool Or,
Collect List All/Distinct, Count All/Distinct, Max, Mean, Min, Stddev All/Distinct, Sum All/Distinct), column dropdown
filtered by the function's type, optional Group By, `input[name=fileName]` (default `<file>-Aggregation`), a generated
query with an alias (`distinct_avg_of_salary`, `bool_and_is_active`, `avg_bonus`); the code reads output aliases from the query. Verified limits: `Any` and `Bool And/Or` list boolean columns only; `Avg *` lists double columns only
(`employee_2`: `bonus`; `employee`: `dept_id`, `salary`, `bonus`). Other functions' column types are unverified: on the
first run of a function read what the dropdown offers and, if the matrix column is not offered, pick the file's other
column of the right type and recompute the expected value. Output folder `<file>-Aggregation`, one row for scalar aggregation or one per group.
**Verified 2026-12-24.** Merge keys use the multiselect search wrapper and list items. For multiple custom columns scope the type picker to the visible menu. System creation time requires Date Format and Delta Days (verified yyyy-MM-dd and zero). Grouped queries project the group alias before function aliases. Add a New Function per aggregation config row.

**Target step:** Target Format, Base Target Folder, Subfolder (timestamp per run), Output Data Folder, Operation Type, then the
Partitioning options. Partitioned output (verified): one Hive folder per value `<column>=<value>`, the partition column is NOT
inside the files (value taken from the folder name); "Column Position" is zero-based over output columns; the Target dropdown
lists OUTPUT names; Date-Based Yearly writes `lazsa-year=<run year>` (Monthly/Daily folder names not verified).
**Reading the target:** the S3 browse dialog. Search a folder WITHOUT trailing slash and open the folder row; the dialog reopens
inside the previous selection, so click the bucket breadcrumb first (both are in `AwsS3NodeConfigurationHelper`
`openBrowseAndSearchFromBucketRoot`). Part files are read through `TableValidationUtil.readAllRowsFromCurrentView`.
**S3 helper methods for DT** (added beside the ingestion ones; ingestion methods are untouched): `addAwsS3FileWhenListed`
(waits for Browse and the file row, throws if it cannot select), `openBrowseAndSearchFromBucketRoot`; reused unchanged:
`waitForAwsS3NodeConfigurationPageLoaded`, `reopenBrowse`, `selectFileAtIndex`, `selectItemsPerPage`. Add new DT browsing
behaviour as a new method there, never by editing an ingestion method.
**Run behaviour:** the first Databricks job after idle is slow (cluster start); later runs are faster. QA is sometimes slow or
shows a blank page after login: report it, do not patch code for it. Cleanup of the portfolio can fail ("Resource may remain"):
a warning; name the leftover for manual deletion.

Live wizard locators: source dialog `div[role=dialog][aria-modal=true]` with `input#search`, checkboxes
`input[type=checkbox][formgroupclasses*=select-path]`, select `[data-testid=select-button-wrapper] button`; operation radios
`input[name=operationsType][value=JOIN|UNION|AGGREGATION]`; `input[name=joinName]`; Next/Complete
`button.data-widget-complete-button`; Previous `previous-btn`; query box `//textarea[@type='textarea' and @rows='5']`.
Node panel: the Databricks panel opens slowly while the S3 panel closes; `openDatabricksNodePanel` waits for the old panel,
clicks, waits up to 15 s for "Create Templatized Job" or a cluster error, retries 3 times, and fails fast with an
`ENVIRONMENT:` message on "cluster no longer exists" / "selected configuration is not valid".


## December 2026 additions

- The S3 picker uses the exact filename cell. File suffix case matters even when the format label is Parquet.
- Static values use the editable Value field. For repeated columns select the type and value inside the visible menu, then wait for each name in Added Custom Columns. Disable turns the toggle off.
- System options observed are `System.caliboUserName`, `System.databricksUserName`, `System.databricksUserId`, and `System.createTime (System Time)`. Creation time requires Date Format and Delta Days. The verified choice is yyyy-MM-dd with zero offset.
- Merge uses the search wrapper inside `#multiselectContainerReact` and its list items. Reopen if needed between semicolon-separated keys. Whitespace around names can vary.
- For multiple functions target the last active aggregation row. Grouped SQL projects the group key alias first. Wait for GROUP BY and check each function alias.
- A stored source snapshot and full target listing are required for data correctness. The QA folder and cluster names above are observations. Always resolve the actual environment through configuration.
