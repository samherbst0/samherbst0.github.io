import csv
import io

import mongomock
import pytest

from grazioso import admin
from grazioso.importer import import_csv, load_documents, parse_rows

HEADER = ["1", "age_upon_outcome", "animal_id", "animal_type", "breed", "color",
          "date_of_birth", "datetime", "monthyear", "name", "outcome_subtype",
          "outcome_type", "sex_upon_outcome", "location_lat", "location_long",
          "age_upon_outcome_in_weeks"]
GOOD = ["1", "3 years", "A746874", "Cat", "Domestic Shorthair Mix", "Black/White",
        "2014-04-10", "2017-04-11 09:00:00", "2017-04-11T09:00:00", "", "SCRP",
        "Transfer", "Neutered Male", "30.5066578739455", "-97.3408780722188",
        "156.767857142857"]


def rows(*body):
    return [HEADER, *body]


# -- importer ----------------------------------------------------------------

def test_full_sample_file(csv_documents):
    assert len(csv_documents) == 9_999
    first = csv_documents[0]
    assert first["rec_num"] == 1 and "1" not in first
    assert isinstance(first["location_lat"], float)


def test_good_row():
    result = parse_rows(rows(GOOD))
    assert result.errors == [] and result.documents[0]["animal_id"] == "A746874"


@pytest.mark.parametrize("change, message", [
    ({13: "north"}, "could not convert"),
    ({13: "123.0"}, "between"),
    ({2: ""}, "animal_id is required"),
    ({3: "Dragon"}, "animal_type"),
])
def test_bad_rows_reported_with_line_numbers(change, message):
    bad = list(GOOD)
    for index, value in change.items():
        bad[index] = value
    result = parse_rows(rows(GOOD, bad))
    assert len(result.documents) == 1
    (line, text), = result.errors
    assert line == 3 and message in text


def test_short_row_and_duplicate_id():
    result = parse_rows(rows(GOOD, GOOD[:5], GOOD))
    assert [e[0] for e in result.errors] == [3, 4]
    assert "columns" in result.errors[0][1] and "already on line 2" in result.errors[1][1]


def test_unknown_column_and_empty_file():
    assert "unknown columns" in parse_rows([HEADER + ["ssn"]]).errors[0][1]
    assert parse_rows([]).errors == [(1, "file is empty")]


def test_nothing_loaded_when_any_row_is_bad(tmp_path):
    path = tmp_path / "animals.csv"
    bad = list(GOOD)
    bad[2] = "A1"
    bad[15] = "-5"
    with open(path, "w", newline="") as handle:
        csv.writer(handle).writerows(rows(GOOD, bad))
    coll = mongomock.MongoClient()["aac"]["animals"]
    inserted, errors = import_csv(coll, path)
    assert inserted == 0 and len(errors) == 1 and coll.count_documents({}) == 0
    inserted, _ = import_csv(coll, path, allow_errors=True)
    assert inserted == 1


def test_batches(csv_documents):
    coll = mongomock.MongoClient()["aac"]["animals"]
    assert load_documents(coll, csv_documents[:2500], batch_size=1000) == 2500


# -- admin: roles, users, validator, indexes ----------------------------------

def test_reader_role_can_only_find():
    cmd = admin.create_role_command(admin.READER_ROLE, "aac", "animals", admin.READER_ACTIONS)
    assert cmd == {"createRole": "aacDashboardReader", "roles": [], "privileges": [
        {"resource": {"db": "aac", "collection": "animals"}, "actions": ["find"]}]}


def test_editor_role_has_no_admin_actions():
    cmd = admin.create_role_command(admin.EDITOR_ROLE, "aac", "animals", admin.EDITOR_ACTIONS)
    (privilege,) = cmd["privileges"]
    assert privilege["resource"] == {"db": "aac", "collection": "animals"}  # never "" (all)
    assert set(privilege["actions"]) == {"find", "insert", "update", "remove"}
    for dangerous in ("dropCollection", "createIndex", "dropIndex", "collMod",
                      "createUser", "grantRole", "anyAction"):
        assert dangerous not in privilege["actions"]
    assert cmd["roles"] == []  # inherits nothing, such as readWrite or dbOwner


def test_update_commands_used_when_existing():
    assert "updateRole" in admin.create_role_command("r", "aac", "animals", ["find"], update=True)
    cmd = admin.create_user_command("aacdashboard", "pw", admin.READER_ROLE, "aac", update=True)
    assert cmd == {"updateUser": "aacdashboard", "pwd": "pw",
                   "roles": [{"role": "aacDashboardReader", "db": "aac"}]}


def test_ensure_functions_issue_the_right_commands():
    class FakeDb:
        name = "aac"

        def __init__(self, existing):
            self.existing, self.sent = existing, []

        def command(self, cmd):
            self.sent.append(cmd)
            key = next(iter(cmd))
            if key in ("rolesInfo", "usersInfo"):
                found = cmd[key] in self.existing
                return {"roles" if key == "rolesInfo" else "users": [{}] if found else []}
            return {"ok": 1}

    db = FakeDb(existing={"aacdashboard"})
    admin.ensure_role(db, admin.READER_ROLE, "animals", admin.READER_ACTIONS)
    admin.ensure_user(db, "aacdashboard", "pw", admin.READER_ROLE)
    assert "createRole" in db.sent[1] and "updateUser" in db.sent[3]


def test_validator_command_is_strict():
    cmd = admin.validator_command("animals")
    assert cmd["collMod"] == "animals" and "$jsonSchema" in cmd["validator"]
    assert cmd["validationLevel"] == "strict" and cmd["validationAction"] == "error"


def test_indexes_created(collection):
    info = collection.index_information()
    assert list(info["rescue_sex_breed_age"]["key"]) == [
        ("sex_upon_outcome", 1), ("breed", 1), ("age_upon_outcome_in_weeks", 1)]
    assert list(info["animal_outcome_unique"]["key"]) == [("animal_id", 1), ("datetime", 1)]
    assert info["animal_outcome_unique"]["unique"] is True
