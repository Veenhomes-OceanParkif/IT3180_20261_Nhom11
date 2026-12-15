"""Validation rules and constants for BlueMoon HOM data migration."""

import re

# Unit code: 4 digits (e.g., 0501) or building prefix + digits (e.g., A1205)
UNIT_CODE_REGEX = re.compile(r"^(?:[A-Za-z]{1,2})?\d{4}$")

# Vietnamese Citizen ID: 12 digits (CCCD) or 9 digits (CMND)
CCCD_REGEX = re.compile(r"^\d{12}$")
CMND_REGEX = re.compile(r"^\d{9}$")

# Vietnamese Phone Number: 10 digits starting with 0
PHONE_REGEX = re.compile(r"^0\d{9}$")

# Basic email validation
EMAIL_REGEX = re.compile(r"^[^@\s]+@[^@\s]+\.[^@\s]+$")

VALID_UNIT_TYPES = {"APARTMENT", "PENTHOUSE", "KIOSK"}
VALID_UNIT_STATUSES = {"EMPTY", "OCCUPIED"}

VALID_PARTY_ROLES = {"OWNER", "TENANT_REPRESENTATIVE"}

VALID_GENDERS = {"MALE", "FEMALE", "OTHER"}
VALID_RESIDENCE_TYPES = {
    "PERMANENT_RESIDENCE",
    "TEMPORARY_RESIDENCE",
    "TEMPORARY_ABSENCE",
}
VALID_LIFECYCLE_STATUSES = {"ACTIVE", "MOVED_OUT", "DECEASED"}

MIN_TEMP_RESIDENCE_DAYS = 30
MIN_TEMP_ABSENCE_DAYS = 91  # > 3 months
