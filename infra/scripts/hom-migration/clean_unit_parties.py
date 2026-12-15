"""Cleaner for UnitParty (OWNER / TENANT_REPRESENTATIVE) records."""

from typing import Dict, List, Set, Tuple

from config import VALID_PARTY_ROLES
from models import UnitPartyRecord, ValidationIssue
from normalizers import (
    normalize_date,
    normalize_full_name,
    normalize_national_id,
    normalize_phone,
    normalize_unit_code,
    normalize_whitespace,
)
from validators import is_valid_email, is_valid_national_id, is_valid_phone


def clean_unit_parties(
    rows: List[Dict[str, str]], valid_unit_codes: Set[str]
) -> Tuple[List[UnitPartyRecord], List[ValidationIssue]]:
    cleaned: List[UnitPartyRecord] = []
    issues: List[ValidationIssue] = []

    for idx, row in enumerate(rows, start=2):
        unit_code = normalize_unit_code(row.get("unit_code"))
        if unit_code not in valid_unit_codes:
            issues.append(ValidationIssue("UnitParty", idx, unit_code, "unit_code", "Unknown unit_code"))
            continue

        role = normalize_whitespace(row.get("role")).upper()
        if role not in VALID_PARTY_ROLES:
            issues.append(ValidationIssue("UnitParty", idx, unit_code, "role", f"Invalid role: {role}"))
            continue

        full_name = normalize_full_name(row.get("full_name"))
        if not full_name:
            issues.append(ValidationIssue("UnitParty", idx, unit_code, "full_name", "full_name is required"))
            continue

        nid = normalize_national_id(row.get("national_id"))
        if nid and not is_valid_national_id(nid):
            issues.append(ValidationIssue("UnitParty", idx, unit_code, "national_id", "Invalid CCCD/CMND"))
            continue

        phone = normalize_phone(row.get("phone"))
        if phone and not is_valid_phone(phone):
            issues.append(ValidationIssue("UnitParty", idx, unit_code, "phone", "Invalid 10-digit phone"))
            continue

        email = normalize_whitespace(row.get("email")) or None
        if not is_valid_email(email):
            issues.append(ValidationIssue("UnitParty", idx, unit_code, "email", "Invalid email format"))
            continue

        eff_from = normalize_date(row.get("effective_from"))
        if not eff_from:
            issues.append(ValidationIssue("UnitParty", idx, unit_code, "effective_from", "Invalid effective_from date"))
            continue

        eff_to = normalize_date(row.get("effective_to")) if row.get("effective_to") else None
        cleaned.append(
            UnitPartyRecord(
                unit_code=unit_code,
                role=role,
                full_name=full_name,
                national_id=nid or None,
                phone=phone or None,
                email=email,
                effective_from=eff_from,
                effective_to=eff_to,
            )
        )

    return cleaned, issues
