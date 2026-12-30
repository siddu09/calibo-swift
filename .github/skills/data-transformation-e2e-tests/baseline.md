# Historical QA reference, December 2026

These are diagnostics, never hardcoded assertions. Recompute all results when sources change. The current matrix has known gaps described in [coverage](coverage.md).

| Case | Transformation | Sources | Partitioning | Expected |
|---|---|---|---|---|
| DT-001 | Inner Join emp_id | employee + employee_2 | none | 2 rows (101, 102) |
| DT-002 | Left Outer Join dept_id | employee_batch2 + department | Position 4 | 10 rows, 13 columns |
| DT-003 | Right Outer Join dept_id | employee_2 + department | Position 10 (department_dept_id) | 14 rows, 13 columns |
| DT-004 | Advanced mode, Right Outer Join | employee_batch2 + department | Position 10 | 16 rows |
| DT-005 | Union | employee_2 + employee_target | Name employee_2_is_active | 20 rows, 10 columns |
| DT-006 | Any | employee_2.is_active | Yearly | 1 row, true |
| DT-007 | Avg All | employee_2.bonus | Yearly | 6670.05 |
| DT-008 | Avg Distinct | employee.salary | Yearly | 65285.714286 |
| DT-009 | Bool And | employee_target.is_active | Yearly | true |
| DT-010 | Bool Or | employee_2.is_active | Yearly | true |
| DT-011 | Collect List All | employee_2.dept_id | Yearly | 10 values, duplicates retained |
| DT-012 | Collect List Distinct | employee_2.dept_id | Yearly | 6 distinct values |
| DT-013 | Count All | employee_2.emp_id | Yearly | 10 |
| DT-014 | Count Distinct | employee_2.dept_id | Yearly | 6 |
| DT-015 | Mean | employee.salary | Yearly | 65777.777778 |
| DT-016 | Max | employee.salary | Yearly | 90000 |
| DT-017 | Min | employee.salary | Yearly | 45000 |
| DT-018 | Sum All | employee.salary | Yearly | 592000 |
| DT-019 | Sum Distinct | employee.salary | Yearly | 457000 |
| DT-020 | Stddev All | employee.salary | Yearly | 15344.199049 |
| DT-021 | Stddev Distinct | employee.salary | Yearly | 17143.650775 |

| Case | Parquet source operation | Target | Verified rows |
|---|---|---|---|
| DT-022 | Inner join with two static columns | Delta Merge | 2 |
| DT-023 | Left outer join | Delta Merge | 10 |
| DT-024 | Right outer join, four system columns | Delta Merge | 14 |
| DT-025 | Advanced right join, four system columns | Parquet Append | 16 |
| DT-026 | Union, composite key | Delta Merge | 20 |
| DT-027 | Grouped sum and average, four system columns | Delta Append | 6 |

