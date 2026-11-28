// main.cpp
// CS-499 Milestone Three - Enhancement Two: Algorithms and Data Structures
// Sam Herbst
//
// ABCU Computer Science Course Planner, version 2.0.
// Enhanced from my CS-300 Project Two (reference/ProjectTwo.cpp, October 2024).
//
// What changed from version 1:
//   - The catalog is an AVL tree instead of a vector: O(log n) lookups and an
//     O(n) sorted list instead of O(n) lookups and a re-sort on every print.
//   - A prerequisite graph adds a recommended course order (topological
//     sort), cycle detection, a full prerequisite chain, and a term planner.
//   - File and keyboard input are validated. A letter typed at the menu used
//     to put std::cin into an endless loop; file names with spaces now work.

#include <iostream>
#include <optional>
#include <string>

#include "CatalogLoader.hpp"
#include "CourseCatalog.hpp"
#include "PrerequisiteGraph.hpp"
#include "StringUtils.hpp"

namespace {

const char* const kDefaultFile = "data/ABCU_Advising_Program_Input.csv";
constexpr std::size_t kMaxWarningsShown = 10;
constexpr int kMaxCoursesPerTerm = 10;

// Reads one whole line. Returns nothing at end of input (Ctrl+D / Ctrl+Z),
// which the menu treats as Exit instead of looping forever.
std::optional<std::string> readLine(const std::string& prompt) {
    std::cout << prompt;
    std::string line;
    if (!std::getline(std::cin, line)) return std::nullopt;
    return text::trim(line);
}

bool requireCatalog(const CourseCatalog& catalog) {
    if (catalog.empty()) {
        std::cout << "No courses loaded yet. Choose option 1 first.\n";
        return false;
    }
    return true;
}

void printMessages(const std::string& heading, const std::vector<std::string>& messages) {
    if (messages.empty()) return;
    std::cout << heading << " (" << messages.size() << "):\n";
    for (std::size_t i = 0; i < messages.size() && i < kMaxWarningsShown; ++i) {
        std::cout << "  - " << messages[i] << '\n';
    }
    if (messages.size() > kMaxWarningsShown) {
        std::cout << "  ...and " << messages.size() - kMaxWarningsShown << " more.\n";
    }
}

void loadData(CourseCatalog& catalog) {
    const auto entered = readLine(std::string("Enter file name [") + kDefaultFile + "]: ");
    if (!entered) return;
    const std::string path = entered->empty() ? kDefaultFile : *entered;

    const LoadReport report = loader::loadFromFile(path, catalog);
    if (!report.fileOpened) {
        printMessages("Errors", report.errors);
        if (!catalog.empty()) std::cout << "The previously loaded catalog is unchanged.\n";
        return;
    }
    if (!report.succeeded()) {
        std::cout << "No valid courses were found in " << path << ".\n";
        printMessages("Errors", report.errors);
        if (!catalog.empty()) std::cout << "The previously loaded catalog is unchanged.\n";
        return;
    }

    std::cout << "Loaded " << report.coursesLoaded << " courses from " << path << ".\n";
    printMessages("Rejected lines", report.errors);
    printMessages("Warnings", report.warnings);

    const CourseOrder order = PrerequisiteGraph(catalog).courseOrder();
    if (order.hasCycle()) {
        std::cout << "Warning: circular prerequisites. These courses can never be scheduled:\n  ";
        for (std::size_t i = 0; i < order.inCycle.size(); ++i) {
            std::cout << (i ? ", " : "") << order.inCycle[i];
        }
        std::cout << '\n';
    }
}

void printCourseList(const CourseCatalog& catalog) {
    if (!requireCatalog(catalog)) return;
    std::cout << "Here is a sample schedule:\n\n";
    catalog.forEachSorted([](const Course& course) {
        std::cout << course.number << ", " << course.title << '\n';
    });
    std::cout << '\n';
}

void printCourse(const CourseCatalog& catalog) {
    if (!requireCatalog(catalog)) return;
    const auto entered = readLine("What course do you want to know about? ");
    if (!entered || entered->empty()) return;

    const Course* course = catalog.find(*entered);
    if (course == nullptr) {
        std::cout << "Course " << text::toUpper(*entered) << " not found.\n";
        return;
    }
    std::cout << course->number << ", " << course->title << '\n';
    std::cout << "Prerequisites: ";
    if (course->prerequisites.empty()) {
        std::cout << "None";
    }
    for (std::size_t i = 0; i < course->prerequisites.size(); ++i) {
        std::cout << (i ? ", " : "") << course->prerequisites[i];  // no trailing comma
    }
    std::cout << '\n';
}

void printPrerequisiteChain(const CourseCatalog& catalog) {
    if (!requireCatalog(catalog)) return;
    const auto entered = readLine("Show every prerequisite for which course? ");
    if (!entered || entered->empty()) return;

    const Course* course = catalog.find(*entered);
    if (course == nullptr) {
        std::cout << "Course " << text::toUpper(*entered) << " not found.\n";
        return;
    }
    const auto chain = PrerequisiteGraph(catalog).prerequisiteChain(course->number);
    if (chain.empty()) {
        std::cout << course->number << " has no prerequisites.\n";
        return;
    }
    std::cout << "Complete these before " << course->number << " (in this order):\n";
    for (const std::string& number : chain) {
        const Course* prereq = catalog.find(number);
        std::cout << "  " << number << ", " << (prereq ? prereq->title : "?") << '\n';
    }
}

void printCourseOrder(const CourseCatalog& catalog) {
    if (!requireCatalog(catalog)) return;
    const CourseOrder result = PrerequisiteGraph(catalog).courseOrder();
    std::cout << "Recommended order (every course comes after its prerequisites):\n";
    for (std::size_t i = 0; i < result.order.size(); ++i) {
        const Course* course = catalog.find(result.order[i]);
        std::cout << "  " << i + 1 << ". " << course->number << ", " << course->title << '\n';
    }
    if (result.hasCycle()) {
        std::cout << "Cannot be ordered because of circular prerequisites:\n";
        for (const std::string& number : result.inCycle) std::cout << "  " << number << '\n';
    }
}

void planTerms(const CourseCatalog& catalog) {
    if (!requireCatalog(catalog)) return;
    const auto entered = readLine("Maximum courses per term (1-" +
                                  std::to_string(kMaxCoursesPerTerm) + "): ");
    if (!entered) return;
    const std::optional<int> perTerm = text::parseInt(*entered);
    if (!perTerm || *perTerm < 1 || *perTerm > kMaxCoursesPerTerm) {
        std::cout << "Please enter a whole number from 1 to " << kMaxCoursesPerTerm << ".\n";
        return;
    }

    const TermPlan plan = PrerequisiteGraph(catalog).planTerms(static_cast<std::size_t>(*perTerm));
    for (std::size_t t = 0; t < plan.terms.size(); ++t) {
        std::cout << "Term " << t + 1 << ":\n";
        for (const std::string& number : plan.terms[t]) {
            std::cout << "  " << number << ", " << catalog.find(number)->title << '\n';
        }
    }
    if (!plan.unscheduled.empty()) {
        std::cout << "Not scheduled (circular prerequisites):";
        for (const std::string& number : plan.unscheduled) std::cout << ' ' << number;
        std::cout << '\n';
    }
}

void printMenu() {
    std::cout << "\n  1. Load Data Structure\n"
                 "  2. Print Course List\n"
                 "  3. Print Course\n"
                 "  4. Print Full Prerequisite Chain\n"
                 "  5. Print Recommended Course Order\n"
                 "  6. Plan Terms\n"
                 "  9. Exit\n\n";
}

}  // namespace

int main() {
    CourseCatalog catalog;
    std::cout << "Welcome to the ABCU course planner.\n";

    while (true) {
        printMenu();
        const auto entered = readLine("What would you like to do? ");
        if (!entered) break;  // end of input

        const std::optional<int> choice = text::parseInt(*entered);
        if (!choice) {
            std::cout << "\"" << *entered << "\" is not a valid option. Enter a number from the menu.\n";
            continue;
        }

        switch (*choice) {
            case 1: loadData(catalog); break;
            case 2: printCourseList(catalog); break;
            case 3: printCourse(catalog); break;
            case 4: printPrerequisiteChain(catalog); break;
            case 5: printCourseOrder(catalog); break;
            case 6: planTerms(catalog); break;
            case 9:
                std::cout << "Thank you for using the course planner!\n";
                return 0;
            default:
                std::cout << *choice << " is not a valid option.\n";
        }
    }
    std::cout << "\nThank you for using the course planner!\n";
    return 0;
}
