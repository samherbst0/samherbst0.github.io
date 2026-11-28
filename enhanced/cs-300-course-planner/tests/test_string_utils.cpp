// test_string_utils.cpp
// CS-499 Milestone Three - Sam Herbst

#include <gtest/gtest.h>

#include "StringUtils.hpp"

TEST(StringUtils, TrimRemovesWhitespaceAndCarriageReturns) {
    EXPECT_EQ(text::trim("  CSCI100\r"), "CSCI100");
    EXPECT_EQ(text::trim("\t\r\n"), "");
    EXPECT_EQ(text::trim("Data Structures"), "Data Structures");
}

TEST(StringUtils, SplitCsvTrimsFieldsAndKeepsEmpties) {
    EXPECT_EQ(text::splitCsv("A100, Alpha ,B100,"),
              (std::vector<std::string>{"A100", "Alpha", "B100", ""}));
    EXPECT_EQ(text::splitCsv("A100"), (std::vector<std::string>{"A100"}));
}

TEST(StringUtils, CourseNumberFormat) {
    EXPECT_TRUE(text::isValidCourseNumber("CSCI100"));
    EXPECT_TRUE(text::isValidCourseNumber("MATH201"));
    EXPECT_TRUE(text::isValidCourseNumber("CS499H"));
    EXPECT_FALSE(text::isValidCourseNumber(""));
    EXPECT_FALSE(text::isValidCourseNumber("CSCI 100"));
    EXPECT_FALSE(text::isValidCourseNumber("100"));
    EXPECT_FALSE(text::isValidCourseNumber("CSCI1O1"));
    EXPECT_FALSE(text::isValidCourseNumber("CSCI100;DROP"));
    EXPECT_FALSE(text::isValidCourseNumber("TOOLONG100"));
}

TEST(StringUtils, ParseIntRejectsNonNumbers) {
    EXPECT_EQ(text::parseInt("3"), 3);
    EXPECT_EQ(text::parseInt(" 9 "), 9);
    EXPECT_FALSE(text::parseInt("abc").has_value());
    EXPECT_FALSE(text::parseInt("2x").has_value());
    EXPECT_FALSE(text::parseInt("").has_value());
    EXPECT_FALSE(text::parseInt("99999999999999").has_value());
}
