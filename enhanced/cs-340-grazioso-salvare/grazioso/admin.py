"""Schema validator, indexes, and least-privilege roles and users.

In CS-340 the dashboard connected as ``aacuser``, an account with readWrite
on the whole aac database, even though the dashboard only ever reads. This
module creates two narrower accounts:

==================  ======================  ==================================
User                Role                    Can do (aac.animals only)
==================  ======================  ==================================
aacdashboard        aacDashboardReader      find
aaceditor           aacShelterEditor        find, insert, update, remove
==================  ======================  ==================================

Neither role can drop the collection, change indexes or the validator,
read other collections, or manage users. Those tasks use a separate
administrator account that only the setup scripts read (AAC_ADMIN_*).

The ``*_command`` functions only build command documents, so they can be
unit-tested without a server. The ``ensure_*`` functions run them and are
safe to run more than once.
"""

from __future__ import annotations

from typing import Any, Dict, List

from .queries import (OUTCOME_INDEX_KEYS, OUTCOME_INDEX_NAME,
                      RESCUE_INDEX_KEYS, RESCUE_INDEX_NAME)
from .validation import json_schema

READER_ROLE = "aacDashboardReader"
EDITOR_ROLE = "aacShelterEditor"
READER_ACTIONS = ["find"]
EDITOR_ACTIONS = ["find", "insert", "update", "remove"]
DASHBOARD_USER = "aacdashboard"
EDITOR_USER = "aaceditor"


def role_privileges(db_name: str, collection: str, actions: List[str]) -> List[Dict[str, Any]]:
    return [{"resource": {"db": db_name, "collection": collection}, "actions": list(actions)}]


def create_role_command(role: str, db_name: str, collection: str,
                        actions: List[str], update: bool = False) -> Dict[str, Any]:
    cmd = "updateRole" if update else "createRole"
    return {cmd: role, "privileges": role_privileges(db_name, collection, actions), "roles": []}


def create_user_command(user: str, password: str, role: str, db_name: str,
                        update: bool = False) -> Dict[str, Any]:
    cmd = "updateUser" if update else "createUser"
    return {cmd: user, "pwd": password, "roles": [{"role": role, "db": db_name}]}


def validator_command(collection: str) -> Dict[str, Any]:
    # validationLevel "strict": every insert and update is checked.
    # validationAction "error": bad writes are rejected, not just logged.
    return {"collMod": collection, "validator": json_schema(),
            "validationLevel": "strict", "validationAction": "error"}


def index_models():
    from pymongo import IndexModel
    return [
        IndexModel(RESCUE_INDEX_KEYS, name=RESCUE_INDEX_NAME),
        IndexModel(OUTCOME_INDEX_KEYS, name=OUTCOME_INDEX_NAME, unique=True),
    ]


# -- functions that talk to the server -------------------------------------

def ensure_collection_with_validator(db: Any, collection: str) -> None:
    if collection in db.list_collection_names():
        db.command(validator_command(collection))
    else:
        db.create_collection(collection, validator=json_schema(),
                             validationLevel="strict", validationAction="error")


def ensure_indexes(db: Any, collection: str) -> List[str]:
    return db[collection].create_indexes(index_models())


def _exists(db: Any, info_cmd: str, name: str, key: str) -> bool:
    return bool(db.command({info_cmd: name}).get(key))


def ensure_role(db: Any, role: str, collection: str, actions: List[str]) -> None:
    update = _exists(db, "rolesInfo", role, "roles")
    db.command(create_role_command(role, db.name, collection, actions, update=update))


def ensure_user(db: Any, user: str, password: str, role: str) -> None:
    update = _exists(db, "usersInfo", user, "users")
    db.command(create_user_command(user, password, role, db.name, update=update))
