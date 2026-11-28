"""Set up the aac database: validator, data, indexes, roles, and users.

Run with an administrator account (AAC_ADMIN_* variables in .env):

    python scripts/setup_database.py --drop --import data/aac_shelter_outcomes.csv --skip-bad-rows
    python scripts/setup_database.py --users

Steps, in order:
  1. --drop      drop aac.animals first (asks for confirmation unless --yes)
  2. always      create the collection with the $jsonSchema validator, or add
                 the validator to the existing collection
  3. --import    validate and load the CSV (nothing is loaded if a row is bad,
                 unless --skip-bad-rows; the CS-340 sample has one bad row)
  4. always      create the rescue index and the unique outcome index
  5. --users     create or update the two least-privilege roles and users;
                 passwords come from AAC_DASHBOARD_PASSWORD (or the
                 dashboard's AAC_DB_PASSWORD) and AAC_EDITOR_PASSWORD, or
                 are prompted for
"""

from __future__ import annotations

import argparse
import getpass
import os
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parents[1]))

from pymongo import MongoClient  # noqa: E402

from grazioso import admin  # noqa: E402
from grazioso.config import ConfigError, load_settings  # noqa: E402
from grazioso.importer import import_csv  # noqa: E402


def _password(env_name: str, user: str, fallback: str = "") -> str:
    value = os.environ.get(env_name) or (os.environ.get(fallback) if fallback else None)
    if value:
        return value
    first = getpass.getpass(f"Password for {user}: ")
    if not first or first != getpass.getpass(f"Repeat password for {user}: "):
        sys.exit(f"Passwords for {user} were empty or did not match.")
    return first


def main(argv=None) -> int:
    parser = argparse.ArgumentParser(description=__doc__.splitlines()[0])
    parser.add_argument("--import", dest="csv", type=Path, help="CSV file to load")
    parser.add_argument("--drop", action="store_true", help="drop the collection first")
    parser.add_argument("--users", action="store_true", help="create roles and users")
    parser.add_argument("--yes", action="store_true", help="do not ask before dropping")
    parser.add_argument("--skip-bad-rows", action="store_true",
                        help="load the valid rows even if some rows are rejected")
    args = parser.parse_args(argv)

    try:
        settings = load_settings(prefix="AAC_ADMIN_")
    except ConfigError as exc:
        sys.exit(str(exc))

    with MongoClient(settings.uri, serverSelectionTimeoutMS=5000) as client:
        db = client[settings.db_name]
        name = settings.collection_name

        if args.drop:
            if not args.yes and input(f"Drop {db.name}.{name}? Type the collection name: ") != name:
                sys.exit("Not dropped.")
            db.drop_collection(name)
            print(f"Dropped {db.name}.{name}")

        admin.ensure_collection_with_validator(db, name)
        print("Schema validator applied (strict, error)")

        if args.csv:
            inserted, errors = import_csv(db[name], args.csv, allow_errors=args.skip_bad_rows)
            for line, message in errors[:20]:
                print(f"  line {line}: {message}")
            if errors and not args.skip_bad_rows:
                sys.exit(f"{len(errors)} bad rows; nothing was loaded. "
                         "Fix them or rerun with --skip-bad-rows.")
            print(f"Loaded {inserted} animals")

        print("Indexes:", ", ".join(admin.ensure_indexes(db, name)))

        if args.users:
            admin.ensure_role(db, admin.READER_ROLE, name, admin.READER_ACTIONS)
            admin.ensure_role(db, admin.EDITOR_ROLE, name, admin.EDITOR_ACTIONS)
            admin.ensure_user(db, admin.DASHBOARD_USER,
                              _password("AAC_DASHBOARD_PASSWORD", admin.DASHBOARD_USER,
                                        fallback="AAC_DB_PASSWORD"),
                              admin.READER_ROLE)
            admin.ensure_user(db, admin.EDITOR_USER,
                              _password("AAC_EDITOR_PASSWORD", admin.EDITOR_USER),
                              admin.EDITOR_ROLE)
            print(f"Users {admin.DASHBOARD_USER} ({admin.READER_ROLE}) and "
                  f"{admin.EDITOR_USER} ({admin.EDITOR_ROLE}) are ready in {db.name}")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
