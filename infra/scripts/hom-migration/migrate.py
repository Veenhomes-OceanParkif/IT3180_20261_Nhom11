"""CLI entrypoint for BlueMoon HOM data cleaning and migration."""

import argparse
from dataclasses import asdict
from pathlib import Path
from typing import List

from clean_households import clean_households
from clean_residents import clean_residents
from clean_temp_records import clean_temp_records
from clean_unit_parties import clean_unit_parties
from clean_units import clean_units
from csv_reader import read_csv_rows, write_csv_rows
from models import ValidationIssue
from sql_generator import generate_migration_sql


def run_pipeline(input_dir: Path, output_dir: Path, generate_sql: bool = False) -> List[ValidationIssue]:
    units_raw = read_csv_rows(input_dir / "units_raw.csv")
    parties_raw = read_csv_rows(input_dir / "unit_parties_raw.csv")
    households_raw = read_csv_rows(input_dir / "households_raw.csv")
    residents_raw = read_csv_rows(input_dir / "residents_raw.csv")
    temp_raw = read_csv_rows(input_dir / "temp_records_raw.csv")

    units, unit_issues = clean_units(units_raw)
    valid_unit_codes = {u.unit_code for u in units}

    parties, party_issues = clean_unit_parties(parties_raw, valid_unit_codes)
    households, hh_issues = clean_households(households_raw, valid_unit_codes)
    valid_hh_codes = {h.household_code for h in households}

    residents, res_issues = clean_residents(residents_raw, valid_hh_codes)
    valid_nids = {r.national_id for r in residents if r.national_id}
    temp_records, temp_issues = clean_temp_records(temp_raw, valid_nids)

    all_issues = unit_issues + party_issues + hh_issues + res_issues + temp_issues

    output_dir.mkdir(parents=True, exist_ok=True)
    if units:
        write_csv_rows(output_dir / "units_clean.csv", list(asdict(units[0]).keys()), [asdict(u) for u in units])
    if parties:
        write_csv_rows(output_dir / "unit_parties_clean.csv", list(asdict(parties[0]).keys()), [asdict(p) for p in parties])
    if households:
        write_csv_rows(output_dir / "households_clean.csv", list(asdict(households[0]).keys()), [asdict(h) for h in households])
    if residents:
        write_csv_rows(output_dir / "residents_clean.csv", list(asdict(residents[0]).keys()), [asdict(r) for r in residents])
    if temp_records:
        write_csv_rows(output_dir / "temp_records_clean.csv", list(asdict(temp_records[0]).keys()), [asdict(t) for t in temp_records])

    write_csv_rows(
        output_dir / "validation_issues.csv",
        ["entity", "row_number", "identifier", "field", "message"],
        [asdict(i) for i in all_issues],
    )

    if generate_sql:
        generate_migration_sql(output_dir / "hom_migration.sql", units, households, residents)

    return all_issues


def main() -> None:
    parser = argparse.ArgumentParser(description="BlueMoon HOM Data Migration & Cleaning CLI")
    parser.add_argument("--input-dir", type=Path, required=True, help="Directory containing raw CSV files")
    parser.add_argument("--output-dir", type=Path, required=True, help="Directory for cleaned CSVs and reports")
    parser.add_argument("--generate-sql", action="store_true", help="Generate MySQL INSERT script")
    args = parser.parse_args()

    issues = run_pipeline(args.input_dir, args.output_dir, generate_sql=args.generate_sql)
    print(f"Migration completed with {len(issues)} validation issue(s). Output written to {args.output_dir}")


if __name__ == "__main__":
    main()
