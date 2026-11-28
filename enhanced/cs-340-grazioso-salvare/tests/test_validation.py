import math

import pytest
from bson import ObjectId

from grazioso.queries import RESCUE_TYPES
from grazioso.validation import (FIELDS, REQUIRED_FIELDS, ValidationError, equality_filter,
                                 json_schema, safe_filter, safe_update, validate_animal)


# -- documents ---------------------------------------------------------------

def test_valid_animal_passes(dog):
    assert validate_animal(dog) == dog


def test_int_age_stored_as_float(dog):
    dog["age_upon_outcome_in_weeks"] = 60
    assert isinstance(validate_animal(dog)["age_upon_outcome_in_weeks"], float)


@pytest.mark.parametrize("field", REQUIRED_FIELDS)
def test_required_fields(dog, field):
    del dog[field]
    with pytest.raises(ValidationError, match=field):
        validate_animal(dog)


@pytest.mark.parametrize("bad, message", [
    ({"owner_ssn": "x"}, "unknown field"),
    ({"$where": "1"}, "not allowed"),
    ({"a.b": "x"}, "not allowed"),
    ({"_id": "x"}, "_id"),
    ({"location_lat": 95.0}, "between"),
    ({"location_long": "far"}, "number"),
    ({"age_upon_outcome_in_weeks": -1.0}, "between"),
    ({"age_upon_outcome_in_weeks": math.nan}, "finite"),
    ({"age_upon_outcome_in_weeks": True}, "number"),
    ({"name": "x" * 201}, "longer"),
    ({"breed": {"$gt": ""}}, "text"),
    ({"animal_type": "Dragon"}, "animal_type"),
    ({"animal_id": "   "}, "required"),
])
def test_invalid_animals_rejected(dog, bad, message):
    dog.update(bad)
    with pytest.raises(ValidationError, match=message):
        validate_animal(dog)


@pytest.mark.parametrize("value", [None, {}, [], "dog"])
def test_non_dictionary_rejected(value):
    with pytest.raises(ValidationError):
        validate_animal(value)


def test_json_schema_matches_python_rules():
    schema = json_schema()["$jsonSchema"]
    assert schema["required"] == list(REQUIRED_FIELDS)
    assert schema["additionalProperties"] is False
    assert set(schema["properties"]) == set(FIELDS) | {"_id"}
    assert schema["properties"]["location_lat"]["minimum"] == -90.0
    assert "Dog" in schema["properties"]["animal_type"]["enum"]


# -- filters -----------------------------------------------------------------

@pytest.mark.parametrize("key", list(RESCUE_TYPES))
def test_rescue_queries_are_safe(key):
    query = RESCUE_TYPES[key].query()
    assert safe_filter(query) == query


def test_logical_and_id_filters_allowed():
    assert safe_filter({"$or": [{"breed": "Beagle"}, {"name": "Bear"}]})
    assert safe_filter({"_id": ObjectId()})
    assert safe_filter({}) == {}


@pytest.mark.parametrize("query", [
    {"$where": "sleep(5000) || true"},                         # server-side JavaScript
    {"$expr": {"$gt": ["$location_lat", 0]}},
    {"name": {"$regex": "(a+)+$"}},                            # catastrophic backtracking
    {"name": {"$where": "1"}},
    {"breed": {"$in": [{"$gt": ""}]}},                         # operator hidden inside $in
    {"breed": {"$in": "Beagle"}},
    {"breed": {"$in": ["x"] * 51}},
    {"breed": {"$eq": {"$ne": None}}},
    {"breed": {}},
    {"password": "x"},                                         # field not in the collection
    {"breed.x": "x"},
    {"$or": []},
    {"$or": [{}]},
    {"$or": [{"$where": "1"}]},
    {"$and": [{"$and": [{"$and": [{"$and": [{"$and": [{"$and": [{"breed": "x"}]}]}]}]}]}]},
    "breed = 'x'",
    [("breed", "x")],
])
def test_unsafe_filters_rejected(query):
    with pytest.raises(ValidationError):
        safe_filter(query)


def test_equality_filter_blocks_operators_from_user_input():
    assert equality_filter({"breed": "Beagle"}) == {"breed": "Beagle"}
    # Classic injection: a user-supplied value that is really an operator.
    with pytest.raises(ValidationError):
        equality_filter({"name": {"$ne": None}})
    with pytest.raises(ValidationError):
        equality_filter({"$where": "1"})


# -- updates -----------------------------------------------------------------

def test_valid_update():
    assert safe_update({"outcome_type": "Adoption", "location_lat": 30}) == {
        "outcome_type": "Adoption", "location_lat": 30.0}


@pytest.mark.parametrize("update", [
    {}, None, {"$set": {"name": "x"}}, {"_id": "x"}, {"nickname": "x"},
    {"name": {"$rename": "x"}}, {"breed": ""}, {"animal_type": "Dragon"},
    {"location_lat": 1000.0},
])
def test_unsafe_updates_rejected(update):
    with pytest.raises(ValidationError):
        safe_update(update)


# -- literal patterns for "contains" filters ------------------------------------

def test_contains_pattern_passes_safe_filter():
    from grazioso.validation import contains_pattern
    assert safe_filter({"breed": contains_pattern("(a+)+$")})


@pytest.mark.parametrize("pattern", [r"(a+)+$", r"a.*", r"^Lab", r"[A-Z]"])
def test_hand_written_patterns_rejected(pattern):
    import re
    with pytest.raises(ValidationError):
        safe_filter({"breed": re.compile(pattern)})


def test_pattern_flags_limited():
    import re
    with pytest.raises(ValidationError):
        safe_filter({"breed": re.compile("abc", re.MULTILINE)})
