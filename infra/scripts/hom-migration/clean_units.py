"""Cleaner for Unit (apartment/penthouse/kiosk) records."""

from typing import Dict, List, Tuple

from config import VALID_UNIT_TYPES
from models import UnitRecord, ValidationIssue
from normalizers import normalize_decimal, normalize_unit_code, normalize_unit_type
from validators import is_positive_area, is_valid_unit_code


def clean_units(rows: List[Dict[str, str]]) -> Tuple[List[UnitRecord], List[ValidationIssue]]:
    cleaned: List[UnitRecord] = []
    issues: List[ValidationIssue] = []
    seen_codes = set()

    for idx, row in enumerate(rows, start=2):
        code = normalize_unit_code(row.get("unit_code"))
        if not is_valid_unit_code(code):
            issues.append(ValidationIssue("Unit", idx, code or "?", "unit_code", "Invalid unit_code format"))
            continue
        if code in seen_codes:
            issues.append(ValidationIssue("Unit", idx, code, "unit_code", "Duplicate unit_code"))
            continue

        unit_type = normalize_unit_type(row.get("unit_type"))
        if unit_type not in VALID_UNIT_TYPES:
            issues.append(ValidationIssue("Unit", idx, code, "unit_type", f"Unsupported unit_type: {unit_type}"))
            continue

        area = normalize_decimal(row.get("area_sqm"))
        if not is_positive_area(area):
            issues.append(ValidationIssue("Unit", idx, code, "area_sqm", "area_sqm must be > 0"))
            continue

        try:
            floor = int((row.get("floor") or "").strip())
            if floor <= 0:
                raise ValueError
        except ValueError:
            issues.append(ValidationIssue("Unit", idx, code, "floor", "floor must be a positive integer"))
            continue

        seen_codes.add(code)
        cleaned.append(UnitRecord(unit_code=code, floor=floor, unit_type=unit_type, area_sqm=area))

    return cleaned, issues
