// CourseCatalog.hpp
// CS-499 Milestone Three - Sam Herbst
//
// The course catalog, stored in an AVL tree keyed by course number.
// Replaces the original global std::vector<Course>.
//
//                     Original (vector)            Enhanced (AVL tree)
//   find one course   O(n) linear find_if          O(log n)
//   sorted list       O(n log n) sort every print  O(n) in-order traversal
//   add a course      O(1) push_back (duplicates)  O(log n), duplicates update

#ifndef COURSE_CATALOG_HPP
#define COURSE_CATALOG_HPP

#include <cstddef>
#include <string>
#include <vector>

#include "AVLTree.hpp"
#include "Course.hpp"

class CourseCatalog {
public:
    using InsertResult = AVLTree<std::string, Course>::InsertResult;

    // Adds the course, or replaces an existing course with the same number.
    InsertResult addOrUpdate(Course course);

    // Case-insensitive lookup. Returns nullptr if the course is not found.
    const Course* find(const std::string& courseNumber) const;
    bool contains(const std::string& courseNumber) const;

    // Visits every course in alphanumeric order of course number.
    template <typename Visitor>
    void forEachSorted(Visitor&& visit) const {
        tree_.inOrder([&](const std::string&, const Course& course) { visit(course); });
    }

    // All course numbers in alphanumeric order.
    std::vector<std::string> sortedNumbers() const;

    std::size_t size() const { return tree_.size(); }
    bool empty() const { return tree_.empty(); }
    int treeHeight() const { return tree_.height(); }
    void clear() { tree_.clear(); }

private:
    AVLTree<std::string, Course> tree_;
};

#endif  // COURSE_CATALOG_HPP
