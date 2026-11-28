// PrerequisiteGraph.cpp
// CS-499 Milestone Three - Sam Herbst

#include "PrerequisiteGraph.hpp"

#include <algorithm>
#include <queue>
#include <utility>

#include "StringUtils.hpp"

PrerequisiteGraph::PrerequisiteGraph(const CourseCatalog& catalog) {
    // Vertices come from an in-order traversal, so index order is sorted
    // order. That makes every result below deterministic and readable.
    vertices_ = catalog.sortedNumbers();
    indexOf_.reserve(vertices_.size());
    for (std::size_t i = 0; i < vertices_.size(); ++i) indexOf_.emplace(vertices_[i], i);

    dependents_.assign(vertices_.size(), {});
    prerequisites_.assign(vertices_.size(), {});

    catalog.forEachSorted([&](const Course& course) {
        const std::size_t to = indexOf_.at(course.number);
        for (const std::string& prereq : course.prerequisites) {
            const auto from = indexOf_.find(prereq);
            if (from == indexOf_.end()) continue;  // missing course, reported at load
            dependents_[from->second].push_back(to);
            prerequisites_[to].push_back(from->second);
            ++edgeCount_;
        }
    });
}

CourseOrder PrerequisiteGraph::courseOrder() const {
    const std::size_t n = vertices_.size();
    std::vector<std::size_t> remaining(n);  // in-degree: unmet prerequisites
    for (std::size_t v = 0; v < n; ++v) remaining[v] = prerequisites_[v].size();

    std::queue<std::size_t> ready;
    for (std::size_t v = 0; v < n; ++v) {
        if (remaining[v] == 0) ready.push(v);
    }

    CourseOrder result;
    result.order.reserve(n);
    while (!ready.empty()) {
        const std::size_t current = ready.front();
        ready.pop();
        result.order.push_back(vertices_[current]);
        for (const std::size_t next : dependents_[current]) {
            if (--remaining[next] == 0) ready.push(next);
        }
    }

    // Courses never placed still have unmet prerequisites: a cycle blocks them.
    if (result.order.size() < n) {
        for (std::size_t v = 0; v < n; ++v) {
            if (remaining[v] > 0) result.inCycle.push_back(vertices_[v]);
        }
    }
    return result;
}

std::vector<std::string> PrerequisiteGraph::prerequisiteChain(const std::string& courseNumber) const {
    std::vector<std::string> chain;
    const auto start = indexOf_.find(text::toUpper(text::trim(courseNumber)));
    if (start == indexOf_.end()) return chain;

    // Iterative post-order DFS. A node is emitted after all of its own
    // prerequisites, so the chain reads in a valid order to take courses.
    std::vector<bool> visited(vertices_.size(), false);
    std::vector<std::pair<std::size_t, std::size_t>> stack;  // (vertex, next child index)
    visited[start->second] = true;
    stack.emplace_back(start->second, 0);

    while (!stack.empty()) {
        auto& [vertex, child] = stack.back();
        if (child < prerequisites_[vertex].size()) {
            const std::size_t prereq = prerequisites_[vertex][child++];
            if (!visited[prereq]) {
                visited[prereq] = true;
                stack.emplace_back(prereq, 0);
            }
        } else {
            if (vertex != start->second) chain.push_back(vertices_[vertex]);
            stack.pop_back();
        }
    }
    return chain;
}

TermPlan PrerequisiteGraph::planTerms(std::size_t maxPerTerm) const {
    TermPlan plan;
    if (maxPerTerm == 0) return plan;

    const CourseOrder sorted = courseOrder();
    plan.unscheduled = sorted.inCycle;

    // nextOpen is a union-find "skip list" over terms: following it from term
    // t reaches the first term at or after t that still has room. When a term
    // fills up, it is linked to the next term, and path compression keeps
    // later searches short. Without it, every course had to step through the
    // full terms one at a time: 139 ms at 100,000 courses, reduced to a few
    // milliseconds (see benchmarks/README).
    std::vector<std::size_t> nextOpen;  // index t -> candidate open term (1-based)
    auto findOpen = [&nextOpen](std::size_t term) {
        while (nextOpen.size() <= term) nextOpen.push_back(nextOpen.size());
        std::size_t root = term;
        while (nextOpen[root] != root) {
            root = nextOpen[root];
            if (nextOpen.size() <= root) nextOpen.push_back(nextOpen.size());
        }
        while (nextOpen[term] != root) {  // path compression
            const std::size_t next = nextOpen[term];
            nextOpen[term] = root;
            term = next;
        }
        return root;
    };

    std::vector<std::size_t> termOf(vertices_.size(), 0);  // 1-based term, 0 = unplaced
    for (const std::string& number : sorted.order) {
        const std::size_t v = indexOf_.at(number);

        // Earliest term is one after the latest prerequisite. Because we walk
        // in topological order, every prerequisite already has a term.
        std::size_t earliest = 1;
        for (const std::size_t prereq : prerequisites_[v]) {
            earliest = std::max(earliest, termOf[prereq] + 1);
        }
        const std::size_t term = findOpen(earliest);  // skip terms that are full
        if (term > plan.terms.size()) plan.terms.resize(term);
        plan.terms[term - 1].push_back(number);
        termOf[v] = term;
        if (plan.terms[term - 1].size() == maxPerTerm) nextOpen[term] = term + 1;
    }
    return plan;
}
