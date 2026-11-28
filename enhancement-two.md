---
layout: page
title: Algorithms
permalink: /enhancement-two/
---

**Enhancement Two: Algorithms and Data Structures**

| | |
|---|---|
| Artifact | ABCU Course Planner, CS-300 |
| Tools | C++17, CMake, Google Test |
| Enhanced code | [enhanced/cs-300-course-planner](https://github.com/samherbst0/samherbst0.github.io/tree/main/enhanced/cs-300-course-planner) |
| Original code | [reference/cs-300-course-planner](https://github.com/samherbst0/samherbst0.github.io/tree/main/reference/cs-300-course-planner) |
| Submitted | Milestone Three, November 2026 |

The narrative below explains why I chose this artifact, how I enhanced it, which course outcomes it shows, and what I learned.

## Artifact Description

The artifact for this enhancement is the ABCU Computer Science Course Planner, a C++ console program I wrote for CS-300, Data Structures and Algorithms, as Project Two in October 2024. Academic advisors at the fictional ABCU use it to load a course catalog file, print every course in alphanumeric order, and look up one course with its prerequisites. The original program stored each course in a global vector, searched it one item at a time, and sorted it every time the list was printed. For CS-499, I rebuilt the planner around a self-balancing AVL tree and a prerequisite graph, added features that depend on those structures, and added unit tests and benchmarks. The enhanced version is 2.0, and the original file is included unchanged in a reference folder so the two can be compared.

## Justification for Inclusion

I selected this artifact because it is the algorithms project I designed and wrote entirely myself, not a guided lab built on starter code. It also has an unfinished story: in Project One of CS-300, I wrote a runtime analysis comparing a vector, a hash table, and a binary search tree for this exact problem, and my analysis favored a tree because it keeps courses sorted. I then built the final program with a vector anyway. Enhancing the planner let me finish what that analysis started and show that I can choose a data structure based on its trade-offs, implement it, and measure whether the choice was right.

The first component that shows my skills is the AVL tree. I wrote it as a C++ template with all four rotation cases (left-left, right-right, left-right, and right-left), following the balancing rule from Adelson-Velsky and Landis (1962). A plain binary search tree would not have been enough, because a catalog file usually arrives already sorted, and sorted input turns a plain tree into a linked list with O(n) lookups. The AVL tree rebalances after each insert, so it stayed only 17 levels tall with 100,000 courses inserted in sorted order. Lookups are now O(log n), and the sorted list is an O(n) in-order traversal with no sorting at all. A duplicate course number updates the existing node instead of adding a copy.

The second component is the prerequisite graph. Each prerequisite becomes a directed edge in an adjacency list, from the prerequisite to the course that requires it. Kahn's (1962) topological sort uses that graph to produce a recommended order for taking every course in O(V + E) time. When the sort cannot place every course, the leftover courses are part of, or blocked by, a prerequisite cycle, and the program names each one. An iterative depth-first search lists a course's full chain of direct and indirect prerequisites, and a visited set keeps it from looping on a cycle. A term planner groups the topological order into terms with a maximum number of courses per term, placing each course after all of its prerequisites.

The third component is input validation. The loader reads the file in two passes. The first pass rejects lines without a course number and title, course numbers in the wrong format, and lines over 1,024 characters, and it reports each problem with its line number. The second pass runs after the whole file is read, because a course can list a prerequisite that appears later in the file, and it reports any prerequisite that is not in the catalog. Each load builds a new catalog and replaces the old one only if it succeeds, so a mistyped file name no longer wipes data that was already loaded. The menu reads whole lines, so a letter typed at the menu or a space in a file name no longer sends the program into an endless loop. Lookups are case-insensitive, and Windows line endings are trimmed.

The fourth component is evidence. A suite of 37 Google Test cases covers each rotation case, balance after 100,000 sorted inserts, every validation rule, topological ordering, cycle detection, prerequisite chains, and term planning. The tests also pass under AddressSanitizer and UndefinedBehaviorSanitizer. A benchmark program compares the original vector design with my AVL tree and with two standard-library options from my Project One analysis: std::map, which is a red-black tree, and std::unordered_map, which is a hash table. The following table outlines the improvements:

| Area | Original (CS-300) | Enhanced (CS-499) |
|-------------------------|--------------------------------------------------------------------------------------|----------------------------------------------------------------------------------|
| Catalog storage         | Global vector; linear search with find_if                                            | AVL tree keyed by course number                                                  |
| Find one course         | O(n)                                                                                 | O(log n)                                                                         |
| Sorted course list      | Re-sorted the whole vector on every print, O(n log n)                                | In-order traversal, O(n), no sorting                                             |
| Loading twice           | Every course added again as a duplicate                                              | New catalog per load; duplicates update in place                                 |
| No-prerequisite courses | Title stored as a prerequisite                                                       | Fixed, with a regression test                                                    |
| Prerequisite checks     | None                                                                                 | Missing, invalid, and self-referencing prerequisites reported                    |
| Course order and cycles | Not supported                                                                        | Kahn's topological sort, O(V + E); every blocked course named                    |
| Prerequisite chain      | Not supported                                                                        | Iterative depth-first search, O(V + E)                                           |
| Term planner            | Not supported                                                                        | Topological order grouped into terms; union-find skips full terms                |
| Input                   | Letter at menu or space in file name caused an endless loop; case-sensitive; `\r` kept | Whole-line input, line-numbered errors, case-insensitive, trimmed                |
| Tests and benchmarks    | None                                                                                 | 37 Google Test cases; benchmark against vector, std::map, and std::unordered_map |

I ran the benchmarks on a Linux virtual machine with two cores, using an optimized build and the median of five runs. The results at 100,000 courses are below:

| Structure (100,000 courses) | Build (ms) | 10,000 lookups (ms) | Sorted list (ms) |
|---------------------------------|----------------|-------------------------|----------------------|
| Original vector                 | 25.7           | 1,966.6                 | 28.6                 |
| AVL tree (enhanced)             | 160.9          | 5.6                     | 1.7                  |
| std::map (red-black tree)       | 136.1          | 5.0                     | 6.5                  |
| std::unordered_map (hash table) | 38.1           | 0.5                     | 32.0                 |

Lookups became about 350 times faster, and the sorted list became about 16 times faster. The cost is the build: inserting into a balanced tree is O(log n) per course instead of O(1), so building the catalog took about six times longer. A catalog is loaded once and read many times, so that trade is worth making.

## Course Outcomes

In Module One, I planned for this enhancement to show progress toward three outcomes. The main one was Outcome 3, designing and evaluating computing solutions with algorithmic principles while managing trade-offs. I met it by replacing the vector with an AVL tree, adding graph algorithms, and weighing every change with both Big-O analysis and measurements. The benchmark also showed trade-offs I would not have predicted from Big-O alone. The hash table had the fastest lookups, but because it keeps no order, printing the sorted list meant sorting every time, which is the same problem the original program had. The standard library's red-black tree built the catalog a little faster than my AVL tree, while my tree printed the list faster in this test. In production code I would use std::map. I wrote my own tree because the goal of this enhancement is to show that I understand the rotations, and owning the code let me test each rotation directly.

I also met Outcome 4, using well-founded techniques and tools, with Google Test, a CMake build that downloads its test framework automatically, sanitizer builds, and standard graph algorithms used in real scheduling and dependency systems. For Outcome 5, the security mindset, I treated the catalog file and the keyboard as untrusted input. The loader limits line length, validates every course number, rejects self-referencing prerequisites, and cannot leave the program stuck in a loop or holding a half-loaded catalog. The enhancement also supports Outcome 2: the project README and benchmark write-up explain each decision for a reader who has not seen the code.

I have one update to my outcome-coverage plan. In my Module Four journal, I asked whether I should write my own AVL tree or use std::map. I chose to do both: the planner uses my AVL tree, and the benchmark measures it against std::map, so the comparison is backed by data either way. I also added two things that were not in my original plan, the std::map and hash table comparisons and a faster term planner, because the benchmarks showed they were needed. Otherwise, my plan is unchanged, and the database enhancement in Milestone Four will continue to build on Outcomes 4 and 5.

## Reflection

The most important thing I learned is that Big-O analysis tells you how an algorithm grows, but only measurement tells you what it costs. My Module One plan described the term planner as O(V + E). When I ran the benchmark, it took 139 milliseconds for 100,000 courses, far more than the topological sort it depends on. The cause was a loop that stepped through full terms one at a time, which my analysis had treated as free. I replaced it with a union-find structure that jumps straight to the next term with room (Cormen et al., 2022), and the time dropped to between 20 and 30 milliseconds across runs. Because a faster algorithm is only useful if it gives the same answer, I wrote a randomized test that compares the new planner with the simple version on 40 generated catalogs.

I also learned that tests find defects that a careful review misses. While writing the loader tests, I ran the original program on the sample file and found a bug that was not in my Milestone One code review. Every course without prerequisites listed its own title as a prerequisite. The original code called line.erase(0, pos + 1) after the last comma, and when there was no comma, pos was string::npos, the largest possible size_t value. Adding one wrapped it around to zero, so nothing was erased. The program had passed my CS-300 testing because I only checked courses that had prerequisites. A regression test now covers it. As a quality assurance engineer, this was a useful reminder that a defect can sit in working code for years when no test checks the right case.

The hardest technical challenge was writing the AVL rotations with std::unique_ptr. Using smart pointers means the tree cannot leak memory, but each rotation must move ownership of three nodes in exactly the right order, or a subtree is destroyed while it is still needed. I drew each rotation as a diagram in the code comments before writing it, and I wrote one test for each of the four cases that checks which key ends up at the root. To confirm the tests were meaningful, I deliberately removed the left-right rotation and the cycle reporting, and the related tests failed each time.

Other challenges were smaller but taught me a lot. Kahn's algorithm can return many valid orders, so I seeded its queue in sorted order to make its output repeatable and testable. I made the tree traversal and the depth-first search iterative so a very large catalog cannot overflow the call stack. Making the benchmark fair also took care. My first version of the vector test shuffled the data inside the timed section, which inflated the original program's time, so I moved that work outside the timer. Each of these decisions came from asking how I would prove the program was correct and fast, not just whether it ran.

## References

Adelson-Velsky, G. M., & Landis, E. M. (1962). An algorithm for the organization of information. *Soviet Mathematics Doklady, 3*, 1259–1263.

Cormen, T. H., Leiserson, C. E., Rivest, R. L., & Stein, C. (2022). *Introduction to algorithms* (4th ed.). MIT Press.

Kahn, A. B. (1962). Topological sorting of large networks. *Communications of the ACM, 5*(11), 558–562. https://doi.org/10.1145/368996.369025
