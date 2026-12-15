"""Data models for HOM migration records and validation errors."""

from dataclasses import dataclass
from decimal import Decimal
from typing import Optional


@dataclass
class ValidationIssue:
    entity: str
    row_number: int
    identifier: str
    field: str
    message: str


@dataclass
class UnitRecord:
    unit_code: str
    floor: int
    unit_type: str
    area_sqm: Decimal
    status: str = "EMPTY"


@dataclass
class UnitPartyRecord:
    unit_code: str
    role: str
    full_name: str
    national_id: Optional[str]
    phone: Optional[str]
    email: Optional[str]
    effective_from: str
    effective_to: Optional[str] = None


@dataclass
class HouseholdRecord:
    household_code: str
    unit_code: str
    head_full_name: str
    head_dob: str
    head_gender: str
    head_national_id: str
    head_phone: str
    head_email: Optional[str]
    move_in_date: str
    status: str = "ACTIVE"


@dataclass
class ResidentRecord:
    household_code: str
    full_name: str
    dob: str
    gender: str
    national_id: Optional[str]
    hometown: Optional[str]
    occupation: Optional[str]
    relationship_to_head: str
    residence_type: str
    lifecycle_status: str = "ACTIVE"


@dataclass
class TempRecord:
    national_id: str
    record_type: str  # TEMPORARY_RESIDENCE or TEMPORARY_ABSENCE
    start_date: str
    end_date: str
    reason: Optional[str] = None
