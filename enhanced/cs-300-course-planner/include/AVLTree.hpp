// AVLTree.hpp
// CS-499 Milestone Three - Enhancement Two: Algorithms and Data Structures
// Sam Herbst
//
// A self-balancing binary search tree (AVL tree) that maps keys to values.
//
// Why an AVL tree: my CS-300 Project One runtime analysis compared a vector,
// a hash table, and a binary search tree for the course catalog. A plain BST
// keeps courses in sorted order but degrades to O(n) when the input file is
// already sorted (it becomes a linked list). An AVL tree rebalances after
// every insert, so its height stays under about 1.44 * log2(n) and every
// lookup is O(log n) no matter what order the file is in.
//
// Complexity (n = number of keys):
//   insertOrAssign  O(log n)   one root-to-leaf path plus at most two rotations
//   find            O(log n)
//   inOrder         O(n)       visits every node once, already in sorted order
//   height / size   O(1)

#ifndef AVL_TREE_HPP
#define AVL_TREE_HPP

#include <algorithm>
#include <cstddef>
#include <functional>
#include <memory>
#include <stack>
#include <utility>

template <typename Key, typename Value, typename Compare = std::less<Key>>
class AVLTree {
public:
    // Result of an insert: was a new node created, or an existing key updated?
    enum class InsertResult { Inserted, Updated };

    AVLTree() = default;
    AVLTree(AVLTree&&) noexcept = default;
    AVLTree& operator=(AVLTree&&) noexcept = default;
    AVLTree(const AVLTree&) = delete;             // nodes are uniquely owned
    AVLTree& operator=(const AVLTree&) = delete;

    // Insert a key, or replace the value if the key already exists.
    // A duplicate key never creates a second node (the original program
    // appended a duplicate course every time the file was loaded again).
    InsertResult insertOrAssign(const Key& key, Value value) {
        bool inserted = false;
        root_ = insert(std::move(root_), key, std::move(value), inserted);
        if (inserted) {
            ++size_;
            return InsertResult::Inserted;
        }
        return InsertResult::Updated;
    }

    // Returns a pointer to the value, or nullptr if the key is not present.
    const Value* find(const Key& key) const {
        const Node* node = root_.get();
        while (node != nullptr) {
            if (compare_(key, node->key)) {
                node = node->left.get();
            } else if (compare_(node->key, key)) {
                node = node->right.get();
            } else {
                return &node->value;
            }
        }
        return nullptr;
    }

    bool contains(const Key& key) const { return find(key) != nullptr; }

    // Visit every key/value pair in ascending key order. Iterative, so a
    // very large tree cannot overflow the call stack during traversal.
    template <typename Visitor>
    void inOrder(Visitor&& visit) const {
        std::stack<const Node*> pending;
        const Node* current = root_.get();
        while (current != nullptr || !pending.empty()) {
            while (current != nullptr) {
                pending.push(current);
                current = current->left.get();
            }
            current = pending.top();
            pending.pop();
            visit(current->key, current->value);
            current = current->right.get();
        }
    }

    std::size_t size() const { return size_; }
    bool empty() const { return size_ == 0; }
    int height() const { return heightOf(root_); }

    void clear() {
        root_.reset();
        size_ = 0;
    }

    // Test hook: key at the root, used to confirm which rotation ran.
    const Key* rootKey() const { return root_ ? &root_->key : nullptr; }

    // Test hook: verifies BST ordering, stored heights, and the AVL balance
    // rule (|left height - right height| <= 1) at every node.
    bool isValid() const {
        int ignored = 0;
        return validate(root_.get(), nullptr, nullptr, ignored);
    }

private:
    struct Node {
        Key key;
        Value value;
        int height = 1;
        std::unique_ptr<Node> left;
        std::unique_ptr<Node> right;
        Node(const Key& k, Value v) : key(k), value(std::move(v)) {}
    };
    using NodePtr = std::unique_ptr<Node>;

    NodePtr root_;
    std::size_t size_ = 0;
    Compare compare_;

    static int heightOf(const NodePtr& node) { return node ? node->height : 0; }

    static void updateHeight(Node& node) {
        node.height = 1 + std::max(heightOf(node.left), heightOf(node.right));
    }

    static int balanceOf(const Node& node) {
        return heightOf(node.left) - heightOf(node.right);
    }

    /*
            y                x
           / \              / \
          x   C    -->     A   y
         / \                  / \
        A   B                B   C
    */
    static NodePtr rotateRight(NodePtr y) {
        NodePtr x = std::move(y->left);
        y->left = std::move(x->right);
        updateHeight(*y);
        x->right = std::move(y);
        updateHeight(*x);
        return x;
    }

    /*
          x                    y
         / \                  / \
        A   y      -->       x   C
           / \              / \
          B   C            A   B
    */
    static NodePtr rotateLeft(NodePtr x) {
        NodePtr y = std::move(x->right);
        x->right = std::move(y->left);
        updateHeight(*x);
        y->left = std::move(x);
        updateHeight(*y);
        return y;
    }

    NodePtr insert(NodePtr node, const Key& key, Value value, bool& inserted) {
        if (!node) {
            inserted = true;
            return std::make_unique<Node>(key, std::move(value));
        }
        if (compare_(key, node->key)) {
            node->left = insert(std::move(node->left), key, std::move(value), inserted);
        } else if (compare_(node->key, key)) {
            node->right = insert(std::move(node->right), key, std::move(value), inserted);
        } else {
            node->value = std::move(value);  // duplicate key: update in place
            return node;                     // shape unchanged, no rebalance needed
        }

        updateHeight(*node);
        const int balance = balanceOf(*node);

        if (balance > 1) {                              // left side too tall
            if (compare_(node->left->key, key)) {       // Left-Right case
                node->left = rotateLeft(std::move(node->left));
            }
            return rotateRight(std::move(node));        // Left-Left case
        }
        if (balance < -1) {                             // right side too tall
            if (compare_(key, node->right->key)) {      // Right-Left case
                node->right = rotateRight(std::move(node->right));
            }
            return rotateLeft(std::move(node));         // Right-Right case
        }
        return node;
    }

    bool validate(const Node* node, const Key* low, const Key* high, int& heightOut) const {
        if (node == nullptr) {
            heightOut = 0;
            return true;
        }
        if (low != nullptr && !compare_(*low, node->key)) return false;
        if (high != nullptr && !compare_(node->key, *high)) return false;
        int leftHeight = 0;
        int rightHeight = 0;
        if (!validate(node->left.get(), low, &node->key, leftHeight)) return false;
        if (!validate(node->right.get(), &node->key, high, rightHeight)) return false;
        if (leftHeight - rightHeight > 1 || rightHeight - leftHeight > 1) return false;
        heightOut = 1 + std::max(leftHeight, rightHeight);
        return heightOut == node->height;
    }
};

#endif  // AVL_TREE_HPP
