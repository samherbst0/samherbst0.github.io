# Rescue query plans: before and after the compound index

MongoDB 9.0.8, 9,999 documents in aac.animals. Generated 2026-11-28 02:58 UTC by `scripts/explain_report.py`. Time is the median of 5 runs of `explain("executionStats")`.

| Rescue type | Index | Plan | Keys examined | Docs examined | Returned | Time (ms) |
|---|---|---|---:|---:|---:|---:|
| Water Rescue | _id only | COLLSCAN | 0 | 9,999 | 17 | 4 |
| Water Rescue | rescue_sex_breed_age | FETCH > IXSCAN(rescue_sex_breed_age) | 21 | 17 | 17 | 0 |
| Mountain/Wilderness Rescue | _id only | COLLSCAN | 0 | 9,999 | 5 | 4 |
| Mountain/Wilderness Rescue | rescue_sex_breed_age | FETCH > IXSCAN(rescue_sex_breed_age) | 12 | 5 | 5 | 0 |
| Disaster/Individual Tracking | _id only | COLLSCAN | 0 | 9,999 | 4 | 4 |
| Disaster/Individual Tracking | rescue_sex_breed_age | FETCH > IXSCAN(rescue_sex_breed_age) | 10 | 4 | 4 | 0 |
