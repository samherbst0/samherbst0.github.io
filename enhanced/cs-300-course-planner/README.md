# ABCU Course Planner 2.0

**CS-499 Milestone Three: Enhancement Two, Algorithms and Data Structures**
Sam Herbst · November 2026

A command-line course planner for ABCU's Computer Science advisors. It loads the course catalog from a CSV file, prints the courses in alphanumeric order, and shows any course with its prerequisites. Version 2.0 also recommends an order for taking every course, finds circular prerequisites, lists a course's full prerequisite chain, and plans terms with a maximum number of courses per term.

The original CS-300 Project Two program (October 2024) is in [`reference/ProjectTwo.cpp`](reference/ProjectTwo.cpp), unchanged, for comparison.

## What changed

| Area | Original (CS-300) | Enhanced (CS-499) |
|---|---|---|
| Catalog storage | Global `std::vector`, linear `find_if` search | AVL tree keyed by course number (`include/AVLTree.hpp`) |
| Find one course | O(n) | O(log n) |
| Sorted course list | Re-sorts the whole vector on every print, O(n log n) | In-order traversal, O(n), no sorting |
| Load the file twice | Every course added again as a duplicate | Each load builds a new catalog; duplicates update in place |
| Courses with no prerequisites | Title stored as a prerequisite (`npos + 1` wraps to 0) | Correct; covered by a regression test |
| Prerequisite checks | None | Missing, invalid, and self-referencing prerequisites reported |
| Course order | Not supported | Kahn's topological sort, O(V + E) |
| Circular prerequisites | Not detected | Every course caught in or blocked by a cycle is named |
| Full prerequisite chain | Not supported | Iterative depth-first search, O(V + E) |
| Term planner | Not supported | Topological order grouped into terms; union-find skips full terms |
| Bad file lines | Stored as-is | Rejected with line numbers (missing fields, bad course numbers, over-long lines) |
| Windows line endings | `\r` kept in the last field | Trimmed |
| Lookup case | `csci300` not found | Case-insensitive |
| Letter typed at the menu | Endless loop (`cin` fail state) | "not a valid option" message |
| File name with a space | Endless loop | Read as a whole line |
| Tests | None | 37 Google Test cases |
| Benchmarks | None | Vector vs. AVL tree vs. `std::map` vs. `std::unordered_map` |

## Project layout

```
include/            Headers: AVLTree (template), CourseCatalog, CatalogLoader,
                    PrerequisiteGraph, StringUtils, Course
src/                Implementations and main.cpp (menu)
tests/              Google Test suites
benchmarks/         benchmark.cpp and README.md with measured results
data/               ABCU sample catalog, a catalog with a prerequisite cycle,
                    and a catalog with malformed lines
reference/          Original CS-300 ProjectTwo.cpp
```

## Build and run

Requires CMake 3.14+ and a C++17 compiler (GCC, Clang, or Visual Studio 2019+).

```bash
cmake -S . -B build -DCMAKE_BUILD_TYPE=Release
cmake --build build
./build/course_planner          # run from the project folder so data/ is found
```

Press Enter at the file prompt to load `data/ABCU_Advising_Program_Input.csv`.

## Tests

Google Test is downloaded automatically when CMake configures the project.

```bash
cd build && ctest --output-on-failure
```

To build without network access, point CMake at a local copy of GoogleTest:
`-DFETCHCONTENT_SOURCE_DIR_GOOGLETEST=/path/to/googletest`. To skip the tests: `-DBUILD_TESTS=OFF`.

The suite covers all four AVL rotation cases, a rotation below the root, balance on 100,000 sorted inserts, duplicate keys, every loader validation rule, a regression test for the original's no-prerequisite bug, topological ordering, cycle detection, prerequisite chains, term-plan limits, and a randomized check that the fast term planner matches the simple algorithm. The suite also passes under AddressSanitizer and UndefinedBehaviorSanitizer.

## Benchmarks

```bash
./build/benchmark
```

Results and discussion are in [`benchmarks/README.md`](benchmarks/README.md). At 100,000 courses, 10,000 lookups drop from about 1,967 ms to 5.6 ms, and printing the sorted list drops from 28.6 ms to 1.7 ms. Building the catalog becomes about 6 times slower, which is the trade-off for a catalog that is loaded once and read many times.

## File format

One course per line: course number, title, then zero or more prerequisite course numbers.

```
CSCI300,Introduction to Algorithms,CSCI200,MATH201
```

Course numbers are 1-4 letters, 1-4 digits, and an optional letter suffix. Blank lines and empty trailing fields are ignored.
