"""Cleaner for Resident records (separating Residence Type & Lifecycle Status)."""

from typing import Dict, List, Set, Tuple

from config import VALID_LIFECYCLE_STATUSES, VALID_RESIDENCE_TYPES
from models import ResidentRecord, ValidationIssue
from normalizers import (
    normalize_date,
    normalize_full_name,
    normalize_gender,
    normalize_national_id,
    normalize_whitespace,
)
from validators import is_not_future_date, is_valid_national_id


def clean_residents(
    rows: List[Dict[str, str]], valid_household_codes: Set[str]
) -> Tuple[List[ResidentRecord], List[ValidationIssue]]:
    cleaned: List[ResidentRecord] = []
    issues: List[ValidationIssue] = []
    seen_nids: Set[str] = set()

    for idx, row in enumerate(rows, start=2):
        hh_code = normalize_whitespace(row.get("household_code")).upper()
        if hh_code not in valid_household_codes:
            issues.append(ValidationIssue("Resident", idx, hh_code, "household_code", "Unknown household_code"))
            continue

        full_name = normalize_full_name(row.get("full_name"))
        if not full_name:
            issues.append(ValidationIssue("Resident", idx, hh_code, "full_name", "full_name is required"))
            continue

        dob = normalize_date(row.get("dob"))
        if not is_not_future_date(dob):
            issues.append(ValidationIssue("Resident", idx, full_name, "dob", "Invalid or future dob"))
            continue

        nid = normalize_national_id(row.get("national_id"))
        if nid:
            if not is_valid_national_id(nid):
                issues.append(ValidationIssue("Resident", idx, full_name, "national_id", "Invalid CCCD/CMND"))
                continue
            if nid in seen_nids:
                issues.append(ValidationIssue("Resident", idx, full_name, "national_id", f"Duplicate CCCD/CMND: {nid}"))
                continue
            seen_nids.add(nid)

        res_type = (normalize_whitespace(row.get("residence_type")) or "PERMANENT_RESIDENCE").upper()
        if res_type not in VALID_RESIDENCE_TYPES:
            issues.append(ValidationIssue("Resident", idx, full_name, "residence_type", f"Invalid residence_type: {res_type}"))
            continue

        lifecycle = (normalize_whitespace(row.get("lifecycle_status")) or "ACTIVE").upper()
        if lifecycle not in VALID_LIFECYCLE_STATUSES:
            issues.append(ValidationIssue("Resident", idx, full_name, "lifecycle_status", f"Invalid lifecycle_status: {lifecycle}"))
            continue

        relation = normalize_whitespace(row.get("relationship_to_head")) or "Thành viên"
        cleaned.append(
            ResidentRecord(
                household_code=hh_code,
                full_name=full_name,
                dob=dob,
                gender=normalize_gender(row.get("gender")),
                national_id=nid or None,
                hometown=normalize_whitespace(row.get("hometown")) or None,
                occupation=normalize_whitespace(row.get("occupation")) or None,
                relationship_to_head=relation,
                residence_type=res_type,
                lifecycle_status=lifecycle,
            )
        )

    return cleaned, issues
