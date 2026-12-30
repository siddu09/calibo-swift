"""Read-only matrix preflight. Never starts Maven or changes a workbook."""
import argparse
from collections import Counter
from pathlib import Path
import re
import shlex
import sys

try:
    from openpyxl import load_workbook
except ImportError:
    sys.exit("Use Python with openpyxl, or inspect the workbook with the existing Apache POI reader.")

ROOT = Path(__file__).resolve().parents[4]
DPS = ROOT / "src/test/resources/testdata/files/DPS"
MATRIX = DPS / "runManager/DPSDataTransformationMatrix.xlsx"
WORKFLOW = "Data_Transformation_Workflow"
NAME = "Test Case Name"
S3 = "S3 -> Databricks -> S3"
SNOWFLAKE = "S3 -> Databricks -> Snowflake"
CONFIG = ("Join_Config", "Union_Config", "Aggregation_Config", "Partition_Config", "Custom_Column_Config")


def read_matrix():
    book = load_workbook(MATRIX, read_only=True, data_only=True)
    rows, configs = {}, {}
    try:
        for sheet in (WORKFLOW, *CONFIG):
            values = iter(book[sheet].values)
            header = next(values)
            for cells in values:
                row = {k: str(v).strip() if v is not None else "" for k, v in zip(header, cells)}
                name = row[NAME]
                if not name:
                    continue
                if sheet != WORKFLOW:
                    configs.setdefault(name, {}).setdefault(sheet, []).append(row)
                    continue
                case = name.split()[0]
                if not re.fullmatch(r"DT-\d+", case) or case in rows:
                    raise ValueError(f"Invalid or duplicate ID {case}")
                rows[case] = row
    finally:
        book.close()
    orphan = configs.keys() - {row[NAME] for row in rows.values()}
    if orphan:
        raise ValueError(f"Unmatched config names: {sorted(orphan)}")
    return rows, configs


def select(text, rows):
    if text == "all":
        return list(rows)
    ids = []
    for token in text.upper().split(","):
        match = re.fullmatch(r"(?:DT-)?(\d+)(?:(?:\.\.|-)(?:DT-)?(\d+))?", token.strip())
        if not match:
            raise ValueError(f"Invalid selection {token}")
        start, end = (int(n or match[1]) for n in match.groups())
        if end < start or end - start > len(rows) + 100:
            raise ValueError(f"Invalid range {token}")
        ids.extend(f"DT-{num:03d}" for num in range(start, end + 1))
    missing = set(ids) - rows.keys()
    if missing:
        raise ValueError(f"IDs absent from matrix: {sorted(missing)}. Select explicit existing IDs.")
    return list(dict.fromkeys(ids))


def inspect(row, cfg):
    issues, gaps = [], []
    flow, operation = row["DPS Flow"], row["Transformation"].lower()
    snowflake = flow == SNOWFLAKE and operation == "none"
    if not snowflake and "DT_Manual" in {tag.strip() for tag in row["Group"].split(",")}:
        issues.append("manual scope")
    if flow != S3 and not snowflake:
        issues.append("flow adapter")
    if "custom" in operation:
        issues.append("repository/contract")
    if flow == S3 or snowflake:
        files = [name.strip() for name in re.split("[;,]", row["Source File Name"]) if name.strip()]
        if not row["Source Files"] or not files:
            issues.append("source mapping")
        delta = row["Source Format"].lower() == "delta table"
        if not delta and row["Source Format"].lower() != "parquet":
            issues.append("unverified source format")
        if snowflake:
            if (row.get("Data Source") != "Amazon S3" or row["Data Transformation"] != "Databricks"
                    or row["Data Lake"] != "Snowflake" or row["Target Format"] != "Table"
                    or len(files) != 1 or not row.get("Seed Dataset")
                    or row["Operation Type"] not in {"Append", "Overwrite"}
                    or row["Custom Column"] != "NA" or row["Partitioning"] != "NA"):
                issues.append("Snowflake setup")
            files.append(row.get("Seed Dataset", ""))
        elif row["Target Format"].lower() not in {"parquet", "delta table"}:
            issues.append("target reader")
        for name in files:
            fixture = DPS / "DataTransformation/parquetTestData" / name
            if delta:
                fixture = DPS / "DataTransformation/deltaTestData" / name / "_delta_log/00000000000000000000.json"
            if not fixture.is_file():
                issues.append("missing fixture " + name)
        if snowflake:
            return issues, gaps
        if "join" in operation or "advanced" in operation:
            sheet, keys = "Join_Config", ("Left Partition/File", "Right Partition/File")
        elif "union" in operation:
            sheet, keys = "Union_Config", ("Partition/File 1", "Partition/File 2")
        else:
            sheet, keys = "Aggregation_Config", ("File",)
        if not cfg.get(sheet):
            issues.append("unconfigured transformation" if "custom" in operation else "missing " + sheet)
        for rule in cfg.get(sheet, []):
            if [rule[key] for key in keys] != [Path(name).stem for name in files]:
                issues.append("source/config mismatch")
    if row["Operation Type"] == "Merge" and not row.get("Unique Key Column"):
        issues.append("Merge keys")
    if row["Custom Column"].startswith("Enable") and not cfg.get("Custom_Column_Config"):
        gaps.append("custom columns")
    if row["Partitioning"] not in ("", "NA") and not cfg.get("Partition_Config"):
        gaps.append("partition")
    return issues, gaps


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("cases", nargs="?", default="all", help="DT-022, 22-27, DT-022..DT-027 or all")
    parser.add_argument("--detail", action="store_true", help="Show matrix settings and associated rules")
    args = parser.parse_args()
    rows, configs = read_matrix()
    ids = select(args.cases, rows)
    totals, flows = Counter(), Counter()
    for case in ids:
        row = rows[case]
        cfg = configs.get(row[NAME], {})
        issues, gaps = inspect(row, cfg)
        status = "REVIEW" if issues else "PARTIAL" if gaps else "CANDIDATE"
        totals[status] += 1
        flows[row["DPS Flow"]] += 1
        print(case, status, row["DPS Flow"], row["Transformation"], row["Operation Type"],
              ", ".join(issues + ["missing " + item for item in gaps]))
        if args.detail:
            print({k: v for k, v in row.items() if v and v != "NA"})
            for sheet, rules in cfg.items():
                for rule in rules:
                    print(sheet, {k: v for k, v in rule.items() if k != NAME and v})
    print("Matrix rows", len(rows), "Selected", len(ids), dict(totals))
    print("Flows", dict(flows))
    if args.cases != "all" and not totals["REVIEW"]:
        if totals["PARTIAL"]:
            print("Partial coverage only. Resolve or explicitly report the missing checks.")
        print(shlex.join(["mvn", "test", "-DsuiteXmlFile=testng-dps-transformation.xml",
                          "-Ddps.testCases=" + ",".join(ids), "-Denv=qa", "-Dheadless=true", "-DthreadCount=1"]))
    elif args.cases != "all":
        print("Review required. No execution command generated for this selection.")
        return 2
    return 0


if __name__ == "__main__":
    try:
        sys.exit(main())
    except (ValueError, KeyError, OSError) as error:
        sys.exit(str(error))
