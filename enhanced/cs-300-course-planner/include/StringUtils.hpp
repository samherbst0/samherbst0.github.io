// StringUtils.hpp
// CS-499 Milestone Three - Sam Herbst
//
// Small text helpers used to clean untrusted input from the catalog file and
// the keyboard before it reaches the data structures.

#ifndef STRING_UTILS_HPP
#define STRING_UTILS_HPP

#include <optional>
#include <string>
#include <vector>

namespace text {

// Removes spaces, tabs, carriage returns (Windows line endings), and newlines
// from both ends of the string.
std::string trim(const std::string& value);

// ASCII upper case, used to normalize course numbers.
std::string toUpper(std::string value);

// Splits one CSV line on commas and trims each field.
std::vector<std::string> splitCsv(const std::string& line);

// True if the value looks like a course number: 1-4 letters followed by
// 1-4 digits and an optional trailing letter (CSCI100, MATH201, CS499H).
bool isValidCourseNumber(const std::string& value);

// Parses a whole line as an integer. Returns nothing for text such as "abc",
// "2x", or an empty line, instead of leaving std::cin in a failed state.
std::optional<int> parseInt(const std::string& value);

}  // namespace text

#endif  // STRING_UTILS_HPP
