import sys
import unittest
from decimal import Decimal
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parents[1]))

from validators import (
    is_positive_area,
    is_valid_email,
    is_valid_national_id,
    is_valid_phone,
    is_valid_unit_code,
    validate_temp_duration,
)


class TestValidators(unittest.TestCase):
    def test_unit_code(self):
        self.assertTrue(is_valid_unit_code("0501"))
        self.assertTrue(is_valid_unit_code("A1205"))
        self.assertFalse(is_valid_unit_code("BAD_CODE"))

    def test_national_id(self):
        self.assertTrue(is_valid_national_id("001088001234"))
        self.assertTrue(is_valid_national_id("012345678"))
        self.assertFalse(is_valid_national_id("12345"))

    def test_phone_and_email(self):
        self.assertTrue(is_valid_phone("0912345678"))
        self.assertFalse(is_valid_phone("1234567890"))
        self.assertTrue(is_valid_email("an.nv@gmail.com"))
        self.assertTrue(is_valid_email(None))
        self.assertFalse(is_valid_email("invalid-email"))

    def test_area(self):
        self.assertTrue(is_positive_area(Decimal("85.50")))
        self.assertFalse(is_positive_area(Decimal("0")))
        self.assertFalse(is_positive_area(Decimal("-10")))

    def test_temp_duration(self):
        self.assertIsNone(validate_temp_duration("TEMPORARY_RESIDENCE", "2026-09-01", "2026-10-01"))
        self.assertIsNotNone(validate_temp_duration("TEMPORARY_RESIDENCE", "2026-09-01", "2026-09-15"))
        self.assertIsNone(validate_temp_duration("TEMPORARY_ABSENCE", "2026-09-01", "2026-12-15"))
        self.assertIsNotNone(validate_temp_duration("TEMPORARY_ABSENCE", "2026-09-01", "2026-10-01"))


if __name__ == "__main__":
    unittest.main()
