// CourseCatalog.cpp
// CS-499 Milestone Three - Sam Herbst

#include "CourseCatalog.hpp"

#include <utility>

#include "StringUtils.hpp"

CourseCatalog::InsertResult CourseCatalog::addOrUpdate(Course course) {
    course.number = text::toUpper(text::trim(course.number));
    const std::string key = course.number;
    return tree_.insertOrAssign(key, std::move(course));
}

const Course* CourseCatalog::find(const std::string& courseNumber) const {
    return tree_.find(text::toUpper(text::trim(courseNumber)));
}

bool CourseCatalog::contains(const std::string& courseNumber) const {
    return find(courseNumber) != nullptr;
}

std::vector<std::string> CourseCatalog::sortedNumbers() const {
    std::vector<std::string> numbers;
    numbers.reserve(tree_.size());
    tree_.inOrder([&](const std::string& key, const Course&) { numbers.push_back(key); });
    return numbers;
}
