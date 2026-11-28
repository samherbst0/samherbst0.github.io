// PrerequisiteGraph.hpp
// CS-499 Milestone Three - Sam Herbst
//
// A directed graph of prerequisite relationships, stored as adjacency lists.
// There is an edge  prereq -> course  for every prerequisite link, so a valid
// order for taking courses is a topological order of this graph.
//
// V = number of courses, E = number of prerequisite links.
//   build                  O(V + E)
//   courseOrder (Kahn)     O(V + E), and finds every course caught in a cycle
//   prerequisiteChain(DFS) O(V + E) worst case
//   planTerms              about O(V + E): a union-find structure skips
//                          terms that are already full

#ifndef PREREQUISITE_GRAPH_HPP
#define PREREQUISITE_GRAPH_HPP

#include <cstddef>
#include <string>
#include <unordered_map>
#include <vector>

#include "CourseCatalog.hpp"

struct CourseOrder {
    std::vector<std::string> order;    // every course, prerequisites first
    std::vector<std::string> inCycle;  // courses that can never be scheduled

    bool hasCycle() const { return !inCycle.empty(); }
};

struct TermPlan {
    std::vector<std::vector<std::string>> terms;  // terms[0] is the first term
    std::vector<std::string> unscheduled;         // blocked by a prerequisite cycle
};

class PrerequisiteGraph {
public:
    // Builds the graph from the catalog. Prerequisites that are not in the
    // catalog are left out here; the loader has already reported them.
    explicit PrerequisiteGraph(const CourseCatalog& catalog);

    // Kahn's algorithm. Repeatedly takes a course with no remaining
    // prerequisites, adds it to the order, and removes its outgoing edges.
    // Any course that never reaches zero remaining prerequisites is part of,
    // or depends on, a prerequisite cycle.
    CourseOrder courseOrder() const;

    // Every direct and indirect prerequisite of the course, listed so that
    // each course appears after its own prerequisites. Uses an iterative
    // depth-first search with a visited set, so cycles cannot loop forever.
    std::vector<std::string> prerequisiteChain(const std::string& courseNumber) const;

    // Groups the courses into terms of at most maxPerTerm courses, placing
    // each course in the earliest term after all of its prerequisites.
    TermPlan planTerms(std::size_t maxPerTerm) const;

    std::size_t vertexCount() const { return vertices_.size(); }
    std::size_t edgeCount() const { return edgeCount_; }

private:
    std::vector<std::string> vertices_;  // sorted course numbers
    std::unordered_map<std::string, std::size_t> indexOf_;
    std::vector<std::vector<std::size_t>> dependents_;     // prereq -> courses that need it
    std::vector<std::vector<std::size_t>> prerequisites_;  // course -> its prerequisites
    std::size_t edgeCount_ = 0;
};

#endif  // PREREQUISITE_GRAPH_HPP
