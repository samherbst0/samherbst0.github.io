import sys
from pathlib import Path

import mongomock
import pytest

ROOT = Path(__file__).resolve().parents[1]
sys.path.insert(0, str(ROOT))

from grazioso import admin  # noqa: E402
from grazioso.crud import AnimalShelter  # noqa: E402
from grazioso.importer import parse_csv  # noqa: E402

CSV = ROOT / "data" / "aac_shelter_outcomes.csv"


@pytest.fixture(scope="session")
def csv_documents():
    parsed = parse_csv(CSV)
    # One known bad row in the CS-340 sample: animal A749253's outcome date
    # is before its date of birth, so its age is -7 weeks. It is rejected.
    assert len(parsed.errors) == 1 and parsed.errors[0][0] == 8056
    assert "age_upon_outcome_in_weeks" in parsed.errors[0][1]
    return parsed.documents


@pytest.fixture
def collection():
    coll = mongomock.MongoClient()["aac"]["animals"]
    coll.create_indexes(admin.index_models())
    return coll


@pytest.fixture
def shelter(collection):
    return AnimalShelter(collection=collection)


@pytest.fixture
def loaded_shelter(csv_documents):
    # Load first, then build the indexes: mongomock checks a unique index on
    # every insert in Python, which is very slow for 9,999 single checks.
    coll = mongomock.MongoClient()["aac"]["animals"]
    coll.insert_many([dict(d) for d in csv_documents])
    coll.create_indexes(admin.index_models())
    return AnimalShelter(collection=coll)


@pytest.fixture
def dog():
    return {
        "animal_id": "A999001", "animal_type": "Dog", "breed": "Newfoundland",
        "name": "Bear", "sex_upon_outcome": "Intact Female", "color": "Black",
        "age_upon_outcome": "1 year", "age_upon_outcome_in_weeks": 60.0,
        "outcome_type": "Adoption", "location_lat": 30.5, "location_long": -97.6,
        "datetime": "2026-11-01 10:00:00",
    }
