"""Normalization helpers for raw BQT Excel/CSV data."""

import re
from datetime import datetime
from decimal import Decimal, InvalidOperation
from typing import Optional


def normalize_whitespace(value: Optional[str]) -> str:
    """Trim and collapse multiple spaces into a single space."""
    if not value:
        return ""
    return re.sub(r"\s+", " ", value.strip())


def normalize_full_name(value: Optional[str]) -> str:
    """Normalize Vietnamese full name to Title Case."""
    cleaned = normalize_whitespace(value)
    return cleaned.title() if cleaned else ""


def normalize_unit_code(value: Optional[str]) -> str:
    """Normalize unit code by removing spaces and uppercasing."""
    if not value:
        return ""
    return re.sub(r"\s+", "", value.strip().upper())


def normalize_phone(value: Optional[str]) -> str:
    """Strip spaces, dots, and dashes from phone numbers; restore leading 0 if 9 digits."""
    if not value:
        return ""
    digits = re.sub(r"[\s.\-()]", "", value.strip())
    if digits.startswith("+84"):
        digits = "0" + digits[3:]
    elif len(digits) == 9 and digits.isdigit():
        digits = "0" + digits
    return digits


def normalize_national_id(value: Optional[str]) -> str:
    """Strip spaces and non-digit characters from CCCD/CMND."""
    if not value:
        return ""
    return re.sub(r"\D", "", value.strip())


def normalize_date(value: Optional[str]) -> Optional[str]:
    """Parse common date formats (dd/mm/yyyy, dd-mm-yyyy, yyyy-mm-dd) to ISO YYYY-MM-DD."""
    if not value:
        return None
    raw = value.strip()
    for fmt in ("%d/%m/%Y", "%d-%m-%Y", "%Y-%m-%d", "%Y/%m/%d"):
        try:
            return datetime.strptime(raw, fmt).strftime("%Y-%m-%d")
        except ValueError:
            continue
    return None


def normalize_decimal(value: Optional[str]) -> Optional[Decimal]:
    """Parse decimal string (supporting comma or dot) into Decimal."""
    if not value:
        return None
    raw = value.strip().replace(",", ".")
    try:
        return Decimal(raw).quantize(Decimal("0.01"))
    except (InvalidOperation, ValueError):
        return None


def normalize_gender(value: Optional[str]) -> str:
    """Map Vietnamese/English gender labels to MALE, FEMALE, or OTHER."""
    raw = normalize_whitespace(value).lower()
    if raw in {"nam", "male", "m"}:
        return "MALE"
    if raw in {"nữ", "nu", "female", "f"}:
        return "FEMALE"
    return "OTHER"


def normalize_unit_type(value: Optional[str]) -> str:
    """Map unit type labels to APARTMENT, PENTHOUSE, or KIOSK."""
    raw = normalize_whitespace(value).upper()
    if raw in {"CAN HO", "CĂN HỘ", "APARTMENT", "CH"}:
        return "APARTMENT"
    if raw in {"PENTHOUSE", "PH"}:
        return "PENTHOUSE"
    if raw in {"KIOSK", "KIOT", "KI-ỐT"}:
        return "KIOSK"
    return raw
