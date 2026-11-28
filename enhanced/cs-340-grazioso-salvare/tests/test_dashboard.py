from unittest import mock

import pytest

dash = pytest.importorskip("dash")

from dashboard import app as dashboard  # noqa: E402
from grazioso.crud import AnimalShelter, ShelterDatabaseError  # noqa: E402

FILTER = {"filter-type.value"}
PAGE = {"datatable-id.page_current"}
SORT = {"datatable-id.sort_by"}


def callbacks(app):
    """Map each callback's first output id to the Python function behind it."""
    found = {}
    for key, entry in app.callback_map.items():
        output_id = key.strip(".").split(".")[0]
        found.setdefault(output_id, entry["callback"].__wrapped__)
    return found


@pytest.fixture
def app(loaded_shelter):
    return dashboard.create_app(loaded_shelter)


def test_water_rescue_first_page(loaded_shelter):
    rows, pages, page, selected = dashboard.table_view(loaded_shelter, "water", 0, [], FILTER)
    assert len(rows) == 10 and pages == 2 and page == 0 and selected == [0]
    assert "_id" not in rows[0] and set(rows[0]) <= set(dashboard.COLUMNS)


def test_second_page_has_the_rest(loaded_shelter):
    first, *_ = dashboard.table_view(loaded_shelter, "water", 0, [], PAGE)
    second, _, page, _ = dashboard.table_view(loaded_shelter, "water", 1, [], PAGE)
    assert page == 1 and len(second) == 7
    ids = [(r["animal_id"], r["datetime"]) for r in first + second]
    assert len(set(ids)) == 17 and ids == sorted(ids)


def test_new_filter_or_sort_returns_to_first_page(loaded_shelter):
    assert dashboard.table_view(loaded_shelter, "reset", 5, [], FILTER)[2] == 0
    assert dashboard.table_view(loaded_shelter, "reset", 5, [], SORT)[2] == 0
    assert dashboard.table_view(loaded_shelter, "reset", 5, [], PAGE)[2] == 5


def test_page_past_the_end_is_clamped(loaded_shelter):
    rows, pages, page, _ = dashboard.table_view(loaded_shelter, "mountain", 9, [], PAGE)
    assert pages == 1 and page == 0 and len(rows) == 5


def test_reset_reads_one_page_not_everything(loaded_shelter):
    with mock.patch.object(loaded_shelter, "read", wraps=loaded_shelter.read) as spy:
        rows, pages, *_ = dashboard.table_view(loaded_shelter, "reset", 3, [], PAGE)
    assert len(rows) == 10 and pages == 1000
    assert spy.call_args.kwargs["skip"] == 30 and spy.call_args.kwargs["limit"] == 10


def test_server_side_sort(loaded_shelter):
    sort_by = [{"column_id": "age_upon_outcome_in_weeks", "direction": "desc"}]
    rows, *_ = dashboard.table_view(loaded_shelter, "disaster", 0, sort_by, PAGE)
    ages = [r["age_upon_outcome_in_weeks"] for r in rows]
    assert ages == sorted(ages, reverse=True)


def test_sort_from_browser_is_not_trusted():
    spec = dashboard.sort_spec([{"column_id": "$where", "direction": "asc"},
                                {"column_id": "breed", "direction": "sideways"},
                                {"column_id": "name", "direction": "desc"}])
    assert spec == [("name", -1), ("animal_id", 1), ("datetime", 1)]


def test_summary(app):
    assert callbacks(app)["summary-id"]("water").startswith("17 matching animals")
    assert "9,999" in callbacks(app)["summary-id"]("reset")


def test_graph_uses_aggregation(app, loaded_shelter):
    with mock.patch.object(loaded_shelter, "aggregate", wraps=loaded_shelter.aggregate) as spy:
        (graph,) = callbacks(app)["graph-id"]("mountain")
    assert spy.call_args[0][0][1]["$group"]["_id"] == "$breed"
    assert sum(graph.figure.data[0]["values"]) == 5


def test_map_handles_bad_rows():
    assert "No data" in dashboard.map_children([], None)[0].children
    assert "no location" in dashboard.map_children([{"location_lat": None}], [0])[0].children
    (m,) = dashboard.map_children([{"location_lat": 30.1, "location_long": -97.2}], [7])
    assert m.children[1].position == [30.1, -97.2]


def test_database_down_shows_message(collection):
    shelter = AnimalShelter(collection=collection)
    app = dashboard.create_app(shelter)
    error = ShelterDatabaseError("count failed")
    with mock.patch.object(shelter, "count", side_effect=error), \
         mock.patch.object(shelter, "aggregate", side_effect=error):
        assert dashboard.table_view(shelter, "water", 0, [], FILTER) == ([], 1, 0, [])
        assert "unavailable" in callbacks(app)["summary-id"]("water")
        assert "unavailable" in callbacks(app)["graph-id"]("water")[0].children


# -- column filters typed in the table ------------------------------------------

def test_contains_filter_is_escaped_literal_text():
    query = dashboard.table_filter("{breed} contains St. Bernard")
    pattern = query["breed"]
    assert pattern.search("st. bernard rough mix") and not pattern.search("StX Bernard")


def test_numeric_range_filter():
    assert dashboard.table_filter(
        "{age_upon_outcome_in_weeks} > 20 && {age_upon_outcome_in_weeks} <= 100") == {
        "age_upon_outcome_in_weeks": {"$gt": 20.0, "$lte": 100.0}}


@pytest.mark.parametrize("text", [
    "{password} = x", "{breed} $where 1", "{breed} $regex .*", "{location_lat} = north",
    "{location_lat} contains 3", "{breed} contains a && {breed} = b", "junk",
    "{breed} contains " + "x" * 201,
])
def test_bad_or_hostile_filters_rejected(text):
    with pytest.raises(ValueError):
        dashboard.table_filter(text)


def test_filter_combines_with_rescue_type(loaded_shelter, csv_documents):
    text = "{age_upon_outcome_in_weeks} >= 100"
    rows, *_ = dashboard.table_view(loaded_shelter, "water", 0, [], {"datatable-id.filter_query"}, text)
    expected = [d for d in csv_documents if d["sex_upon_outcome"] == "Intact Female"
                and d["breed"] in ("Labrador Retriever Mix", "Chesapeake Bay Retriever", "Newfoundland")
                and 100 <= d["age_upon_outcome_in_weeks"] <= 156]
    assert 0 < len(rows) == len(expected) < 17


def test_contains_filter_finds_breed_case_insensitively(loaded_shelter, csv_documents):
    rows, pages, *_ = dashboard.table_view(loaded_shelter, "reset", 0, [], set(),
                                           "{breed} contains RETRIEVER")
    expected = sum("retriever" in d["breed"].lower() for d in csv_documents)
    assert expected > 10
    assert pages == -(-expected // 10) and all("Retriever" in r["breed"] for r in rows)


def test_chart_and_summary_follow_table_filter(app):
    text = "{breed} contains Labrador"
    (graph,) = callbacks(app)["graph-id"]("water", text)
    assert set(graph.figure.data[0]["labels"]) == {"Labrador Retriever Mix"}
    assert "matching animals" in callbacks(app)["summary-id"]("water", text)


def test_bad_filter_explained_not_crashed(app, loaded_shelter):
    assert "not understood" in callbacks(app)["summary-id"]("reset", "{breed} $where 1")
    assert dashboard.table_view(loaded_shelter, "reset", 0, [], set(), "junk") == ([], 1, 0, [])
