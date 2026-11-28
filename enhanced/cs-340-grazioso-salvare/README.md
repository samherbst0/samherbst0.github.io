# Grazioso Salvare Animal Shelter Dashboard 2.0

**CS-499 Milestone Four: Enhancement Three, Databases**
Sam Herbst · November 2026

A Python and MongoDB dashboard that helps Grazioso Salvare find shelter dogs suited to water, mountain, and disaster rescue training. Version 2.0 rebuilds the CS-340 data layer for security, data integrity, and query performance.

The original CS-340 Project Two files (`CRUD_Python_Module.py` and `ProjectTwoDashboard.ipynb`) are in [`reference/`](reference/) for comparison, with the database password masked.

## What changed

| Area | Original (CS-340) | Enhanced (CS-499) |
|---|---|---|
| Credentials | User and password hard-coded in two files | Environment variables (`.env`, ignored by Git); special characters escaped |
| Database account | `aacuser` with `readWrite` on the whole `aac` database | `aacdashboard` can only `find` on `aac.animals`; `aaceditor` adds insert/update/remove; neither can drop, re-index, or manage users |
| Rescue queries | Scanned every document (COLLSCAN): 10,000 read to return 17 water-rescue dogs | Compound index `rescue_sex_breed_age`, ordered equality → range. Measured on MongoDB 9.0.8: water rescue now examines 17 documents for 17 results (was 9,999); see `docs/query_plans.md` |
| Duplicate records | Nothing stopped the same record loading twice | Unique index on `animal_id` + `datetime` (one document per outcome) |
| Schema | None; any field or type accepted | `$jsonSchema` validator (strict, error) plus the same rules checked in Python |
| `delete({})` | Erased the whole collection | Refused; so is `update({}, …)` |
| Operator injection | Any filter passed straight through (`$where`, `$regex`, `{"$ne": null}`) | Field and operator whitelist; `equality_filter` for user input allows plain values only |
| Aggregation | Breed chart counted in the browser with pandas | MongoDB aggregation pipelines for the breed chart and outcome summary; stage whitelist blocks `$out`, `$merge`, `$lookup` |
| Table loading | Loaded all 10,000 animals into the browser at startup, then dropped `_id` in pandas | Server-side paging (`skip` + `limit`, 10 rows per page), sorting, and column filters; projection returns only the shown columns, without `_id` |
| Column filters | Ran in the browser on the loaded rows | Translated into a validated MongoDB filter: on-screen columns only, numbers converted, "contains" text escaped so it cannot act as a regular expression; the chart and summary follow the filter |
| Errors | Unhandled exceptions; 30-second hang if the server was down | 5-second timeout; dashboard shows a message; errors logged without credentials |
| Data import | `mongoimport` guessed types and named the first column `"1"` | Typed importer; `rec_num`; bad rows reported by line number |
| Collection setting | Set `self.collection`, but every method used `database.animals`, so `COL` had no effect | Uses the configured collection |
| Tests | None | 177 pytest tests using mongomock (no server needed) |

## Two data findings

* **`animal_id` is not unique.** Each document is an *outcome*. 138 animals appear more than once (an animal can come back to the shelter and leave again), 140 extra rows in all. The unique key is `animal_id` plus outcome `datetime`.
* **One impossible record.** Animal A749253 (CSV line 8056) has an outcome dated before its date of birth, so its age is −7 weeks. The validator rejects it; `--skip-bad-rows` loads the other 9,999. It matches no rescue filter, so the dashboard's rescue counts (17 / 5 / 4) are unchanged.

## Project layout

```
grazioso/          Data layer: config, validation, crud, queries, pipelines,
                   importer, admin (validator, indexes, roles, users)
dashboard/app.py   Dash app (run as a normal Python program; no Jupyter needed)
scripts/           setup_database.py and explain_report.py
tests/             pytest suites (mongomock)
data/              aac_shelter_outcomes.csv (CS-340 sample, 10,000 rows)
docs/              query_plans.md, written by explain_report.py
reference/         Original CS-340 files
```

## Set up and run (macOS, Homebrew MongoDB)

```bash
python3.11 -m venv .venv && source .venv/bin/activate
pip install -r requirements.txt
cp .env.example .env                      # then edit the passwords in .env

python scripts/setup_database.py --drop --import data/aac_shelter_outcomes.csv --skip-bad-rows --users
python scripts/explain_report.py          # writes docs/query_plans.md
python dashboard/app.py                   # open http://127.0.0.1:8050
```

`setup_database.py` and `explain_report.py` use the administrator settings (`AAC_ADMIN_*`); the dashboard uses only the read-only `aacdashboard` account.

**Note on roles:** a default Homebrew MongoDB runs with authentication off, so the server does not yet *enforce* the roles. To enforce them, add `security: authorization: enabled` to `/opt/homebrew/etc/mongod.conf`, create an administrator first, and restart with `brew services restart mongodb-community`.

## Tests

```bash
pytest            # 177 tests, about 35 seconds, no MongoDB server needed
```

The suites cover configuration (no credentials in source), document and schema validation, injection attempts, refused empty-filter deletes and updates, the rescue queries against the full CSV (each result checked, and no matching animal missed), the aggregation pipelines against an independent Python count, the importer, the role and user commands, and the dashboard callbacks (paging, sorting, hostile column filters, and what happens when the database is down). To check that the tests catch real defects, I deliberately broke six safeguards one at a time (allowing empty-filter deletes, `$where`, operators hidden inside `$in`, the wrong water-rescue sex, not hiding `_id`, and allowing `$out`). Five of the six were caught right away. The `$where` change was still blocked, because the key-name check and the field whitelist each reject `$where` on their own; removing those layers too made the tests fail. Keeping all three is deliberate defense in depth.
