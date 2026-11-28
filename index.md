---
layout: page
title: Home
permalink: /
---

Welcome to my ePortfolio for **CS 499: Computer Science Capstone** at Southern New Hampshire University. I'm Sam Herbst, a QA software engineer. This portfolio follows the same loop I use at work: find the weaknesses in existing code, fix them, and prove each fix with evidence such as tests, benchmarks, and query plans.

## Artifacts

| Category | Artifact | Original course | Language and tools | Enhancement |
|---|---|---|---|---|
| Software Design and Engineering | Weight Tracker Android app | CS-360: Mobile Architecture and Programming | Java, SQLite, Android | [Enhancement One]({{ "/enhancement-one/" | relative_url }}) |
| Algorithms and Data Structures | ABCU Course Planner | CS-300: Data Structures and Algorithms | C++ | [Enhancement Two]({{ "/enhancement-two/" | relative_url }}) |
| Databases | Grazioso Salvare Animal Shelter Dashboard | CS-340: Client/Server Development | Python, MongoDB, Dash | [Enhancement Three]({{ "/enhancement-three/" | relative_url }}) |

## Portfolio contents

- **[Code Review]({{ "/code-review/" | relative_url }})**: a recorded walkthrough of all three artifacts in their original state, with the findings and the planned enhancements for each.
- **[Enhancement One: Software Design and Engineering]({{ "/enhancement-one/" | relative_url }})**: the Weight Tracker rebuilt with an MVVM architecture, salted password hashing, input validation, a data-preserving database migration, and 57 automated tests.
- **[Enhancement Two: Algorithms and Data Structures]({{ "/enhancement-two/" | relative_url }})**: the course planner rebuilt around a self-balancing AVL tree and a prerequisite graph, with topological sorting, cycle detection, 37 unit tests, and benchmarks.
- **[Enhancement Three: Databases]({{ "/enhancement-three/" | relative_url }})**: the shelter dashboard's data layer rebuilt with least-privilege roles, a measured compound index, schema validation, injection protection, aggregation pipelines, and 177 tests.
- **Professional Self-Assessment**: to be added at the end of the course.

## Code

The original version of each artifact is kept in the [`reference/` folder](https://github.com/samherbst0/samherbst0.github.io/tree/main/reference), and the enhanced version is in the [`enhanced/` folder](https://github.com/samherbst0/samherbst0.github.io/tree/main/enhanced), so reviewers can compare them. Each enhanced project has its own README explaining the changes and how to run its tests. The database credentials in the original CS-340 files are masked, and the enhanced version reads them from environment variables.
