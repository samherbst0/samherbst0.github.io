// test_prerequisite_graph.cpp
// CS-499 Milestone Three - Sam Herbst

#include <gtest/gtest.h>

#include <algorithm>
#include <random>
#include <sstream>
#include <string>
#include <unordered_map>

#include "CatalogLoader.hpp"
#include "PrerequisiteGraph.hpp"

namespace {

CourseCatalog catalogFrom(const std::string& csv) {
    std::istringstream input(csv);
    CourseCatalog catalog;
    loader::loadFromStream(input, catalog);
    return catalog;
}

CourseCatalog sampleCatalog() {
    CourseCatalog catalog;
    loader::loadFromFile(std::string(TEST_DATA_DIR) + "/ABCU_Advising_Program_Input.csv", catalog);
    return catalog;
}

// True if every course appears after all of its prerequisites.
bool respectsPrerequisites(const CourseCatalog& catalog, const std::vector<std::string>& order) {
    std::unordered_map<std::string, std::size_t> position;
    for (std::size_t i = 0; i < order.size(); ++i) position[order[i]] = i;
    bool ok = true;
    catalog.forEachSorted([&](const Course& course) {
        for (const auto& prereq : course.prerequisites) {
            if (position.count(prereq) && position.count(course.number) &&
                position[prereq] >= position[course.number]) {
                ok = false;
            }
        }
    });
    return ok;
}

}  // namespace

TEST(PrerequisiteGraph, CountsVerticesAndEdges) {
    const auto catalog = sampleCatalog();
    PrerequisiteGraph graph(catalog);
    EXPECT_EQ(graph.vertexCount(), 8u);
    EXPECT_EQ(graph.edgeCount(), 8u);  // 8 prerequisite links in the sample
}

TEST(PrerequisiteGraph, TopologicalOrderOfSampleCatalog) {
    const auto catalog = sampleCatalog();
    const CourseOrder result = PrerequisiteGraph(catalog).courseOrder();
    EXPECT_FALSE(result.hasCycle());
    EXPECT_EQ(result.order.size(), 8u);
    EXPECT_TRUE(respectsPrerequisites(catalog, result.order));
    // Deterministic: ties are broken alphanumerically.
    EXPECT_EQ(result.order, (std::vector<std::string>{"CSCI100", "MATH201", "CSCI101", "CSCI200",
                                                      "CSCI301", "CSCI300", "CSCI350", "CSCI400"}));
}

TEST(PrerequisiteGraph, DetectsTwoCourseCycle) {
    const auto catalog = catalogFrom("A100,Alpha,B100\nB100,Beta,A100\nC100,Gamma\n");
    const CourseOrder result = PrerequisiteGraph(catalog).courseOrder();
    EXPECT_TRUE(result.hasCycle());
    EXPECT_EQ(result.order, (std::vector<std::string>{"C100"}));
    EXPECT_EQ(result.inCycle, (std::vector<std::string>{"A100", "B100"}));
}

TEST(PrerequisiteGraph, CycleFileReportsBlockedCourses) {
    CourseCatalog catalog;
    loader::loadFromFile(std::string(TEST_DATA_DIR) + "/cycle_example.csv", catalog);
    const CourseOrder result = PrerequisiteGraph(catalog).courseOrder();
    ASSERT_TRUE(result.hasCycle());
    // CSCI200 -> CSCI210 -> CSCI220 -> CSCI200 is the cycle; CSCI300 depends
    // on it, so it is blocked too. CSCI100 and MATH201 can still be taken.
    EXPECT_EQ(result.inCycle, (std::vector<std::string>{"CSCI200", "CSCI210", "CSCI220", "CSCI300"}));
    EXPECT_EQ(result.order, (std::vector<std::string>{"CSCI100", "MATH201"}));
}

TEST(PrerequisiteGraph, PrerequisiteChainIncludesIndirect) {
    const auto catalog = sampleCatalog();
    const auto chain = PrerequisiteGraph(catalog).prerequisiteChain("csci400");
    std::vector<std::string> sorted(chain);
    std::sort(sorted.begin(), sorted.end());
    EXPECT_EQ(sorted, (std::vector<std::string>{"CSCI100", "CSCI101", "CSCI200", "CSCI300",
                                                "CSCI301", "CSCI350", "MATH201"}));
    EXPECT_TRUE(respectsPrerequisites(catalog, chain));
}

TEST(PrerequisiteGraph, ChainForCourseWithNoPrerequisitesIsEmpty) {
    const auto catalog = sampleCatalog();
    EXPECT_TRUE(PrerequisiteGraph(catalog).prerequisiteChain("CSCI100").empty());
    EXPECT_TRUE(PrerequisiteGraph(catalog).prerequisiteChain("NOPE100").empty());
}

TEST(PrerequisiteGraph, ChainTerminatesOnCycle) {
    const auto catalog = catalogFrom("A100,Alpha,B100\nB100,Beta,A100\n");
    const auto chain = PrerequisiteGraph(catalog).prerequisiteChain("A100");
    EXPECT_EQ(chain, (std::vector<std::string>{"B100"}));
}

TEST(PrerequisiteGraph, PlanTermsRespectsPrerequisitesAndLimit) {
    const auto catalog = sampleCatalog();
    PrerequisiteGraph graph(catalog);
    for (std::size_t limit = 1; limit <= 4; ++limit) {
        const TermPlan plan = graph.planTerms(limit);
        std::unordered_map<std::string, std::size_t> termOf;
        std::size_t total = 0;
        for (std::size_t t = 0; t < plan.terms.size(); ++t) {
            EXPECT_LE(plan.terms[t].size(), limit);
            for (const auto& number : plan.terms[t]) termOf[number] = t;
            total += plan.terms[t].size();
        }
        EXPECT_EQ(total, 8u);
        catalog.forEachSorted([&](const Course& course) {
            for (const auto& prereq : course.prerequisites) {
                EXPECT_LT(termOf[prereq], termOf[course.number])
                    << prereq << " must come before " << course.number;
            }
        });
    }
}

TEST(PrerequisiteGraph, PlanTermsWithRoomUsesLongestChain) {
    // The longest chain is CSCI100 > 101 > 200 > 300 > 350 > 400: six terms.
    const auto catalog = sampleCatalog();
    const TermPlan plan = PrerequisiteGraph(catalog).planTerms(10);
    EXPECT_EQ(plan.terms.size(), 6u);
    EXPECT_EQ(plan.terms[0], (std::vector<std::string>{"CSCI100", "MATH201"}));
}

TEST(PrerequisiteGraph, PlanTermsLeavesCycleUnscheduled) {
    CourseCatalog catalog;
    loader::loadFromFile(std::string(TEST_DATA_DIR) + "/cycle_example.csv", catalog);
    const TermPlan plan = PrerequisiteGraph(catalog).planTerms(3);
    EXPECT_EQ(plan.unscheduled.size(), 4u);
    ASSERT_EQ(plan.terms.size(), 1u);
    EXPECT_EQ(plan.terms[0], (std::vector<std::string>{"CSCI100", "MATH201"}));
}

TEST(PrerequisiteGraph, ZeroPerTermProducesEmptyPlan) {
    const auto catalog = sampleCatalog();
    EXPECT_TRUE(PrerequisiteGraph(catalog).planTerms(0).terms.empty());
}

TEST(PrerequisiteGraph, FastTermPlanMatchesSimpleReference) {
    // planTerms uses a union-find structure to skip full terms. This test
    // compares it with the straightforward version (step forward one term at
    // a time) on random catalogs, so the speed-up cannot change any result.
    std::mt19937 rng(2026);
    for (int trial = 0; trial < 40; ++trial) {
        const std::size_t n = 5 + rng() % 60;
        std::string csv;
        for (std::size_t i = 0; i < n; ++i) {
            csv += "C" + std::to_string(100 + i) + ",Course " + std::to_string(i);
            for (int k = 0; k < static_cast<int>(rng() % 4) && i > 0; ++k) {
                csv += ",C" + std::to_string(100 + rng() % i);
            }
            csv += "\n";
        }
        const auto catalog = catalogFrom(csv);
        PrerequisiteGraph graph(catalog);
        const std::size_t limit = 1 + rng() % 4;

        // Reference: the simple algorithm from my Module One pseudocode.
        std::vector<std::vector<std::string>> expected;
        std::unordered_map<std::string, std::size_t> termOf;
        for (const auto& number : graph.courseOrder().order) {
            std::size_t term = 1;
            for (const auto& prereq : catalog.find(number)->prerequisites) {
                term = std::max(term, termOf[prereq] + 1);
            }
            while (term <= expected.size() && expected[term - 1].size() >= limit) ++term;
            if (term > expected.size()) expected.resize(term);
            expected[term - 1].push_back(number);
            termOf[number] = term;
        }
        EXPECT_EQ(graph.planTerms(limit).terms, expected) << "trial " << trial;
    }
}
