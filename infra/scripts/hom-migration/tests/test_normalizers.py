import sys
import unittest
from decimal import Decimal
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parents[1]))

from normalizers import (
    normalize_date,
    normalize_decimal,
    normalize_full_name,
    normalize_gender,
    normalize_national_id,
    normalize_phone,
    normalize_unit_code,
    normalize_unit_type,
)


class TestNormalizers(unittest.TestCase):
    def test_normalize_full_name(self):
        self.assertEqual(normalize_full_name("  nguyễn   văn an "), "Nguyễn Văn An")

    def test_normalize_unit_code(self):
        self.assertEqual(normalize_unit_code(" a 1205 "), "A1205")

    def test_normalize_phone(self):
        self.assertEqual(normalize_phone("0912.345.678"), "0912345678")
        self.assertEqual(normalize_phone("+84912345678"), "0912345678")
        self.assertEqual(normalize_phone("912345678"), "0912345678")

    def test_normalize_national_id(self):
        self.assertEqual(normalize_national_id("001-088-001234"), "001088001234")

    def test_normalize_date(self):
        self.assertEqual(normalize_date("12/05/1988"), "1988-05-12")
        self.assertEqual(normalize_date("1988-05-12"), "1988-05-12")
        self.assertIsNone(normalize_date("invalid"))

    def test_normalize_decimal(self):
        self.assertEqual(normalize_decimal("85,50"), Decimal("85.50"))
        self.assertEqual(normalize_decimal("92.5"), Decimal("92.50"))
        self.assertIsNone(normalize_decimal("abc"))

    def test_normalize_gender_and_unit_type(self):
        self.assertEqual(normalize_gender("Nữ"), "FEMALE")
        self.assertEqual(normalize_unit_type("CĂN HỘ"), "APARTMENT")
        self.assertEqual(normalize_unit_type("KIOT"), "KIOSK")


if __name__ == "__main__":
    unittest.main()
