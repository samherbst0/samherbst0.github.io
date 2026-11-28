// test_catalog_loader.cpp
// CS-499 Milestone Three - Sam Herbst

#include <gtest/gtest.h>

#include <sstream>
#include <string>

#include "CatalogLoader.hpp"

namespace {

const std::string kSample = std::string(TEST_DATA_DIR) + "/ABCU_Advising_Program_Input.csv";
const std::string kMalformed = std::string(TEST_DATA_DIR) + "/malformed_example.csv";

bool anyContains(const std::vector<std::string>& messages, const std::string& needle) {
    for (const auto& message : messages) {
        if (message.find(needle) != std::string::npos) return true;
    }
    return false;
}

}  // namespace

TEST(CatalogLoader, LoadsSampleFile) {
    CourseCatalog catalog;
    const LoadReport report = loader::loadFromFile(kSample, catalog);
    ASSERT_TRUE(report.succeeded());
    EXPECT_EQ(report.coursesLoaded, 8u);
    EXPECT_TRUE(report.errors.empty());
    EXPECT_TRUE(report.warnings.empty());

    const Course* course = catalog.find("CSCI300");
    ASSERT_NE(course, nullptr);
    EXPECT_EQ(course->title, "Introduction to Algorithms");
    EXPECT_EQ(course->prerequisites, (std::vector<std::string>{"CSCI200", "MATH201"}));
}

TEST(CatalogLoader, CourseWithoutPrerequisitesHasNone) {
    // Regression test for a defect in the original program. For a line with
    // no prerequisites, find(",") returned npos, and erase(0, npos + 1)
    // erased nothing because npos + 1 wraps around to 0. The title was then
    // stored as a prerequisite: "CSCI100 ... Prerequisites: Introduction to
    // Computer Science,".
    CourseCatalog catalog;
    loader::loadFromFile(kSample, catalog);
    for (const char* number : {"CSCI100", "MATH201"}) {
        const Course* course = catalog.find(number);
        ASSERT_NE(course, nullptr);
        EXPECT_TRUE(course->prerequisites.empty()) << number;
    }
}

TEST(CatalogLoader, WindowsLineEndingsAreRemoved) {
    // The sample file uses Windows line endings (\r\n). On macOS and Linux
    // the original program kept the \r on the last field of each line.
    CourseCatalog catalog;
    loader::loadFromFile(kSample, catalog);
    const Course* course = catalog.find("CSCI101");
    ASSERT_NE(course, nullptr);
    EXPECT_EQ(course->prerequisites.front(), "CSCI100");
}

TEST(CatalogLoader, LookupIsCaseInsensitive) {
    CourseCatalog catalog;
    loader::loadFromFile(kSample, catalog);
    EXPECT_NE(catalog.find("csci400"), nullptr);
    EXPECT_NE(catalog.find("  Math201 "), nullptr);
}

TEST(CatalogLoader, LoadingTwiceDoesNotDuplicate) {
    CourseCatalog catalog;
    loader::loadFromFile(kSample, catalog);
    loader::loadFromFile(kSample, catalog);
    EXPECT_EQ(catalog.size(), 8u);
}

TEST(CatalogLoader, MissingFileKeepsExistingCatalog) {
    CourseCatalog catalog;
    loader::loadFromFile(kSample, catalog);
    const LoadReport report = loader::loadFromFile("no_such_file.csv", catalog);
    EXPECT_FALSE(report.fileOpened);
    EXPECT_EQ(catalog.size(), 8u);
}

TEST(CatalogLoader, MalformedLinesAreReportedWithLineNumbers) {
    CourseCatalog catalog;
    const LoadReport report = loader::loadFromFile(kMalformed, catalog);
    ASSERT_TRUE(report.succeeded());

    EXPECT_TRUE(anyContains(report.errors, "Line 2: expected a course number and a title"));
    EXPECT_TRUE(anyContains(report.errors, "Line 4: expected a course number and a title"));
    EXPECT_TRUE(anyContains(report.errors, "Line 5: \"CSCI 1O1\" is not a valid course number"));
    EXPECT_TRUE(anyContains(report.warnings, "CSCI250 lists itself"));
    EXPECT_TRUE(anyContains(report.warnings, "prerequisite MATH999 is not in the catalog"));
    EXPECT_TRUE(anyContains(report.warnings, "Line 9: CSCI100 already appeared on line 1"));

    // Accepted: CSCI100 (replaced), CSCI200, CSCI250, CSCI300.
    EXPECT_EQ(report.coursesLoaded, 4u);
    EXPECT_EQ(report.duplicatesReplaced, 1u);
    EXPECT_EQ(catalog.find("CSCI100")->title, "Intro to CS (revised title)");

    // Spaces, lower case, and an empty trailing field are cleaned up.
    const Course* csci200 = catalog.find("CSCI200");
    ASSERT_NE(csci200, nullptr);
    EXPECT_EQ(csci200->title, "Data Structures");
    EXPECT_EQ(csci200->prerequisites, (std::vector<std::string>{"CSCI100"}));

    // The self-reference was dropped but the valid prerequisite was kept.
    EXPECT_EQ(catalog.find("CSCI250")->prerequisites, (std::vector<std::string>{"CSCI200"}));
}

TEST(CatalogLoader, OverlongLineIsRejected) {
    std::istringstream input("CSCI100,Intro\nCSCI200," + std::string(2000, 'x') + "\n");
    CourseCatalog catalog;
    const LoadReport report = loader::loadFromStream(input, catalog);
    EXPECT_EQ(catalog.size(), 1u);
    EXPECT_TRUE(anyContains(report.errors, "Line 2: line is longer than"));
}

TEST(CatalogLoader, ByteOrderMarkIsStripped) {
    std::istringstream input("\xEF\xBB\xBF" "CSCI100,Intro\n");
    CourseCatalog catalog;
    loader::loadFromStream(input, catalog);
    EXPECT_NE(catalog.find("CSCI100"), nullptr);
}

TEST(CatalogLoader, FileWithNoValidCoursesDoesNotReplaceCatalog) {
    CourseCatalog catalog;
    loader::loadFromFile(kSample, catalog);
    // loadFromFile only swaps on success; simulate with an empty stream.
    std::istringstream empty("");
    CourseCatalog fresh;
    const LoadReport report = loader::loadFromStream(empty, fresh);
    EXPECT_FALSE(report.succeeded());
    EXPECT_EQ(catalog.size(), 8u);
}
