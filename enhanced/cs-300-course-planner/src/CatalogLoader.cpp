// CatalogLoader.cpp
// CS-499 Milestone Three - Sam Herbst

#include "CatalogLoader.hpp"

#include <algorithm>
#include <fstream>
#include <unordered_map>
#include <utility>

#include "StringUtils.hpp"

namespace loader {

namespace {

std::string at(std::size_t lineNumber) {
    return "Line " + std::to_string(lineNumber) + ": ";
}

// Excel and Notepad sometimes save a UTF-8 byte order mark at the start of
// the file. Left in place, it would become part of the first course number.
void stripByteOrderMark(std::string& line) {
    static const std::string kBom = "\xEF\xBB\xBF";
    if (line.compare(0, kBom.size(), kBom) == 0) line.erase(0, kBom.size());
}

}  // namespace

LoadReport loadFromStream(std::istream& input, CourseCatalog& catalog) {
    LoadReport report;
    report.fileOpened = true;
    catalog.clear();

    // Remembers where each course number first appeared, to report repeats.
    std::unordered_map<std::string, std::size_t> firstSeenOnLine;

    std::string line;
    std::size_t lineNumber = 0;
    while (std::getline(input, line)) {
        ++lineNumber;
        if (lineNumber == 1) stripByteOrderMark(line);
        if (text::trim(line).empty()) continue;  // blank lines are allowed
        ++report.linesRead;

        if (line.size() > kMaxLineLength) {
            report.errors.push_back(at(lineNumber) + "line is longer than " +
                                    std::to_string(kMaxLineLength) + " characters; skipped.");
            continue;
        }

        const std::vector<std::string> fields = text::splitCsv(line);
        if (fields.size() < 2 || fields[0].empty() || fields[1].empty()) {
            report.errors.push_back(at(lineNumber) +
                                    "expected a course number and a title; skipped.");
            continue;
        }

        Course course;
        course.number = text::toUpper(fields[0]);
        course.title = fields[1];
        if (!text::isValidCourseNumber(course.number)) {
            report.errors.push_back(at(lineNumber) + "\"" + fields[0] +
                                    "\" is not a valid course number; skipped.");
            continue;
        }

        for (std::size_t i = 2; i < fields.size(); ++i) {
            if (fields[i].empty()) continue;  // trailing commas from spreadsheet exports
            const std::string prereq = text::toUpper(fields[i]);
            if (!text::isValidCourseNumber(prereq)) {
                report.warnings.push_back(at(lineNumber) + "\"" + fields[i] +
                                          "\" is not a valid course number; prerequisite ignored.");
                continue;
            }
            if (prereq == course.number) {
                report.warnings.push_back(at(lineNumber) + course.number +
                                          " lists itself as a prerequisite; ignored.");
                continue;
            }
            if (std::find(course.prerequisites.begin(), course.prerequisites.end(), prereq) ==
                course.prerequisites.end()) {
                course.prerequisites.push_back(prereq);
            }
        }

        const auto seen = firstSeenOnLine.find(course.number);
        if (seen != firstSeenOnLine.end()) {
            ++report.duplicatesReplaced;
            report.warnings.push_back(at(lineNumber) + course.number +
                                      " already appeared on line " + std::to_string(seen->second) +
                                      "; this entry replaces it.");
        } else {
            firstSeenOnLine.emplace(course.number, lineNumber);
        }
        catalog.addOrUpdate(std::move(course));
    }

    // Second pass: every prerequisite must be a real course. This has to run
    // after the whole file is read, because a course may list a prerequisite
    // that appears later in the file. Cost: O(E log n) for E prerequisite links.
    catalog.forEachSorted([&](const Course& course) {
        for (const std::string& prereq : course.prerequisites) {
            if (!catalog.contains(prereq)) {
                report.warnings.push_back(course.number + ": prerequisite " + prereq +
                                          " is not in the catalog.");
            }
        }
    });

    report.coursesLoaded = catalog.size();
    return report;
}

LoadReport loadFromFile(const std::string& path, CourseCatalog& catalog) {
    std::ifstream file(path);
    if (!file.is_open()) {
        LoadReport report;
        report.errors.push_back("Unable to open file: " + path);
        return report;
    }

    CourseCatalog fresh;
    LoadReport report = loadFromStream(file, fresh);
    if (report.succeeded()) {
        catalog = std::move(fresh);
    }
    return report;
}

}  // namespace loader
