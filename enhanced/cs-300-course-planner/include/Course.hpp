// Course.hpp
// CS-499 Milestone Three - Sam Herbst
//
// One course from the ABCU catalog. Course numbers are stored in upper case
// so lookups are case-insensitive ("csci200" finds "CSCI200").

#ifndef COURSE_HPP
#define COURSE_HPP

#include <string>
#include <vector>

struct Course {
    std::string number;                      // e.g. "CSCI200"
    std::string title;                       // e.g. "Data Structures"
    std::vector<std::string> prerequisites;  // direct prerequisites, upper case
};

#endif  // COURSE_HPP
