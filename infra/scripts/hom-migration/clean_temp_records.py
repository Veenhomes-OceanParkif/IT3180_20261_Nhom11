"""Cleaner for TemporaryResidence and TemporaryAbsence records."""

from typing import Dict, List, Set, Tuple

from models import TempRecord, ValidationIssue
from normalizers import normalize_date, normalize_national_id, normalize_whitespace
from validators import validate_temp_duration


def clean_temp_records(
    rows: List[Dict[str, str]], valid_national_ids: Set[str]
) -> Tuple[List[TempRecord], List[ValidationIssue]]:
    cleaned: List[TempRecord] = []
    issues: List[ValidationIssue] = []

    for idx, row in enumerate(rows, start=2):
        nid = normalize_national_id(row.get("national_id"))
        if nid not in valid_national_ids:
            issues.append(ValidationIssue("TempRecord", idx, nid or "?", "national_id", "Resident national_id not found"))
            continue

        rec_type = normalize_whitespace(row.get("record_type")).upper()
        if rec_type not in {"TEMPORARY_RESIDENCE", "TEMPORARY_ABSENCE"}:
            issues.append(ValidationIssue("TempRecord", idx, nid, "record_type", f"Invalid record_type: {rec_type}"))
            continue

        start_date = normalize_date(row.get("start_date"))
        end_date = normalize_date(row.get("end_date"))
        err = validate_temp_duration(rec_type, start_date, end_date)
        if err:
            issues.append(ValidationIssue("TempRecord", idx, nid, "duration", err))
            continue

        reason = normalize_whitespace(row.get("reason")) or None
        if rec_type == "TEMPORARY_ABSENCE" and not reason:
            issues.append(ValidationIssue("TempRecord", idx, nid, "reason", "Reason is required for temporary absence"))
            continue

        cleaned.append(
            TempRecord(
                national_id=nid,
                record_type=rec_type,
                start_date=start_date,
                end_date=end_date,
                reason=reason,
            )
        )

    return cleaned, issues
