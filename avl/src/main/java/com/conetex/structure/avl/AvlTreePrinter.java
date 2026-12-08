package com.conetex.structure.avl;

import java.util.*;

/**
 * Correct boxed ASCII visualization for AVL tree.
 * 
 * This uses a cleaner layout algorithm where:
 * - Nodes are vertically positioned by depth
 * - Nodes are horizontally positioned by in-order traversal index
 * - Edges (/ \) connect parent to child below, without overlapping
 */
public class AvlTreePrinter {

    @FunctionalInterface
    public interface KeyStringProvider<K extends Comparable<K>, V> {
        String format(AvlTree.Node<K, V> node);
    }

    /**
     * Visualizes a subtree as an ASCII art representation
     * using a canvas-based algorithm.
     * Underscore lines (_) indicate the amplitude of each node.
     * Shows complete AVL subtrees up to maxDepth, with deeper nodes shown as "...".
     */
    public static <K extends Comparable<K>, V> String printNodes(AvlTree.AbstractNode<K, V> root, int maxDepth, String leafRepresentation , String hiddenSubTreeRepresentation, KeyStringProvider<K, V> keyStringProvider) {
        if (root == null) {
            return "";
        }

        int rootHeight = root.height();
        NodeLayout leaf = new NodeLayout(leafRepresentation);
        NodeLayout invisibleSubtree = new NodeLayout(hiddenSubTreeRepresentation);
        NodeLayout layout = layoutNode((AvlTree.Node<K, V>)root, 1, maxDepth, leaf, invisibleSubtree, keyStringProvider);
        return layout.toString();
    }

    /**
     * Internal class to hold layout information for a subtree.
     * Tracks where the node's key is positioned within the total width.
     * Line indices are RELATIVE to this subtree's root (0 = this node's key line).
     */
    private static class NodeLayout {
        final Map<Integer, String> lines;  // map of lineIndex (relative) -> line content
        final int width;                   // total width of this subtree
        final int keyCol;                  // column position where this node's key starts
        final int keyLen;                  // length of the key at this node
        int maxLineIdx;                    // highest line index used

        NodeLayout(int width, int keyCol, int keyLen) {
            this.width = width;
            this.keyCol = keyCol;
            this.keyLen = keyLen;
            this.lines = new TreeMap<>();
            this.maxLineIdx = -1;
        }

        void setLine(int idx, String content) {
            lines.put(idx, content);
            maxLineIdx = Math.max(maxLineIdx, idx);
        }

        NodeLayout(String content) {
            this.width = content.length();
            this.keyCol = 0;
            this.keyLen = content.length();
            this.lines = new TreeMap<>();
            lines.put(0, content);
            maxLineIdx = 0;
        }

        String getLine(int idx) {
            return lines.getOrDefault(idx, "");
        }

        @Override
        public String toString() {
            StringBuilder sb = new StringBuilder();
            for (int i = 0; i <= maxLineIdx; i++) {
                String line = getLine(i);
                String trimmed = line.replaceAll(" +$", "");  // remove trailing spaces
                sb.append(trimmed).append("\n");
            }
            String result = sb.toString();
            return result.replaceAll("\n+$", "");  // remove trailing newlines
        }
    }

    private static <K extends Comparable<K>, V> NodeLayout layoutNode(
            AvlTree.Node<K, V> node,
            int currentDepth,
            int maxDepth,
            NodeLayout leaf,
            NodeLayout invisibleSubTree,
            KeyStringProvider<K, V> keyStringProvider

    ) {


        if (node == null) {
            //NodeLayout layout = new NodeLayout(1, 0, 1);
            //layout.setLine(0, " ");  // Use relative index 0, not absolute
            //return new NodeLayout("");
            return leaf;
        }
        int nodeHeight = node.height();
        //int depth = rootHeight - nodeHeight;

        // If we're at max depth, show placeholder
        if (currentDepth >= maxDepth) {
            NodeLayout layout = new NodeLayout(3, 0, 3);
            layout.setLine(0, "...");  // Use relative index 0, not absolute
            //return layout;
            return invisibleSubTree;
        }

        // Line indices are RELATIVE to this node (0 = key line)
        int keyLineIdx = 0;        // line for this node's key
        int connLineIdx = 1;       // line for connections (/ \)

        // Process children
        AvlTree.AbstractNode<K, V> leftChild = node.left();
        AvlTree.AbstractNode<K, V> rightChild = node.right();

        NodeLayout leftLayout = null;
        NodeLayout rightLayout = null;

        //if (leftChild != null) {
        leftLayout = layoutNode((AvlTree.Node<K, V>)leftChild, currentDepth + 1, maxDepth,
                leaf,
                invisibleSubTree,
                keyStringProvider);
        //}
        //if (rightChild != null) {
        rightLayout = layoutNode((AvlTree.Node<K, V>)rightChild, currentDepth + 1, maxDepth,
                leaf,
                invisibleSubTree,
                keyStringProvider);
        //}

        String keyStr = keyStringProvider.format(node);
        int keyLen = keyStr.length();

        // Width calculation: only existing children contribute to width
        int leftWidth, rightWidth;
        leftWidth = (leftLayout != null) ? leftLayout.width : 0;
        rightWidth = (rightLayout != null) ? rightLayout.width : 0;
        int totalWidth = leftWidth + keyLen + rightWidth;
        int keyCol = leftWidth;

        // Virtual widths for proper connector positioning (for null children)
        int virtualLeftWidth = Math.max(1, leftWidth);
        int virtualRightWidth = Math.max(1, rightWidth);

        NodeLayout layout = new NodeLayout(totalWidth, keyCol, keyLen);

        // Build key line with REAL widths (not virtual)
        StringBuilder keyLineBuilder = new StringBuilder();
        for (int i = 0; i < leftWidth; i++) {
            keyLineBuilder.append("_");
        }
        keyLineBuilder.append(keyStr);
        for (int i = 0; i < rightWidth; i++) {
            keyLineBuilder.append("_");
        }
        String keyLine = keyLineBuilder.toString();

        // Build connection line with smart positioning using REAL coordinates
        // "/" should be over last character of left child's key
        // "\" should be over first character of right child's key
        StringBuilder connBuilder = new StringBuilder();

        // Draw "/" for left child - positioned over the left child's key
        int slashPos;
        if (leftLayout != null && leftLayout.keyLen > 0 ) {
            // Position "/" over last char of the left child's key
            slashPos = leftLayout.keyCol + leftLayout.keyLen - 1;
        } else {
            // No left child - position "/" over center of virtual child (virtual width = 1)
            slashPos = leftLayout.keyCol + leftLayout.keyLen;
        }
        while (connBuilder.length() < slashPos) {
            connBuilder.append(" ");
        }
        connBuilder.append("/");

        // Draw "\" for right child - positioned over the right child's key
        int backslashPos;
        if (rightLayout != null && rightLayout.keyLen > 0 ) {
            // Position "\" over position 0 of the right child's key
            backslashPos = leftWidth + keyLen + rightLayout.keyCol;
        } else {
            // No right child - position "\" over center of virtual child (virtual width = 1)
            backslashPos = leftWidth + keyLen + rightLayout.keyCol - 1;
        }
        while (connBuilder.length() < backslashPos) {
            connBuilder.append(" ");
        }
        connBuilder.append("\\");

        // Pad connector line to match key line length for consistent processing
        StringBuilder connLineBuilder = new StringBuilder(connBuilder.toString());
        while (connLineBuilder.length() < keyLine.length()) {
            connLineBuilder.append(" ");
        }
        String connLine = connLineBuilder.toString();

        // Clean up underscores: replace underscore DIRECTLY UNDER "/" and "\" with spaces
        char[] keyChars = keyLine.toCharArray();
        int slashIdx = connLine.indexOf('/');
        int backslashIdx = connLine.lastIndexOf('\\');

        // Replace underscores left of slash with spaces
        if (slashIdx >= 0) {
            for (int i = 0; i <= slashIdx && i < keyChars.length; i++) {
                if (keyChars[i] == '_') {
                    keyChars[i] = ' ';
                }
            }
        }

        // Replace underscores right of backslash with spaces
        if (backslashIdx >= 0) {
            for (int i = backslashIdx; i < keyChars.length; i++) {
                if (keyChars[i] == '_') {
                    keyChars[i] = ' ';
                }
            }
        }

        keyLine = new String(keyChars);

        layout.setLine(keyLineIdx, keyLine);
        layout.setLine(connLineIdx, connLine);

        // Merge child layouts - merge at relative position 2 (after connection line)
        if (leftLayout != null) {
            mergeChildLayout(layout, leftLayout, 0, 2);  // 2 = connLineIdx + 1
        }
        if (rightLayout != null) {
            mergeChildLayout(layout, rightLayout, leftWidth + keyLen, 2);  // 2 = connLineIdx + 1
        }

        return layout;
    }

    /**
     * Merges a child's layout into the parent layout at the specified column and row offset.
     * Child line 0 goes to parent line rowOffset.
     */
    private static void mergeChildLayout(NodeLayout parent, NodeLayout child, int startCol, int rowOffset) {
        for (Map.Entry<Integer, String> entry : child.lines.entrySet()) {
            int childLineIdx = entry.getKey();
            String childLine = entry.getValue();

            if (!childLine.isEmpty()) {
                int mergeLineIdx = rowOffset + childLineIdx;  // Adjust to absolute position in parent

                // Extend parent line to accommodate child line
                StringBuilder parentLineBuilder1 = Optional.ofNullable(parent.getLine(mergeLineIdx)).map(StringBuilder::new).orElse(null);
                while (parentLineBuilder1.length() < startCol + childLine.length()) {
                    parentLineBuilder1.append(" ");
                }
                String parentLine = String.valueOf(parentLineBuilder1);

                // Merge child content
                StringBuilder parentLineBuilder = new StringBuilder(parentLine);
                for (int i = 0; i < childLine.length(); i++) {
                    char ch = childLine.charAt(i);
                    if (ch != ' ') {  // only overwrite non-space characters
                        int col = startCol + i;
                        if (col >= parentLineBuilder.length()) {
                            while (parentLineBuilder.length() < col) {
                                parentLineBuilder.append(" ");
                            }
                            parentLineBuilder.append(ch);
                        } else {
                            parentLineBuilder = new StringBuilder(parentLineBuilder.substring(0, col) + ch + parentLineBuilder.substring(col + 1));
                        }
                    }
                }
                parentLine = String.valueOf(parentLineBuilder);

                parent.setLine(mergeLineIdx, parentLine);
            }
        }
    }


}

