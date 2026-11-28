// benchmark.cpp
// CS-499 Milestone Three - Sam Herbst
//
// Compares the original vector design from CS-300 against the enhanced AVL
// tree, and against two standard-library options from my Project One
// analysis: std::map (a red-black tree) and std::unordered_map (a hash table).
//
// For each catalog size it measures, using the median of several runs:
//   build   - insert every course
//   lookup  - 10,000 random course-number lookups
//   list    - produce the full alphanumeric course list once
// It also times the topological sort and the AVL tree height for sorted input.
//
// Build with optimizations (cmake -DCMAKE_BUILD_TYPE=Release) before running.

#include <algorithm>
#include <chrono>
#include <cmath>
#include <cstdio>
#include <functional>
#include <map>
#include <random>
#include <string>
#include <unordered_map>
#include <vector>

#include "CourseCatalog.hpp"
#include "PrerequisiteGraph.hpp"

namespace {

using Clock = std::chrono::steady_clock;
constexpr int kRuns = 5;
constexpr int kLookups = 10000;

// Volatile sink so the optimizer cannot delete the work being timed.
volatile std::size_t gSink = 0;

double medianMs(const std::function<void()>& work) {
    std::vector<double> times;
    for (int run = 0; run < kRuns; ++run) {
        const auto start = Clock::now();
        work();
        const auto end = Clock::now();
        times.push_back(std::chrono::duration<double, std::milli>(end - start).count());
    }
    std::sort(times.begin(), times.end());
    return times[times.size() / 2];
}

// Course numbers such as AAAA1000 ... with 4 letters and 4 digits, so they
// pass the same validation as real catalog entries.
std::string courseNumber(std::size_t i) {
    std::size_t block = i / 9000;
    std::string prefix(4, 'A');
    for (int p = 3; p >= 0; --p) {
        prefix[p] = static_cast<char>('A' + block % 26);
        block /= 26;
    }
    return prefix + std::to_string(1000 + i % 9000);
}

// Builds n courses. Each course gets 0-3 prerequisites chosen from courses
// with a lower index, so the prerequisite graph has no cycles.
std::vector<Course> makeCourses(std::size_t n, std::mt19937& rng) {
    std::vector<Course> courses(n);
    for (std::size_t i = 0; i < n; ++i) {
        courses[i].number = courseNumber(i);
        courses[i].title = "Generated Course " + std::to_string(i);
        if (i > 0) {
            std::uniform_int_distribution<int> howMany(0, 3);
            std::uniform_int_distribution<std::size_t> pick(i > 50 ? i - 50 : 0, i - 1);
            const int count = howMany(rng);
            for (int k = 0; k < count; ++k) {
                const std::string prereq = courseNumber(pick(rng));
                auto& list = courses[i].prerequisites;
                if (std::find(list.begin(), list.end(), prereq) == list.end()) list.push_back(prereq);
            }
        }
    }
    return courses;
}

// --- The original CS-300 design, reproduced exactly ------------------------
struct OriginalVectorCatalog {
    std::vector<Course> courses;
    void add(const Course& c) { courses.push_back(c); }
    const Course* find(const std::string& number) const {
        auto it = std::find_if(courses.begin(), courses.end(),
                               [&](const Course& c) { return c.number == number; });
        return it == courses.end() ? nullptr : &*it;
    }
    std::size_t printList() {  // sorts on every call, as printCourseList() did
        std::sort(courses.begin(), courses.end(),
                  [](const Course& a, const Course& b) { return a.number < b.number; });
        std::size_t total = 0;
        for (const auto& c : courses) total += c.title.size();
        return total;
    }
};

struct Row {
    std::size_t n;
    const char* name;
    double build;
    double lookup;
    double list;
};

}  // namespace

int main() {
    std::mt19937 rng(499);
    std::vector<Row> rows;

    std::printf("ABCU Course Planner benchmark (median of %d runs, %d lookups)\n\n", kRuns, kLookups);

    for (const std::size_t n : {1000u, 10000u, 100000u}) {
        std::vector<Course> courses = makeCourses(n, rng);
        std::vector<Course> shuffled(courses);
        std::shuffle(shuffled.begin(), shuffled.end(), rng);

        std::vector<std::string> queries;
        std::uniform_int_distribution<std::size_t> any(0, n - 1);
        for (int q = 0; q < kLookups; ++q) queries.push_back(courseNumber(any(rng)));

        // Original vector
        {
            OriginalVectorCatalog vec;
            const double build = medianMs([&] {
                vec = OriginalVectorCatalog{};
                for (const auto& c : shuffled) vec.add(c);
            });
            const double lookup = medianMs([&] {
                std::size_t found = 0;
                for (const auto& q : queries) found += vec.find(q) != nullptr;
                gSink = gSink + found;
            });
            // Each timed print starts from a fresh, unsorted copy (as after a
            // load), so the copy itself is made outside the timed region.
            std::vector<OriginalVectorCatalog> copies(kRuns, vec);
            int nextCopy = 0;
            const double list = medianMs([&] { gSink = gSink + copies[nextCopy++].printList(); });
            rows.push_back({n, "Original vector", build, lookup, list});
        }

        // Enhanced AVL tree
        {
            CourseCatalog catalog;
            const double build = medianMs([&] {
                catalog.clear();
                for (const auto& c : shuffled) catalog.addOrUpdate(c);
            });
            const double lookup = medianMs([&] {
                std::size_t found = 0;
                for (const auto& q : queries) found += catalog.find(q) != nullptr;
                gSink = gSink + found;
            });
            const double list = medianMs([&] {
                std::size_t total = 0;
                catalog.forEachSorted([&](const Course& c) { total += c.title.size(); });
                gSink = gSink + total;
            });
            rows.push_back({n, "AVL tree (enhanced)", build, lookup, list});

            // Graph algorithms on the same catalog
            PrerequisiteGraph* graphPtr = nullptr;
            const double graphBuild = medianMs([&] {
                delete graphPtr;
                graphPtr = new PrerequisiteGraph(catalog);
            });
            const double topo = medianMs([&] { gSink = gSink + graphPtr->courseOrder().order.size(); });
            const double plan = medianMs([&] { gSink = gSink + graphPtr->planTerms(4).terms.size(); });
            std::printf("n=%-7zu graph: V=%zu E=%zu  build %.2f ms  topological sort %.2f ms  "
                        "term plan %.2f ms\n",
                        n, graphPtr->vertexCount(), graphPtr->edgeCount(), graphBuild, topo, plan);
            delete graphPtr;

            // Worst case for a plain BST: courses inserted in sorted order.
            CourseCatalog sortedInput;
            for (const auto& c : courses) sortedInput.addOrUpdate(c);
            std::printf("          AVL height: shuffled input %d, sorted input %d "
                        "(log2 n = %.1f; a plain BST on sorted input would be %zu)\n",
                        catalog.treeHeight(), sortedInput.treeHeight(), std::log2(double(n)), n);
        }

        // std::map (red-black tree)
        {
            std::map<std::string, Course> map;
            const double build = medianMs([&] {
                map.clear();
                for (const auto& c : shuffled) map[c.number] = c;
            });
            const double lookup = medianMs([&] {
                std::size_t found = 0;
                for (const auto& q : queries) found += map.count(q);
                gSink = gSink + found;
            });
            const double list = medianMs([&] {
                std::size_t total = 0;
                for (const auto& [k, c] : map) total += c.title.size();
                gSink = gSink + total;
            });
            rows.push_back({n, "std::map (red-black)", build, lookup, list});
        }

        // std::unordered_map (hash table): fast lookup, but must sort to list
        {
            std::unordered_map<std::string, Course> hash;
            const double build = medianMs([&] {
                hash.clear();
                for (const auto& c : shuffled) hash[c.number] = c;
            });
            const double lookup = medianMs([&] {
                std::size_t found = 0;
                for (const auto& q : queries) found += hash.count(q);
                gSink = gSink + found;
            });
            const double list = medianMs([&] {
                std::vector<const Course*> ordered;
                ordered.reserve(hash.size());
                for (const auto& [k, c] : hash) ordered.push_back(&c);
                std::sort(ordered.begin(), ordered.end(),
                          [](const Course* a, const Course* b) { return a->number < b->number; });
                std::size_t total = 0;
                for (const Course* c : ordered) total += c->title.size();
                gSink = gSink + total;
            });
            rows.push_back({n, "std::unordered_map (hash)", build, lookup, list});
        }
        std::printf("\n");
    }

    std::printf("| Courses | Structure | Build (ms) | 10,000 lookups (ms) | Sorted list (ms) |\n");
    std::printf("|---|---|---|---|---|\n");
    for (const Row& r : rows) {
        std::printf("| %zu | %s | %.3f | %.3f | %.3f |\n", r.n, r.name, r.build, r.lookup, r.list);
    }
    return 0;
}
