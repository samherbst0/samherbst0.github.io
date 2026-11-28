"""Field whitelist, document validation, and query/update guards.

One table, ``FIELDS``, describes every field an animal document may have. It
drives three things so they cannot drift apart:

* ``validate_animal``  checks a document in Python before it is inserted.
* ``json_schema``      builds the MongoDB ``$jsonSchema`` validator, so the
                       database rejects bad documents even from other clients.
* ``safe_filter`` / ``safe_update``  only allow whitelisted field names.

Why the guards matter
---------------------
The original ``read``, ``update`` and ``delete`` methods passed any dictionary
straight to MongoDB. That allowed two kinds of damage:

1. ``delete({})`` matches every document, so one empty filter erased the
   whole collection. ``update({}, ...)`` changed every document.
2. Operator injection. If any part of a filter comes from user input, a value
   such as ``{"$ne": None}`` or a key such as ``$where`` (server-side
   JavaScript) changes what the query means. ``safe_filter`` allows only a
   short list of comparison and logical operators, and ``equality_filter``
   allows only plain values, for input that comes from users.
"""

from __future__ import annotations

import math
import numbers
import re
from typing import Any, Dict, Mapping, Tuple

MAX_STRING_LENGTH = 200
MAX_FILTER_DEPTH = 4
MAX_IN_VALUES = 50

# field name -> (bson type, python types, required)
FIELDS: Dict[str, Tuple[str, Tuple[type, ...], bool]] = {
    "rec_num":                   ("int",    (int,),        False),
    "age_upon_outcome":          ("string", (str,),        False),
    "animal_id":                 ("string", (str,),        True),
    "animal_type":               ("string", (str,),        True),
    "breed":                     ("string", (str,),        True),
    "color":                     ("string", (str,),        False),
    "date_of_birth":             ("string", (str,),        False),
    "datetime":                  ("string", (str,),        True),
    "monthyear":                 ("string", (str,),        False),
    "name":                      ("string", (str,),        False),
    "outcome_subtype":           ("string", (str,),        False),
    "outcome_type":              ("string", (str,),        False),
    "sex_upon_outcome":          ("string", (str,),        False),
    "location_lat":              ("double", (int, float),  False),
    "location_long":             ("double", (int, float),  False),
    "age_upon_outcome_in_weeks": ("double", (int, float),  False),
}

REQUIRED_FIELDS = tuple(name for name, (_, _, req) in FIELDS.items() if req)
NUMERIC_RANGES = {
    "location_lat": (-90.0, 90.0),
    "location_long": (-180.0, 180.0),
    "age_upon_outcome_in_weeks": (0.0, 52.0 * 40),  # 40 years
    "rec_num": (0, 10**9),
}
ANIMAL_TYPES = ("Dog", "Cat", "Bird", "Livestock", "Other")

COMPARISON_OPERATORS = frozenset({"$eq", "$ne", "$gt", "$gte", "$lt", "$lte", "$in", "$nin"})
LOGICAL_OPERATORS = frozenset({"$and", "$or"})
# Filters may also match on _id (for example, to update one document).
FILTER_FIELDS = frozenset(FIELDS) | {"_id"}


class ValidationError(ValueError):
    """Raised when a document, filter, or update is not allowed."""


# --------------------------------------------------------------------------
# Documents
# --------------------------------------------------------------------------

def _check_key(key: Any, where: str) -> None:
    if not isinstance(key, str) or not key:
        raise ValidationError(f"{where}: field names must be non-empty strings")
    if key.startswith("$") or "." in key or "\x00" in key:
        raise ValidationError(f"{where}: field name {key!r} is not allowed")


def _is_number(value: Any) -> bool:
    return isinstance(value, numbers.Real) and not isinstance(value, bool)


def _check_value(name: str, value: Any) -> Any:
    bson_type, py_types, _ = FIELDS[name]
    if bson_type in ("double", "int"):
        if not _is_number(value) or (bson_type == "int" and not isinstance(value, int)):
            raise ValidationError(f"{name} must be a number")
        if isinstance(value, float) and not math.isfinite(value):
            raise ValidationError(f"{name} must be a finite number")
        low, high = NUMERIC_RANGES.get(name, (-math.inf, math.inf))
        if not low <= value <= high:
            raise ValidationError(f"{name} must be between {low} and {high}")
        return float(value) if bson_type == "double" else int(value)
    if not isinstance(value, py_types):
        raise ValidationError(f"{name} must be text")
    if len(value) > MAX_STRING_LENGTH:
        raise ValidationError(f"{name} is longer than {MAX_STRING_LENGTH} characters")
    return value


def validate_animal(doc: Any) -> Dict[str, Any]:
    """Return a clean copy of ``doc`` or raise ValidationError."""
    if not isinstance(doc, Mapping) or not doc:
        raise ValidationError("animal must be a non-empty dictionary")
    clean: Dict[str, Any] = {}
    for key, value in doc.items():
        _check_key(key, "animal")
        if key == "_id":
            raise ValidationError("_id is assigned by the database")
        if key not in FIELDS:
            raise ValidationError(f"unknown field {key!r}")
        clean[key] = _check_value(key, value)
    for name in REQUIRED_FIELDS:
        if not str(clean.get(name, "")).strip():
            raise ValidationError(f"{name} is required")
    if clean["animal_type"] not in ANIMAL_TYPES:
        raise ValidationError(f"animal_type must be one of {', '.join(ANIMAL_TYPES)}")
    return clean


def json_schema() -> Dict[str, Any]:
    """MongoDB $jsonSchema validator built from FIELDS."""
    properties: Dict[str, Any] = {"_id": {"bsonType": "objectId"}}
    for name, (bson_type, _, _) in FIELDS.items():
        if bson_type == "double":
            prop: Dict[str, Any] = {"bsonType": ["double", "int", "long"]}
        elif bson_type == "int":
            prop = {"bsonType": ["int", "long"]}
        else:
            prop = {"bsonType": "string", "maxLength": MAX_STRING_LENGTH}
        if name in NUMERIC_RANGES:
            prop["minimum"], prop["maximum"] = NUMERIC_RANGES[name]
        properties[name] = prop
    properties["animal_type"]["enum"] = list(ANIMAL_TYPES)
    return {"$jsonSchema": {
        "bsonType": "object",
        "required": list(REQUIRED_FIELDS),
        "additionalProperties": False,
        "properties": properties,
    }}


# --------------------------------------------------------------------------
# Filters and updates
# --------------------------------------------------------------------------

def _is_scalar(value: Any) -> bool:
    if value is None or isinstance(value, (str, bool)):
        return not isinstance(value, str) or len(value) <= MAX_STRING_LENGTH
    if _is_number(value):
        return not (isinstance(value, float) and not math.isfinite(value))
    # bson ObjectId, for _id lookups; imported lazily so validation has no
    # hard dependency on pymongo.
    return type(value).__name__ == "ObjectId"


_ALLOWED_PATTERN_FLAGS = re.IGNORECASE | re.UNICODE


def _is_literal_pattern(value: Any) -> bool:
    """True for a compiled pattern that only matches literal text.

    The check re-escapes the unescaped text and compares: any unescaped
    regex character (``.*+?()[]{}|^$``) makes them differ. Literal text
    cannot cause catastrophic backtracking, and JSON input can never
    produce a compiled pattern, so only code such as ``contains_pattern``
    can pass one.
    """
    if not isinstance(value, re.Pattern) or not isinstance(value.pattern, str):
        return False
    if value.flags & ~_ALLOWED_PATTERN_FLAGS or len(value.pattern) > 2 * MAX_STRING_LENGTH:
        return False
    text = re.sub(r"\\(.)", r"\1", value.pattern, flags=re.DOTALL)
    return re.escape(text) == value.pattern


def _check_operand(field_name: str, op: str, operand: Any) -> None:
    if op in ("$in", "$nin"):
        if not isinstance(operand, (list, tuple)) or len(operand) > MAX_IN_VALUES:
            raise ValidationError(f"{field_name}: {op} needs a list of at most {MAX_IN_VALUES} values")
        if not all(_is_scalar(v) for v in operand):
            raise ValidationError(f"{field_name}: {op} values must be plain values")
    elif not _is_scalar(operand):
        raise ValidationError(f"{field_name}: {op} value must be a plain value")


def safe_filter(query: Any, _depth: int = 0) -> Dict[str, Any]:
    """Return ``query`` if it uses only whitelisted fields and operators.

    Allowed: whitelisted field names; plain values; the comparison operators
    in COMPARISON_OPERATORS; ``$and`` / ``$or`` lists of safe filters.
    Rejected: everything else, including $where, $expr, $regex, $function,
    nested documents as values, and unknown fields.
    """
    if _depth > MAX_FILTER_DEPTH:
        raise ValidationError("filter is nested too deeply")
    if not isinstance(query, Mapping):
        raise ValidationError("filter must be a dictionary")
    for key, value in query.items():
        if key in LOGICAL_OPERATORS:
            if not isinstance(value, (list, tuple)) or not value:
                raise ValidationError(f"{key} needs a non-empty list")
            for part in value:
                if not part:
                    raise ValidationError(f"{key} cannot contain an empty filter")
                safe_filter(part, _depth + 1)
            continue
        if not isinstance(key, str) or key.startswith("$"):
            raise ValidationError(f"operator {key!r} is not allowed")
        _check_key(key, "filter")
        if key not in FILTER_FIELDS:
            raise ValidationError(f"unknown field {key!r}")
        if isinstance(value, Mapping):
            if not value:
                raise ValidationError(f"{key}: empty condition")
            for op, operand in value.items():
                if op not in COMPARISON_OPERATORS:
                    raise ValidationError(f"{key}: operator {op!r} is not allowed")
                _check_operand(key, op, operand)
        elif not (_is_scalar(value) or _is_literal_pattern(value)):
            raise ValidationError(f"{key}: value must be a plain value")
    return dict(query)


def contains_pattern(text: str) -> "re.Pattern[str]":
    """Case-insensitive 'contains' match for ``text``, with every regex
    character escaped. Used for the dashboard's column filters; $regex
    written by hand is still rejected by safe_filter."""
    if not isinstance(text, str) or not text or len(text) > MAX_STRING_LENGTH:
        raise ValidationError("search text must be 1 to 200 characters")
    return re.compile(re.escape(text), re.IGNORECASE)


def equality_filter(values: Mapping[str, Any]) -> Dict[str, Any]:
    """Build a filter from untrusted input: whitelisted fields, plain values only.

    Use this for anything typed by a user. ``{"name": {"$ne": None}}`` is
    rejected here even though $ne is a valid operator for code-built filters.
    """
    if not isinstance(values, Mapping):
        raise ValidationError("filter must be a dictionary")
    out: Dict[str, Any] = {}
    for key, value in values.items():
        _check_key(key, "filter")
        if key not in FILTER_FIELDS:
            raise ValidationError(f"unknown field {key!r}")
        if not _is_scalar(value):
            raise ValidationError(f"{key}: value must be a plain value")
        out[key] = value
    return out


def safe_update(update_data: Any) -> Dict[str, Any]:
    """Return a ``$set`` body with whitelisted, type-checked fields."""
    if not isinstance(update_data, Mapping) or not update_data:
        raise ValidationError("update must be a non-empty dictionary")
    clean: Dict[str, Any] = {}
    for key, value in update_data.items():
        _check_key(key, "update")
        if key == "_id":
            raise ValidationError("_id cannot be changed")
        if key not in FIELDS:
            raise ValidationError(f"unknown field {key!r}")
        clean[key] = _check_value(key, value)
        if key in REQUIRED_FIELDS and not str(clean[key]).strip():
            raise ValidationError(f"{key} cannot be blank")
    if "animal_type" in clean and clean["animal_type"] not in ANIMAL_TYPES:
        raise ValidationError(f"animal_type must be one of {', '.join(ANIMAL_TYPES)}")
    return clean
