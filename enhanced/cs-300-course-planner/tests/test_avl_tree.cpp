// test_avl_tree.cpp
// CS-499 Milestone Three - Sam Herbst
//
// Each of the four rotation cases is triggered by inserting three keys in a
// specific order. If the rotation is correct, the middle key ends up at the
// root and the tree height is 2.

#include <gtest/gtest.h>

#include <algorithm>
#include <cmath>
#include <numeric>
#include <random>
#include <string>
#include <vector>

#include "AVLTree.hpp"

namespace {

AVLTree<int, int> treeFrom(const std::vector<int>& keys) {
    AVLTree<int, int> tree;
    for (int key : keys) tree.insertOrAssign(key, key * 10);
    return tree;
}

std::vector<int> keysInOrder(const AVLTree<int, int>& tree) {
    std::vector<int> keys;
    tree.inOrder([&](int key, int) { keys.push_back(key); });
    return keys;
}

}  // namespace

TEST(AVLTree, EmptyTree) {
    AVLTree<int, int> tree;
    EXPECT_TRUE(tree.empty());
    EXPECT_EQ(tree.height(), 0);
    EXPECT_EQ(tree.find(1), nullptr);
    EXPECT_EQ(tree.rootKey(), nullptr);
    EXPECT_TRUE(tree.isValid());
}

TEST(AVLTree, LeftLeftCaseRotatesRight) {
    auto tree = treeFrom({30, 20, 10});
    ASSERT_NE(tree.rootKey(), nullptr);
    EXPECT_EQ(*tree.rootKey(), 20);
    EXPECT_EQ(tree.height(), 2);
    EXPECT_TRUE(tree.isValid());
}

TEST(AVLTree, RightRightCaseRotatesLeft) {
    auto tree = treeFrom({10, 20, 30});
    EXPECT_EQ(*tree.rootKey(), 20);
    EXPECT_EQ(tree.height(), 2);
    EXPECT_TRUE(tree.isValid());
}

TEST(AVLTree, LeftRightCaseDoubleRotation) {
    auto tree = treeFrom({30, 10, 20});
    EXPECT_EQ(*tree.rootKey(), 20);
    EXPECT_EQ(tree.height(), 2);
    EXPECT_TRUE(tree.isValid());
}

TEST(AVLTree, RightLeftCaseDoubleRotation) {
    auto tree = treeFrom({10, 30, 20});
    EXPECT_EQ(*tree.rootKey(), 20);
    EXPECT_EQ(tree.height(), 2);
    EXPECT_TRUE(tree.isValid());
}

TEST(AVLTree, RotationDeeperInTreeKeepsBalance) {
    // Inserting 35 unbalances node 30 (not the root) and needs a Right-Left
    // rotation in the middle of the tree.
    auto tree = treeFrom({20, 10, 30, 5, 40, 35});
    EXPECT_TRUE(tree.isValid());
    EXPECT_EQ(keysInOrder(tree), (std::vector<int>{5, 10, 20, 30, 35, 40}));
}

TEST(AVLTree, DuplicateKeyUpdatesInsteadOfAdding) {
    using Tree = AVLTree<int, int>;
    Tree tree;
    EXPECT_EQ(tree.insertOrAssign(5, 1), Tree::InsertResult::Inserted);
    EXPECT_EQ(tree.insertOrAssign(5, 2), Tree::InsertResult::Updated);
    EXPECT_EQ(tree.size(), 1u);
    ASSERT_NE(tree.find(5), nullptr);
    EXPECT_EQ(*tree.find(5), 2);
}

TEST(AVLTree, SortedInputStaysLogarithmic) {
    // Sorted input is the worst case for a plain BST (height n). The
    // course file is usually close to sorted, so this case matters.
    AVLTree<int, int> tree;
    const int n = 100000;
    for (int i = 0; i < n; ++i) tree.insertOrAssign(i, i);
    EXPECT_EQ(tree.size(), static_cast<std::size_t>(n));
    EXPECT_TRUE(tree.isValid());
    // AVL height bound: h < 1.4405 * log2(n + 2) - 0.3277
    EXPECT_LT(tree.height(), 1.4405 * std::log2(n + 2.0));
}

TEST(AVLTree, RandomInsertsMatchSortedOrder) {
    std::vector<int> keys(5000);
    std::iota(keys.begin(), keys.end(), 0);
    std::mt19937 rng(499);
    std::shuffle(keys.begin(), keys.end(), rng);

    AVLTree<int, int> tree;
    for (int key : keys) {
        tree.insertOrAssign(key, key);
    }
    EXPECT_TRUE(tree.isValid());

    std::vector<int> expected(keys);
    std::sort(expected.begin(), expected.end());
    EXPECT_EQ(keysInOrder(tree), expected);
    for (int key : {0, 2500, 4999}) {
        ASSERT_NE(tree.find(key), nullptr);
        EXPECT_EQ(*tree.find(key), key);
    }
    EXPECT_EQ(tree.find(5000), nullptr);
    EXPECT_EQ(tree.find(-1), nullptr);
}

TEST(AVLTree, StringKeysUseAlphanumericOrder) {
    AVLTree<std::string, int> tree;
    for (const char* key : {"MATH201", "CSCI400", "CSCI100", "CSCI300", "CSCI101"}) {
        tree.insertOrAssign(key, 0);
    }
    std::vector<std::string> keys;
    tree.inOrder([&](const std::string& key, int) { keys.push_back(key); });
    EXPECT_EQ(keys, (std::vector<std::string>{"CSCI100", "CSCI101", "CSCI300", "CSCI400", "MATH201"}));
}

TEST(AVLTree, ClearEmptiesTree) {
    auto tree = treeFrom({1, 2, 3, 4});
    tree.clear();
    EXPECT_TRUE(tree.empty());
    EXPECT_EQ(tree.find(2), nullptr);
}
