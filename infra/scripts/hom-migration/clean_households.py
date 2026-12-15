"""Cleaner for Household records (enforcing max 1 ACTIVE household per Unit)."""

from typing import Dict, List, Set, Tuple

from models import HouseholdRecord, ValidationIssue
from normalizers import (
    normalize_date,
    normalize_full_name,
    normalize_gender,
    normalize_national_id,
    normalize_phone,
    normalize_unit_code,
    normalize_whitespace,
)
from validators import is_not_future_date, is_valid_email, is_valid_national_id, is_valid_phone


def clean_households(
    rows: List[Dict[str, str]], valid_unit_codes: Set[str]
) -> Tuple[List[HouseholdRecord], List[ValidationIssue]]:
    cleaned: List[HouseholdRecord] = []
    issues: List[ValidationIssue] = []
    seen_codes: Set[str] = set()
    active_units: Set[str] = set()

    for idx, row in enumerate(rows, start=2):
        hh_code = normalize_whitespace(row.get("household_code")).upper()
        unit_code = normalize_unit_code(row.get("unit_code"))

        if not hh_code:
            issues.append(ValidationIssue("Household", idx, unit_code, "household_code", "household_code is required"))
            continue
        if hh_code in seen_codes:
            issues.append(ValidationIssue("Household", idx, hh_code, "household_code", "Duplicate household_code"))
            continue
        if unit_code not in valid_unit_codes:
            issues.append(ValidationIssue("Household", idx, hh_code, "unit_code", "Unknown unit_code"))
            continue

        status = (normalize_whitespace(row.get("status")) or "ACTIVE").upper()
        if status == "ACTIVE" and unit_code in active_units:
            issues.append(
                ValidationIssue("Household", idx, hh_code, "unit_code", f"Unit {unit_code} already has an ACTIVE household")
            )
            continue

        head_name = normalize_full_name(row.get("head_full_name"))
        head_dob = normalize_date(row.get("head_dob"))
        head_nid = normalize_national_id(row.get("head_national_id"))
        head_phone = normalize_phone(row.get("head_phone"))
        head_email = normalize_whitespace(row.get("head_email")) or None
        move_in = normalize_date(row.get("move_in_date"))

        if not head_name:
            issues.append(ValidationIssue("Household", idx, hh_code, "head_full_name", "head_full_name is required"))
            continue
        if not is_not_future_date(head_dob):
            issues.append(ValidationIssue("Household", idx, hh_code, "head_dob", "Invalid or future head_dob"))
            continue
        if not is_valid_national_id(head_nid):
            issues.append(ValidationIssue("Household", idx, hh_code, "head_national_id", "Invalid CCCD/CMND"))
            continue
        if not is_valid_phone(head_phone):
            issues.append(ValidationIssue("Household", idx, hh_code, "head_phone", "Invalid 10-digit phone"))
            continue
        if not is_valid_email(head_email):
            issues.append(ValidationIssue("Household", idx, hh_code, "head_email", "Invalid email format"))
            continue
        if not move_in:
            issues.append(ValidationIssue("Household", idx, hh_code, "move_in_date", "Invalid move_in_date"))
            continue

        seen_codes.add(hh_code)
        if status == "ACTIVE":
            active_units.add(unit_code)

        cleaned.append(
            HouseholdRecord(
                household_code=hh_code,
                unit_code=unit_code,
                head_full_name=head_name,
                head_dob=head_dob,
                head_gender=normalize_gender(row.get("head_gender")),
                head_national_id=head_nid,
                head_phone=head_phone,
                head_email=head_email,
                move_in_date=move_in,
                status=status,
            )
        )

    return cleaned, issues
