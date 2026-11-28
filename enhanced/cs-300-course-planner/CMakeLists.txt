cmake_minimum_required(VERSION 3.14)
project(ABCUCoursePlanner VERSION 2.0 LANGUAGES CXX)

set(CMAKE_CXX_STANDARD 17)
set(CMAKE_CXX_STANDARD_REQUIRED ON)
if(NOT CMAKE_BUILD_TYPE)
  set(CMAKE_BUILD_TYPE Release)
endif()

if(MSVC)
  add_compile_options(/W4)
else()
  add_compile_options(-Wall -Wextra -Wpedantic)
endif()

# Core library: everything except the menu, so tests and benchmarks can use it.
add_library(planner_core
  src/StringUtils.cpp
  src/CourseCatalog.cpp
  src/CatalogLoader.cpp
  src/PrerequisiteGraph.cpp
)
target_include_directories(planner_core PUBLIC include)

add_executable(course_planner src/main.cpp)
target_link_libraries(course_planner PRIVATE planner_core)

add_executable(benchmark benchmarks/benchmark.cpp)
target_link_libraries(benchmark PRIVATE planner_core)

# Unit tests (Google Test). Downloaded at configure time; pass
# -DFETCHCONTENT_SOURCE_DIR_GOOGLETEST=/path/to/googletest to build offline.
option(BUILD_TESTS "Build the Google Test suite" ON)
if(BUILD_TESTS)
  include(FetchContent)
  FetchContent_Declare(googletest
    URL https://github.com/google/googletest/archive/refs/tags/v1.15.2.zip
    DOWNLOAD_EXTRACT_TIMESTAMP TRUE)
  set(gtest_force_shared_crt ON CACHE BOOL "" FORCE)
  FetchContent_MakeAvailable(googletest)

  enable_testing()
  add_executable(planner_tests
    tests/test_avl_tree.cpp
    tests/test_catalog_loader.cpp
    tests/test_prerequisite_graph.cpp
    tests/test_string_utils.cpp
  )
  target_link_libraries(planner_tests PRIVATE planner_core GTest::gtest_main)
  target_compile_definitions(planner_tests PRIVATE
    TEST_DATA_DIR="${CMAKE_CURRENT_SOURCE_DIR}/data")
  include(GoogleTest)
  gtest_discover_tests(planner_tests)
endif()
