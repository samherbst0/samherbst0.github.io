"""Load the Austin Animal Center outcomes CSV with type checks.

In CS-340 the data was loaded with ``mongoimport --headerline``, which stores
the unnamed first column under the field name "1" and guesses each value's
type. This loader names that column ``rec_num``, converts numbers
explicitly, validates every row with ``validate_animal``, and reports bad
rows by line number instead of loading them.
"""

from __future__ import annotations

import csv
from dataclasses import dataclass, field
from pathlib import Path
from typing import Any, Dict, Iterable, List, Optional, Tuple, Union

from .validation import FIELDS, ValidationError, validate_animal

HEADER_RENAMES = {"1": "rec_num", "": "rec_num"}
BATCH_SIZE = 1000


@dataclass
class ImportResult:
    documents: List[Dict[str, Any]] = field(default_factory=list)
    errors: List[Tuple[int, str]] = field(default_factory=list)  # (line, message)


def _convert(name: str, text: str) -> Any:
    bson_type = FIELDS[name][0]
    if bson_type == "int":
        return int(text)
    if bson_type == "double":
        return float(text)
    return text


def parse_rows(rows: Iterable[List[str]]) -> ImportResult:
    """Parse CSV rows (header first). Line numbers in errors are 1-based."""
    result = ImportResult()
    iterator = iter(rows)
    try:
        header = [HEADER_RENAMES.get(h.strip(), h.strip()) for h in next(iterator)]
    except StopIteration:
        result.errors.append((1, "file is empty"))
        return result
    unknown = [h for h in header if h not in FIELDS]
    if unknown:
        result.errors.append((1, f"unknown columns: {', '.join(unknown)}"))
        return result

    seen: Dict[Tuple[str, str], int] = {}
    for line_no, row in enumerate(iterator, start=2):
        if not any(cell.strip() for cell in row):
            continue  # blank line
        if len(row) != len(header):
            result.errors.append((line_no, f"expected {len(header)} columns, found {len(row)}"))
            continue
        try:
            doc = {name: _convert(name, value.strip()) for name, value in zip(header, row)}
            doc = validate_animal(doc)
        except (ValueError, ValidationError) as exc:
            result.errors.append((line_no, str(exc)))
            continue
        key = (doc["animal_id"], doc["datetime"])
        first = seen.get(key)
        if first is not None:
            result.errors.append((line_no, f"outcome {key[0]} at {key[1]} already on line {first}"))
            continue
        seen[key] = line_no
        result.documents.append(doc)
    return result


def parse_csv(path: Union[str, Path]) -> ImportResult:
    with open(path, newline="", encoding="utf-8") as handle:
        return parse_rows(csv.reader(handle))


def load_documents(collection: Any, documents: List[Dict[str, Any]],
                   batch_size: int = BATCH_SIZE) -> int:
    """Insert ``documents`` in batches. Returns the number inserted."""
    inserted = 0
    for start in range(0, len(documents), batch_size):
        batch = [dict(d) for d in documents[start:start + batch_size]]
        inserted += len(collection.insert_many(batch, ordered=True).inserted_ids)
    return inserted


def import_csv(collection: Any, path: Union[str, Path],
               allow_errors: bool = False) -> Tuple[int, List[Tuple[int, str]]]:
    """Parse and load ``path``. Nothing is loaded if any row is bad, unless
    ``allow_errors`` is True, in which case only the good rows are loaded."""
    parsed = parse_csv(path)
    if parsed.errors and not allow_errors:
        return 0, parsed.errors
    return load_documents(collection, parsed.documents), parsed.errors
