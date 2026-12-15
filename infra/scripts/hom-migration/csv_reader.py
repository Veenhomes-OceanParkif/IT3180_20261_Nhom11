"""CSV reader/writer utilities supporting UTF-8 and UTF-8 BOM."""

import csv
from pathlib import Path
from typing import Dict, List


def read_csv_rows(file_path: Path) -> List[Dict[str, str]]:
    """Read CSV file into a list of dictionaries, stripping BOM if present."""
    if not file_path.exists():
        return []
    with file_path.open("r", encoding="utf-8-sig", newline="") as f:
        reader = csv.DictReader(f)
        return [dict(row) for row in reader]


def write_csv_rows(file_path: Path, fieldnames: List[str], rows: List[Dict[str, object]]) -> None:
    """Write list of dictionaries to CSV file in UTF-8."""
    file_path.parent.mkdir(parents=True, exist_ok=True)
    with file_path.open("w", encoding="utf-8", newline="") as f:
        writer = csv.DictWriter(f, fieldnames=fieldnames)
        writer.writeheader()
        writer.writerows(rows)
