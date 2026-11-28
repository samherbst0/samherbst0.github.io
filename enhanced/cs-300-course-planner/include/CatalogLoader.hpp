// CatalogLoader.hpp
// CS-499 Milestone Three - Sam Herbst
//
// Reads the ABCU course file into a CourseCatalog. The file is treated as
// untrusted input: every line is validated, and problems are reported with
// their line numbers instead of being silently stored or crashing the program.

#ifndef CATALOG_LOADER_HPP
#define CATALOG_LOADER_HPP

#include <cstddef>
#include <istream>
#include <string>
#include <vector>

#include "CourseCatalog.hpp"

struct LoadReport {
    bool fileOpened = false;
    std::size_t linesRead = 0;
    std::size_t coursesLoaded = 0;       // distinct courses in the catalog
    std::size_t duplicatesReplaced = 0;  // repeated course numbers in the file
    std::vector<std::string> errors;     // lines that were rejected
    std::vector<std::string> warnings;   // accepted, but worth a look

    bool succeeded() const { return fileOpened && coursesLoaded > 0; }
};

namespace loader {

// Longest line accepted. Anything longer is rejected rather than stored.
constexpr std::size_t kMaxLineLength = 1024;

// Parses every line of the stream into `catalog` (which is cleared first)
// and then checks that every prerequisite names a course in the catalog.
LoadReport loadFromStream(std::istream& input, CourseCatalog& catalog);

// Opens the file and loads it into a new catalog. `catalog` is replaced only
// if the load succeeded, so a bad file name never wipes data already loaded,
// and loading the same file twice never creates duplicate courses.
LoadReport loadFromFile(const std::string& path, CourseCatalog& catalog);

}  // namespace loader

#endif  // CATALOG_LOADER_HPP
