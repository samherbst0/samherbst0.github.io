"""Measure the rescue queries before and after the compound index.

Runs MongoDB's explain("executionStats") for each rescue query twice: once
with only the default _id index (the original CS-340 setup) and once with
the rescue_sex_breed_age index. Prints a table and writes it to
docs/query_plans.md. Needs the administrator account (AAC_ADMIN_*), because
it drops and recreates the index.

    python scripts/explain_report.py
"""

from __future__ import annotations

import sys
from datetime import datetime, timezone
from pathlib import Path
from typing import Any, Dict, List

ROOT = Path(__file__).resolve().parents[1]
sys.path.insert(0, str(ROOT))

from pymongo import MongoClient  # noqa: E402

from grazioso import admin  # noqa: E402
from grazioso.config import ConfigError, load_settings  # noqa: E402
from grazioso.queries import RESCUE_INDEX_NAME, RESCUE_TYPES  # noqa: E402

RUNS = 5  # executionTimeMillis is noisy at this size; report the median


def plan_stages(plan: Any) -> List[str]:
    """All stage names in a winning plan, outermost first (handles SBE plans)."""
    stages: List[str] = []

    def walk(node: Any) -> None:
        if isinstance(node, dict):
            if "stage" in node:
                stage = node["stage"]
                if node.get("indexName"):
                    stage += f"({node['indexName']})"
                stages.append(stage)
            for key in ("queryPlan", "inputStage", "inputStages", "outerStage", "innerStage"):
                if key in node:
                    walk(node[key])
        elif isinstance(node, list):
            for item in node:
                walk(item)

    walk(plan)
    return stages


def explain(db: Any, collection: str, query: Dict[str, Any]) -> Dict[str, Any]:
    times = []
    for _ in range(RUNS):
        result = db.command({"explain": {"find": collection, "filter": query},
                             "verbosity": "executionStats"})
        times.append(result["executionStats"]["executionTimeMillis"])
    stats = result["executionStats"]
    return {
        "plan": " > ".join(plan_stages(result["queryPlanner"]["winningPlan"])),
        "keys": stats["totalKeysExamined"],
        "docs": stats["totalDocsExamined"],
        "returned": stats["nReturned"],
        "ms": sorted(times)[len(times) // 2],
    }


def main() -> int:
    try:
        settings = load_settings(prefix="AAC_ADMIN_")
    except ConfigError as exc:
        sys.exit(str(exc))

    with MongoClient(settings.uri, serverSelectionTimeoutMS=5000) as client:
        db = client[settings.db_name]
        name = settings.collection_name
        coll = db[name]
        total = coll.estimated_document_count()
        version = client.server_info()["version"]

        if RESCUE_INDEX_NAME in coll.index_information():
            coll.drop_index(RESCUE_INDEX_NAME)
        before = {k: explain(db, name, r.query()) for k, r in RESCUE_TYPES.items()}
        admin.ensure_indexes(db, name)
        after = {k: explain(db, name, r.query()) for k, r in RESCUE_TYPES.items()}

    lines = [
        "# Rescue query plans: before and after the compound index",
        "",
        f"MongoDB {version}, {total:,} documents in {settings.db_name}.{name}. "
        f"Generated {datetime.now(timezone.utc):%Y-%m-%d %H:%M} UTC by "
        "`scripts/explain_report.py`. Time is the median of "
        f"{RUNS} runs of `explain(\"executionStats\")`.",
        "",
        "| Rescue type | Index | Plan | Keys examined | Docs examined | Returned | Time (ms) |",
        "|---|---|---|---:|---:|---:|---:|",
    ]
    for key, rescue in RESCUE_TYPES.items():
        for label, row in (("_id only", before[key]), (RESCUE_INDEX_NAME, after[key])):
            lines.append(f"| {rescue.label} | {label} | {row['plan']} | {row['keys']:,} | "
                         f"{row['docs']:,} | {row['returned']:,} | {row['ms']} |")
    report = "\n".join(lines) + "\n"
    print(report)
    out = ROOT / "docs" / "query_plans.md"
    out.parent.mkdir(exist_ok=True)
    out.write_text(report, encoding="utf-8")
    print(f"Saved {out.relative_to(ROOT)}")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
