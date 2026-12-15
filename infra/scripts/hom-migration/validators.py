"""Business rule validators for BlueMoon HOM migration."""

from datetime import datetime
from decimal import Decimal
from typing import Optional

from config import (
    CCCD_REGEX,
    CMND_REGEX,
    EMAIL_REGEX,
    MIN_TEMP_ABSENCE_DAYS,
    MIN_TEMP_RESIDENCE_DAYS,
    PHONE_REGEX,
    UNIT_CODE_REGEX,
)


def is_valid_unit_code(code: str) -> bool:
    return bool(code and UNIT_CODE_REGEX.match(code))


def is_valid_national_id(national_id: str) -> bool:
    if not national_id:
        return False
    return bool(CCCD_REGEX.match(national_id) or CMND_REGEX.match(national_id))


def is_valid_phone(phone: str) -> bool:
    return bool(phone and PHONE_REGEX.match(phone))


def is_valid_email(email: Optional[str]) -> bool:
    if not email:
        return True  # Optional field
    return bool(EMAIL_REGEX.match(email))


def is_positive_area(area: Optional[Decimal]) -> bool:
    return area is not None and area > Decimal("0")


def is_not_future_date(iso_date: Optional[str]) -> bool:
    if not iso_date:
        return False
    try:
        parsed = datetime.strptime(iso_date, "%Y-%m-%d").date()
        return parsed <= datetime.today().date()
    except ValueError:
        return False


def validate_temp_duration(
    record_type: str, start_iso: Optional[str], end_iso: Optional[str]
) -> Optional[str]:
    """Validate temporary residence (>= 30 days) and absence (> 3 months)."""
    if not start_iso or not end_iso:
        return "Missing start_date or end_date"
    try:
        start = datetime.strptime(start_iso, "%Y-%m-%d").date()
        end = datetime.strptime(end_iso, "%Y-%m-%d").date()
    except ValueError:
        return "Invalid date format"

    if end <= start:
        return "end_date must be after start_date"

    days = (end - start).days
    if record_type == "TEMPORARY_RESIDENCE" and days < MIN_TEMP_RESIDENCE_DAYS:
        return f"Temporary residence must be at least {MIN_TEMP_RESIDENCE_DAYS} days (got {days})"
    if record_type == "TEMPORARY_ABSENCE" and days < MIN_TEMP_ABSENCE_DAYS:
        return f"Temporary absence must be more than 3 months / {MIN_TEMP_ABSENCE_DAYS} days (got {days})"
    return None
