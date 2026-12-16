"""Generate transactional MySQL INSERT statements for cleaned HOM data."""

from pathlib import Path
from typing import List

from models import HouseholdRecord, ResidentRecord, UnitRecord


def _sql_str(value: str | None) -> str:
    if value is None:
        return "NULL"
    escaped = value.replace("\\", "\\\\").replace("'", "''")
    return f"'{escaped}'"


def generate_migration_sql(
    output_path: Path,
    units: List[UnitRecord],
    households: List[HouseholdRecord],
    residents: List[ResidentRecord],
) -> None:
    """Write idempotent transactional SQL script for MySQL."""
    lines: List[str] = [
        "-- BlueMoon HOM Data Migration Script (Generated)",
        "START TRANSACTION;",
        "",
        "-- 1. Units",
    ]
    for u in units:
        lines.append(
            f"INSERT IGNORE INTO units (unit_code, floor, unit_type, area_sqm, status) "
            f"VALUES ({_sql_str(u.unit_code)}, {u.floor}, {_sql_str(u.unit_type)}, {u.area_sqm}, {_sql_str(u.status)});"
        )

    lines.append("")
    lines.append("-- 2. Households")
    for h in households:
        lines.append(
            f"INSERT IGNORE INTO households (household_code, unit_code, move_in_date, status) "
            f"VALUES ({_sql_str(h.household_code)}, {_sql_str(h.unit_code)}, {_sql_str(h.move_in_date)}, {_sql_str(h.status)});"
        )

    lines.append("")
    lines.append("-- 3. Residents")
    for r in residents:
        lines.append(
            f"INSERT INTO residents (household_code, full_name, dob, gender, national_id, hometown, occupation, relationship_to_head, residence_type, lifecycle_status) "
            f"VALUES ({_sql_str(r.household_code)}, {_sql_str(r.full_name)}, {_sql_str(r.dob)}, {_sql_str(r.gender)}, "
            f"{_sql_str(r.national_id)}, {_sql_str(r.hometown)}, {_sql_str(r.occupation)}, "
            f"{_sql_str(r.relationship_to_head)}, {_sql_str(r.residence_type)}, {_sql_str(r.lifecycle_status)});"
        )

    lines.extend(["", "COMMIT;", ""])
    output_path.parent.mkdir(parents=True, exist_ok=True)
    output_path.write_text("\n".join(lines), encoding="utf-8")
