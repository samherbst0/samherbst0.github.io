from unittest import mock

import pytest
from pymongo.errors import OperationFailure, ServerSelectionTimeoutError

from grazioso.config import Settings
from grazioso.crud import AnimalShelter, ShelterDatabaseError
from grazioso.validation import ValidationError


# -- create ------------------------------------------------------------------

def test_create_and_read_back(shelter, dog):
    assert shelter.create(dog) is True
    assert shelter.read({"animal_id": "A999001"}) == [dog]


def test_read_hides_id_by_default(shelter, dog):
    shelter.create(dog)
    assert "_id" not in shelter.read({})[0]
    assert "_id" in shelter.read({}, projection={"breed": 1})[0]


def test_duplicate_outcome_returns_false(shelter, dog):
    assert shelter.create(dog) is True
    assert shelter.create(dict(dog, name="Copy")) is False
    assert shelter.count({}) == 1


def test_same_animal_can_have_a_second_outcome(shelter, dog):
    # 138 animals in the real data were returned and had a later outcome.
    assert shelter.create(dog) is True
    assert shelter.create(dict(dog, datetime="2026-11-20 09:30:00")) is True
    assert shelter.count({"animal_id": "A999001"}) == 2


def test_create_rejects_invalid_document(shelter, dog):
    dog["breed"] = {"$gt": ""}
    with pytest.raises(ValidationError):
        shelter.create(dog)
    assert shelter.count({}) == 0


def test_create_uses_configured_collection(collection, dog):
    # The original always wrote to database.animals, whatever COL was set to.
    other = collection.database["animals_test"]
    AnimalShelter(collection=other).create(dog)
    assert other.count_documents({}) == 1 and collection.count_documents({}) == 0


# -- read --------------------------------------------------------------------

def test_read_none_returns_empty_list(loaded_shelter):
    assert loaded_shelter.read(None) == []


def test_read_sort_and_limit(loaded_shelter):
    rows = loaded_shelter.read({"animal_type": "Dog"}, sort=[("animal_id", 1)], limit=3)
    ids = [r["animal_id"] for r in rows]
    assert len(ids) == 3 and ids == sorted(ids)


@pytest.mark.parametrize("limit", [-1, 10_001, "5"])
def test_read_bad_limit(loaded_shelter, limit):
    with pytest.raises(ValidationError):
        loaded_shelter.read({}, limit=limit)


def test_read_rejects_injection(loaded_shelter):
    with pytest.raises(ValidationError):
        loaded_shelter.read({"$where": "true"})


# -- update ------------------------------------------------------------------

def test_update_returns_modified_count(loaded_shelter):
    n = loaded_shelter.update({"breed": "Labrador Retriever Mix"}, {"outcome_subtype": "Reviewed"})
    assert n == loaded_shelter.count({"breed": "Labrador Retriever Mix"}) > 0


def test_update_one(loaded_shelter):
    assert loaded_shelter.update({"animal_type": "Dog"}, {"color": "Blue"}, many=False) == 1


def test_update_with_empty_filter_refused(loaded_shelter):
    with pytest.raises(ValidationError, match="every document"):
        loaded_shelter.update({}, {"outcome_type": "Euthanasia"})
    assert loaded_shelter.count({"outcome_type": "Euthanasia"}) < 10_000


@pytest.mark.parametrize("changes", [{"$unset": {"breed": ""}}, {"_id": 1}, {"owner": "x"}])
def test_update_rejects_unsafe_changes(loaded_shelter, changes):
    with pytest.raises(ValidationError):
        loaded_shelter.update({"animal_id": "A746874"}, changes)


def test_update_to_duplicate_id_refused(shelter, dog):
    shelter.create(dog)
    shelter.create(dict(dog, animal_id="A999002"))
    with pytest.raises(ValidationError, match="duplicate"):
        shelter.update({"animal_id": "A999002"}, {"animal_id": "A999001"})


# -- delete ------------------------------------------------------------------

def test_delete_with_filter(loaded_shelter):
    before = loaded_shelter.count({})
    assert loaded_shelter.delete({"animal_type": "Livestock"}) == 2
    assert loaded_shelter.count({}) == before - 2


def test_delete_one(loaded_shelter):
    assert loaded_shelter.delete({"animal_type": "Livestock"}, many=False) == 1


@pytest.mark.parametrize("query", [{}, {"$or": [{}]}])
def test_delete_everything_refused(loaded_shelter, query):
    # In the original, delete({}) erased every animal in the collection.
    with pytest.raises(ValidationError):
        loaded_shelter.delete(query)
    assert loaded_shelter.count({}) == 9_999


def test_delete_rejects_injection(loaded_shelter):
    with pytest.raises(ValidationError):
        loaded_shelter.delete({"animal_id": {"$ne": None, "$where": "1"}})
    assert loaded_shelter.count({}) == 9_999


# -- aggregate ---------------------------------------------------------------

@pytest.mark.parametrize("stage", [
    {"$out": "stolen"}, {"$merge": {"into": "x"}},
    {"$lookup": {"from": "system.users", "localField": "a", "foreignField": "b", "as": "c"}},
    {"$match": {"$where": "1"}}, {"$match": {}, "$limit": 1},
])
def test_aggregate_rejects_unsafe_stages(loaded_shelter, stage):
    with pytest.raises(ValidationError):
        loaded_shelter.aggregate([stage])


def test_aggregate_empty_pipeline(loaded_shelter):
    with pytest.raises(ValidationError):
        loaded_shelter.aggregate([])


# -- errors and connection ---------------------------------------------------

def test_database_errors_are_wrapped(collection):
    broken = mock.Mock(wraps=collection)
    broken.find.side_effect = ServerSelectionTimeoutError("host:27017 unreachable")
    broken.delete_many.side_effect = OperationFailure("not authorized on aac to execute command")
    shelter = AnimalShelter(collection=broken)
    with pytest.raises(ShelterDatabaseError, match="read failed"):
        shelter.read({})
    with pytest.raises(ShelterDatabaseError, match="delete failed"):
        shelter.delete({"animal_type": "Dog"})


def test_connects_with_settings_and_timeout():
    factory = mock.MagicMock()
    settings = Settings(uri="mongodb://u:secret@h:1/", db_name="aac", collection_name="animals")
    with AnimalShelter(settings=settings, client_factory=factory):
        pass
    factory.assert_called_once_with("mongodb://u:secret@h:1/",
                                    serverSelectionTimeoutMS=5000, appname="grazioso-salvare")
    factory.return_value.close.assert_called_once()


# -- paging and sorting --------------------------------------------------------

def test_read_page(loaded_shelter):
    rows, total = loaded_shelter.read_page({"animal_type": "Livestock"}, 0, 10)
    assert total == 2 and len(rows) == 2


def test_read_page_clamps_past_end(loaded_shelter):
    rows, total = loaded_shelter.read_page({}, 5000, 10, sort=[("animal_id", 1)])
    assert total == 9_999 and len(rows) == 9  # last page


@pytest.mark.parametrize("page, size", [(-1, 10), (0, 0), (0, 101), ("1", 10)])
def test_read_page_bad_arguments(loaded_shelter, page, size):
    with pytest.raises(ValidationError):
        loaded_shelter.read_page({}, page, size)


@pytest.mark.parametrize("sort", [[("$where", 1)], [("breed", 2)], [("breed", True)], ["breed"]])
def test_read_rejects_bad_sort(loaded_shelter, sort):
    with pytest.raises(ValidationError):
        loaded_shelter.read({}, sort=sort)
