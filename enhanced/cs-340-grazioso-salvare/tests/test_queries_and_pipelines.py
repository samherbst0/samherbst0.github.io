from collections import Counter

import pytest

from grazioso.pipelines import breed_distribution, outcome_summary
from grazioso.queries import RESCUE_INDEX_KEYS, RESCUE_TYPES, RESET, rescue_query

# Counts in the CS-340 sample, checked independently with pandas on the raw CSV.
EXPECTED = {"water": 17, "mountain": 5, "disaster": 4}


@pytest.mark.parametrize("key, expected", EXPECTED.items())
def test_rescue_counts(loaded_shelter, key, expected):
    assert loaded_shelter.count(rescue_query(key)) == expected


@pytest.mark.parametrize("key", list(RESCUE_TYPES))
def test_every_result_meets_the_rescue_criteria(loaded_shelter, key):
    r = RESCUE_TYPES[key]
    rows = loaded_shelter.read(rescue_query(key))
    assert rows
    for a in rows:
        assert a["breed"] in r.breeds and a["sex_upon_outcome"] == r.sex
        assert r.min_weeks <= a["age_upon_outcome_in_weeks"] <= r.max_weeks


@pytest.mark.parametrize("key", list(RESCUE_TYPES))
def test_no_matching_animal_is_missed(csv_documents, loaded_shelter, key):
    r = RESCUE_TYPES[key]
    expected = {d["animal_id"] for d in csv_documents
                if d["breed"] in r.breeds and d["sex_upon_outcome"] == r.sex
                and r.min_weeks <= d["age_upon_outcome_in_weeks"] <= r.max_weeks}
    assert {a["animal_id"] for a in loaded_shelter.read(rescue_query(key))} == expected


def test_reset_returns_everything(loaded_shelter):
    assert rescue_query(RESET) == {}
    assert len(loaded_shelter.read(rescue_query(RESET))) == 9_999


def test_unknown_rescue_type():
    with pytest.raises(ValueError):
        rescue_query("space")


def test_index_follows_equality_then_range():
    fields = [f for f, _ in RESCUE_INDEX_KEYS]
    assert fields == ["sex_upon_outcome", "breed", "age_upon_outcome_in_weeks"]
    for r in RESCUE_TYPES.values():  # the index covers every field each query uses
        assert set(r.query()) == set(fields)


# -- aggregation ---------------------------------------------------------------

def _expected_top(docs, n):
    counts = Counter(d["breed"] for d in docs)
    return [{"breed": b, "count": c}
            for b, c in sorted(counts.items(), key=lambda kv: (-kv[1], kv[0]))[:n]]


def test_breed_distribution_matches_python_count(loaded_shelter, csv_documents):
    assert loaded_shelter.aggregate(breed_distribution({}, 10)) == _expected_top(csv_documents, 10)


@pytest.mark.parametrize("key", list(RESCUE_TYPES))
def test_breed_distribution_for_rescue(loaded_shelter, key):
    rows = loaded_shelter.aggregate(breed_distribution(rescue_query(key)))
    assert sum(r["count"] for r in rows) == EXPECTED[key]
    assert [r["count"] for r in rows] == sorted((r["count"] for r in rows), reverse=True)


@pytest.mark.parametrize("top_n", [0, 101, "10", True])
def test_breed_distribution_bad_top_n(top_n):
    with pytest.raises(ValueError):
        breed_distribution({}, top_n)


def test_outcome_summary_adds_up(loaded_shelter, csv_documents):
    rows = loaded_shelter.aggregate(outcome_summary({}))
    assert sum(r["count"] for r in rows) == 9_999
    adoption = next(r for r in rows if r["outcome_type"] == "Adoption")
    ages = [d["age_upon_outcome_in_weeks"] for d in csv_documents if d["outcome_type"] == "Adoption"]
    assert adoption["count"] == len(ages)
    assert adoption["avg_age_weeks"] == pytest.approx(sum(ages) / len(ages))
