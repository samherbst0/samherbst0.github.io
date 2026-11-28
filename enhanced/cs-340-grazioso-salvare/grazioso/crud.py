"""AnimalShelter: CRUD and aggregation for the aac.animals collection.

Changes from the CS-340 version (reference/CRUD_Python_Module.py)
-----------------------------------------------------------------
* Credentials come from environment variables (config.py), not source code.
  The unused ``username``/``password`` arguments are gone.
* A collection can be passed in, so tests run against mongomock without a
  server.
* Every document, filter, and update is validated (validation.py).
* ``delete`` and ``update`` refuse an empty filter, which would have matched
  every document.
* ``read`` hides ``_id`` by default, so callers no longer have to drop it,
  and supports projection, sorting (whitelisted fields only), skip, and
  limit. ``read_page`` returns one page plus the total, for the table.
* ``create`` returns False for a duplicate outcome instead of raising an
  unhandled error; other database errors are logged and re-raised as
  ShelterDatabaseError with the credential-free message.
* The original set ``self.collection`` but then every method used
  ``self.database.animals``, so changing COL had no effect. This version
  always uses ``self.collection``.
"""

from __future__ import annotations

import logging
from typing import Any, Callable, Dict, List, Mapping, Optional, Sequence, Tuple

from pymongo import MongoClient
from pymongo.collection import Collection
from pymongo.errors import DuplicateKeyError, PyMongoError

from .config import Settings, load_settings
from .validation import FIELDS, ValidationError, safe_filter, safe_update, validate_animal

log = logging.getLogger(__name__)

DEFAULT_PROJECTION = {"_id": 0}
ALLOWED_STAGES = frozenset({"$match", "$group", "$sort", "$limit", "$project", "$count", "$skip"})
MAX_READ_LIMIT = 10_000


class ShelterDatabaseError(RuntimeError):
    """A database operation failed (connection, authorization, or server)."""


class AnimalShelter:
    """CRUD operations for the animal collection in MongoDB."""

    def __init__(self, collection: Optional[Collection] = None,
                 settings: Optional[Settings] = None,
                 client_factory: Callable[..., Any] = MongoClient) -> None:
        self.client = None
        if collection is not None:
            self.collection = collection
            return
        settings = settings or load_settings()
        # Fail within 5 seconds if the server is unreachable, rather than
        # hanging the dashboard for pymongo's default of 30 seconds.
        self.client = client_factory(settings.uri, serverSelectionTimeoutMS=5000,
                                     appname="grazioso-salvare")
        self.collection = self.client[settings.db_name][settings.collection_name]

    # -- context manager ---------------------------------------------------
    def close(self) -> None:
        if self.client is not None:
            self.client.close()

    def __enter__(self) -> "AnimalShelter":
        return self

    def __exit__(self, *exc: object) -> None:
        self.close()

    # -- helpers -------------------------------------------------------------
    @staticmethod
    def _db_error(action: str, exc: PyMongoError) -> ShelterDatabaseError:
        log.error("%s failed: %s", action, exc.__class__.__name__)
        return ShelterDatabaseError(f"{action} failed: {exc.__class__.__name__}")

    @staticmethod
    def _non_empty_filter(query: Any, action: str) -> Dict[str, Any]:
        clean = safe_filter(query)
        if not clean:
            raise ValidationError(
                f"{action} needs a filter; an empty filter would match every document")
        return clean

    # -- C -----------------------------------------------------------------
    def create(self, data: Mapping[str, Any]) -> bool:
        """Insert one outcome. Returns False if that animal_id and datetime
        are already stored (unique index animal_outcome_unique)."""
        doc = validate_animal(data)
        try:
            result = self.collection.insert_one(doc)
        except DuplicateKeyError:
            log.warning("create skipped: outcome for %s at %s already exists",
                        doc["animal_id"], doc["datetime"])
            return False
        except PyMongoError as exc:
            raise self._db_error("create", exc) from exc
        return result.inserted_id is not None

    # -- R -----------------------------------------------------------------
    def read(self, query: Optional[Mapping[str, Any]],
             projection: Optional[Mapping[str, Any]] = None,
             sort: Optional[Sequence[Tuple[str, int]]] = None,
             limit: int = 0, skip: int = 0) -> List[Dict[str, Any]]:
        """Return matching documents as a list (``_id`` hidden by default).

        ``read({})`` still returns every animal, as in the original, because
        reading cannot damage data. ``read(None)`` returns [].
        """
        if query is None:
            return []
        clean = safe_filter(query)
        for name, value in (("limit", limit), ("skip", skip)):
            if not isinstance(value, int) or isinstance(value, bool) or not 0 <= value <= MAX_READ_LIMIT:
                raise ValidationError(f"{name} must be from 0 to {MAX_READ_LIMIT}")
        sort_spec = self._sort_spec(sort)
        try:
            cursor = self.collection.find(clean, dict(projection or DEFAULT_PROJECTION))
            if sort_spec:
                cursor = cursor.sort(sort_spec)
            if skip:
                cursor = cursor.skip(skip)
            if limit:
                cursor = cursor.limit(limit)
            return list(cursor)
        except PyMongoError as exc:
            raise self._db_error("read", exc) from exc

    def read_page(self, query: Mapping[str, Any], page: int, page_size: int,
                  sort: Optional[Sequence[Tuple[str, int]]] = None,
                  projection: Optional[Mapping[str, Any]] = None) -> Tuple[List[Dict[str, Any]], int]:
        """One page of results plus the total number of matches.

        The dashboard table shows 10 rows at a time, so it asks MongoDB for
        those 10 (skip + limit) instead of loading every match into the
        browser as the original did.
        """
        if not isinstance(page_size, int) or not 1 <= page_size <= 100:
            raise ValidationError("page_size must be from 1 to 100")
        if not isinstance(page, int) or page < 0:
            raise ValidationError("page must be 0 or more")
        total = self.count(query)
        last_page = max(0, (total - 1) // page_size)
        page = min(page, last_page)
        rows = self.read(query, projection=projection, sort=sort,
                         skip=page * page_size, limit=page_size)
        return rows, total

    @staticmethod
    def _sort_spec(sort: Optional[Sequence[Tuple[str, int]]]) -> List[Tuple[str, int]]:
        if not sort:
            return []
        spec = []
        for item in sort:
            if not isinstance(item, (list, tuple)) or len(item) != 2:
                raise ValidationError("sort must be a list of (field, 1 or -1) pairs")
            name, direction = item
            if name not in FIELDS or direction not in (1, -1) or isinstance(direction, bool):
                raise ValidationError(f"cannot sort by {name!r} {direction!r}")
            spec.append((name, direction))
        return spec

    def count(self, query: Mapping[str, Any]) -> int:
        clean = safe_filter(query)
        try:
            return self.collection.count_documents(clean)
        except PyMongoError as exc:
            raise self._db_error("count", exc) from exc

    def aggregate(self, pipeline: Sequence[Mapping[str, Any]]) -> List[Dict[str, Any]]:
        """Run a pipeline built from read-only stages.

        $out and $merge (which write data), $lookup (which reads other
        collections), and $function/$where (server-side JavaScript) are
        rejected. Every $match stage goes through safe_filter.
        """
        if not isinstance(pipeline, (list, tuple)) or not pipeline:
            raise ValidationError("pipeline must be a non-empty list of stages")
        for stage in pipeline:
            if not isinstance(stage, Mapping) or len(stage) != 1:
                raise ValidationError("each pipeline stage must have exactly one operator")
            (name, body), = stage.items()
            if name not in ALLOWED_STAGES:
                raise ValidationError(f"pipeline stage {name!r} is not allowed")
            if name == "$match":
                safe_filter(body)
        try:
            return list(self.collection.aggregate(list(pipeline)))
        except PyMongoError as exc:
            raise self._db_error("aggregate", exc) from exc

    # -- U -----------------------------------------------------------------
    def update(self, query: Mapping[str, Any], update_data: Mapping[str, Any],
               many: bool = True) -> int:
        """Set fields on matching documents. Returns the number modified."""
        clean_query = self._non_empty_filter(query, "update")
        changes = safe_update(update_data)
        try:
            op = self.collection.update_many if many else self.collection.update_one
            return op(clean_query, {"$set": changes}).modified_count
        except DuplicateKeyError:
            raise ValidationError("update would create a duplicate outcome") from None
        except PyMongoError as exc:
            raise self._db_error("update", exc) from exc

    # -- D -----------------------------------------------------------------
    def delete(self, query: Mapping[str, Any], many: bool = True) -> int:
        """Remove matching documents. Returns the number deleted.

        An empty filter is refused: in the original, ``delete({})`` silently
        erased the whole collection.
        """
        clean_query = self._non_empty_filter(query, "delete")
        try:
            op = self.collection.delete_many if many else self.collection.delete_one
            return op(clean_query).deleted_count
        except PyMongoError as exc:
            raise self._db_error("delete", exc) from exc
