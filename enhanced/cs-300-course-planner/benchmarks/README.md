# Benchmark Results

Run with `./build/benchmark` after a Release build. Measured November 16, 2026 on a Linux virtual machine (2 cores, Intel Xeon 2.1 GHz, GCC 13.3, `-O3` Release build). Each number is the median of 5 runs. Catalogs are generated with 0-3 prerequisites per course (about 1.5 on average).

```
ABCU Course Planner benchmark (median of 5 runs, 10000 lookups)

n=1000    graph: V=1000 E=1453  build 0.30 ms  topological sort 0.02 ms  term plan 0.10 ms
          AVL height: shuffled input 12, sorted input 10 (log2 n = 10.0; a plain BST on sorted input would be 1000)

n=10000   graph: V=10000 E=14942  build 4.07 ms  topological sort 0.36 ms  term plan 1.42 ms
          AVL height: shuffled input 16, sorted input 14 (log2 n = 13.3; a plain BST on sorted input would be 10000)

n=100000  graph: V=100000 E=147858  build 86.23 ms  topological sort 4.43 ms  term plan 20.03 ms
          AVL height: shuffled input 20, sorted input 17 (log2 n = 16.6; a plain BST on sorted input would be 100000)

| Courses | Structure | Build (ms) | 10,000 lookups (ms) | Sorted list (ms) |
|---|---|---|---|---|
| 1000 | Original vector | 0.104 | 17.730 | 0.440 |
| 1000 | AVL tree (enhanced) | 0.538 | 1.845 | 0.003 |
| 1000 | std::map (red-black) | 0.292 | 1.358 | 0.009 |
| 1000 | std::unordered_map (hash) | 0.154 | 0.197 | 0.124 |
| 10000 | Original vector | 1.205 | 191.509 | 2.269 |
| 10000 | AVL tree (enhanced) | 7.055 | 2.883 | 0.070 |
| 10000 | std::map (red-black) | 5.291 | 2.411 | 0.482 |
| 10000 | std::unordered_map (hash) | 4.163 | 0.555 | 2.736 |
| 100000 | Original vector | 25.725 | 1966.561 | 28.628 |
| 100000 | AVL tree (enhanced) | 160.944 | 5.558 | 1.729 |
| 100000 | std::map (red-black) | 136.126 | 4.980 | 6.487 |
| 100000 | std::unordered_map (hash) | 38.094 | 0.535 | 32.018 |
```

## What the numbers show

- **Lookups:** the original linear search grows with the catalog size. At 100,000 courses, 10,000 lookups took about 1,967 ms with the vector and about 5.6 ms with the AVL tree, roughly 350 times faster.
- **Sorted list:** the original sorts the whole vector on every print. The AVL tree walks its nodes in order without sorting: 28.6 ms down to 1.7 ms at 100,000 courses.
- **Build:** this is the cost of the change. Inserting into a balanced tree is O(log n) per course instead of O(1), so building the catalog is about 6 times slower at 100,000 courses (25.7 ms to 160.9 ms). The catalog is loaded once and read many times, so the trade is worth it.
- **std::map:** the standard library's red-black tree performs about the same as my AVL tree for lookups and builds slightly faster. My AVL tree printed the sorted list faster in these runs. In production code I would use `std::map`; I wrote my own tree to show I understand the rotations and to test them directly.
- **Hash table:** `std::unordered_map` has the fastest lookups (O(1) on average), but it keeps no order, so printing the sorted list means sorting every time, which is the same problem the original had. This matches my CS-300 Project One analysis.
- **Tree height:** with courses inserted in sorted order, which is how a real catalog file usually arrives, a plain binary search tree would have height n. The AVL tree stays at 17 for 100,000 courses.
- **Term planner:** the first version stepped through full terms one at a time and took 139 ms at 100,000 courses with 4 courses per term. A union-find "next open term" structure brought it to about 20-30 ms. A randomized test checks that both versions produce identical plans.
