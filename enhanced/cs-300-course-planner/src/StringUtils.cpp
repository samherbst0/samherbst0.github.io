// StringUtils.cpp
// CS-499 Milestone Three - Sam Herbst

#include "StringUtils.hpp"

#include <cctype>
#include <climits>
#include <cstdlib>
#include <cerrno>

namespace text {

namespace {
bool isTrimChar(char c) {
    return c == ' ' || c == '\t' || c == '\r' || c == '\n' || c == '\f' || c == '\v';
}
}  // namespace

std::string trim(const std::string& value) {
    std::size_t start = 0;
    std::size_t end = value.size();
    while (start < end && isTrimChar(value[start])) ++start;
    while (end > start && isTrimChar(value[end - 1])) --end;
    return value.substr(start, end - start);
}

std::string toUpper(std::string value) {
    for (char& c : value) {
        c = static_cast<char>(std::toupper(static_cast<unsigned char>(c)));
    }
    return value;
}

std::vector<std::string> splitCsv(const std::string& line) {
    std::vector<std::string> fields;
    std::size_t start = 0;
    while (true) {
        const std::size_t comma = line.find(',', start);
        if (comma == std::string::npos) {
            fields.push_back(trim(line.substr(start)));
            break;
        }
        fields.push_back(trim(line.substr(start, comma - start)));
        start = comma + 1;
    }
    return fields;
}

bool isValidCourseNumber(const std::string& value) {
    std::size_t i = 0;
    std::size_t letters = 0;
    while (i < value.size() && std::isalpha(static_cast<unsigned char>(value[i]))) {
        ++i;
        ++letters;
    }
    std::size_t digits = 0;
    while (i < value.size() && std::isdigit(static_cast<unsigned char>(value[i]))) {
        ++i;
        ++digits;
    }
    if (i < value.size() && std::isalpha(static_cast<unsigned char>(value[i]))) {
        ++i;  // optional suffix letter, e.g. an honors section
    }
    return i == value.size() && letters >= 1 && letters <= 4 && digits >= 1 && digits <= 4;
}

std::optional<int> parseInt(const std::string& value) {
    const std::string cleaned = trim(value);
    if (cleaned.empty() || cleaned.size() > 9) return std::nullopt;
    char* end = nullptr;
    errno = 0;
    const long parsed = std::strtol(cleaned.c_str(), &end, 10);
    if (errno != 0 || end == cleaned.c_str() || *end != '\0') return std::nullopt;
    if (parsed < INT_MIN || parsed > INT_MAX) return std::nullopt;
    return static_cast<int>(parsed);
}

}  // namespace text
