import sys
import tempfile
import unittest
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parents[1]))

from migrate import run_pipeline


class TestMigrationPipeline(unittest.TestCase):
    def test_sample_pipeline_end_to_end(self):
        samples_dir = Path(__file__).resolve().parents[1] / "samples"
        with tempfile.TemporaryDirectory() as tmp:
            out_dir = Path(tmp)
            issues = run_pipeline(samples_dir, out_dir, generate_sql=True)

            # 2 invalid units (BAD_CODE, -10) + 1 duplicate active household (HH-DUP)
            self.assertEqual(len(issues), 3)
            self.assertTrue((out_dir / "units_clean.csv").exists())
            self.assertTrue((out_dir / "households_clean.csv").exists())
            self.assertTrue((out_dir / "residents_clean.csv").exists())
            self.assertTrue((out_dir / "validation_issues.csv").exists())
            self.assertTrue((out_dir / "hom_migration.sql").exists())

            sql_text = (out_dir / "hom_migration.sql").read_text(encoding="utf-8")
            self.assertIn("START TRANSACTION;", sql_text)
            self.assertIn("COMMIT;", sql_text)


if __name__ == "__main__":
    unittest.main()
