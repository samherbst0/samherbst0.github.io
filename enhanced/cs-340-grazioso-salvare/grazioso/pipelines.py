"""Aggregation pipelines used by the dashboard.

The original pie chart loaded every matching document into the browser and
counted breeds with pandas. These pipelines do the counting inside MongoDB
and return only the few summary rows the chart needs.
"""

from __future__ import annotations

from typing import Any, Dict, List, Mapping


def breed_distribution(match: Mapping[str, Any], top_n: int = 10) -> List[Dict[str, Any]]:
    """Top ``top_n`` breeds for ``match``, most common first.

    Ties are broken by breed name so the result is the same on every run.
    """
    if not isinstance(top_n, int) or isinstance(top_n, bool) or not 1 <= top_n <= 100:
        raise ValueError("top_n must be an integer from 1 to 100")
    return [
        {"$match": dict(match)},
        {"$group": {"_id": "$breed", "count": {"$sum": 1}}},
        {"$sort": {"count": -1, "_id": 1}},
        {"$limit": top_n},
        {"$project": {"_id": 0, "breed": "$_id", "count": 1}},
    ]


def outcome_summary(match: Mapping[str, Any]) -> List[Dict[str, Any]]:
    """Count and average age (weeks) for each outcome type in ``match``."""
    return [
        {"$match": dict(match)},
        {"$group": {
            "_id": "$outcome_type",
            "count": {"$sum": 1},
            "avg_age_weeks": {"$avg": "$age_upon_outcome_in_weeks"},
        }},
        {"$sort": {"count": -1, "_id": 1}},
        {"$project": {"_id": 0, "outcome_type": "$_id", "count": 1, "avg_age_weeks": 1}},
    ]
