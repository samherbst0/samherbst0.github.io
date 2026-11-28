"""Rescue-type filters and the index that serves them.

The original dashboard wrote each rescue query inline in a callback. They are
defined once here, as data, so the dashboard, the tests, and the query-plan
script all use exactly the same filters.
"""

from __future__ import annotations

from dataclasses import dataclass
from typing import Dict, List, Tuple


@dataclass(frozen=True)
class RescueType:
    label: str
    breeds: Tuple[str, ...]
    sex: str
    min_weeks: float
    max_weeks: float

    def query(self) -> Dict[str, object]:
        return {
            "breed": {"$in": list(self.breeds)},
            "sex_upon_outcome": self.sex,
            "age_upon_outcome_in_weeks": {"$gte": self.min_weeks, "$lte": self.max_weeks},
        }


# From the Grazioso Salvare dashboard specification (CS-340 Project Two).
RESCUE_TYPES: Dict[str, RescueType] = {
    "water": RescueType(
        "Water Rescue",
        ("Labrador Retriever Mix", "Chesapeake Bay Retriever", "Newfoundland"),
        "Intact Female", 26, 156),
    "mountain": RescueType(
        "Mountain/Wilderness Rescue",
        ("German Shepherd", "Alaskan Malamute", "Old English Sheepdog",
         "Siberian Husky", "Rottweiler"),
        "Intact Male", 26, 156),
    "disaster": RescueType(
        "Disaster/Individual Tracking",
        ("Doberman Pinscher", "German Shepherd", "Golden Retriever",
         "Bloodhound", "Rottweiler"),
        "Intact Male", 20, 300),
}

RESET = "reset"


def rescue_query(key: str) -> Dict[str, object]:
    """Filter for a rescue type; ``reset`` returns {} (all animals)."""
    if key == RESET:
        return {}
    try:
        return RESCUE_TYPES[key].query()
    except KeyError:
        raise ValueError(f"unknown rescue type {key!r}") from None


# Compound index for the rescue queries, ordered by the ESR guideline
# (Equality, Sort, Range): the exact-match field first, then breed ($in is
# treated as a set of equality matches), then the age range last. With the
# range field last, MongoDB can walk one tight span of the index for each
# breed instead of scanning every age for the sex first.
RESCUE_INDEX_NAME = "rescue_sex_breed_age"
RESCUE_INDEX_KEYS: List[Tuple[str, int]] = [
    ("sex_upon_outcome", 1),
    ("breed", 1),
    ("age_upon_outcome_in_weeks", 1),
]

# Each document is one *outcome*, not one animal: 138 animals in the sample
# appear more than once (for example, returned to the shelter and adopted
# again), so animal_id alone is not unique. animal_id plus the outcome
# datetime is. The unique index stops the same outcome from being loaded
# twice and also serves lookups by animal_id (its leading field).
OUTCOME_INDEX_NAME = "animal_outcome_unique"
OUTCOME_INDEX_KEYS: List[Tuple[str, int]] = [("animal_id", 1), ("datetime", 1)]
