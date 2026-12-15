package com.conetex.structure.avl.test;

import com.conetex.structure.avl.AvlTree;

/** Test-only AVL family for deliberate rotation stress. */
public final class RotationStressTreeSupport {
    private RotationStressTreeSupport() { }

    public static final class StressNode<K extends Comparable<K>, V>
            extends InstrumentedAvlTreeSupport.TestNode<K, V> {
        private enum LocalRebalanceStatus { ROTATED, BALANCED, BALANCED_HEIGHT_NOT_CHANGED }

        public StressNode(AvlTree.Node<K, V> parent, AvlTree.Node<K, V> left,
                          K key, V value, AvlTree.Node<K, V> right, int height) {
            super(parent, left, key, value, right, height);
        }

        @Override
        protected AvlTree.Node<K, V> createChildNode(K key, V value) {
            return new StressNode<>(this, null, key, value, null, 1);
        }

        public <K extends Comparable<K>, V> void unbalanceRepairWithWriteLocks(AvlTree.Node<K, V> current, boolean goLeft, boolean doubleRotate) {

            int guard = 0;
            int currentIsLeft = 0;
            while (current != null && !current.isOverRoot()) {
                if (guard > 100_000) {
                    System.err.println("AVL repair did not converge for key " + current.key);
                }
                if (++guard > 1_000_000) {
                    throw new IllegalStateException("AVL repair did not converge for key " + current.key);
                }
                AvlTree.Node<K, V> nextToBalance;
                int retryCount = 0;
                loopRetryBalanceCurrent:
                while (true) {

                    AvlTree.Node<K, V> parent = (AvlTree.Node<K, V>) current.parent;

                    if(! parent.isStructureLockedByCurrentThread() //! subclassIsWriteLocked(parent)
                    ){
                        //subclassLockWrite(parent);
                        parent.tLockStructureWrite();
                    }
                    try {
                        if (current.parent != parent ||
                                isNoDirectChild(parent, current)
                                //!subclassIsDirectChild(parent, current)
                        ) {
                            continue loopRetryBalanceCurrent;
                        }
                        //subclassLockWrite(current);
                        current.tLockStructureWrite();

                        try {

                            unbalanceAtLocked(parent, current, currentIsLeft, goLeft, doubleRotate);
                            nextToBalance = null;
                            break loopRetryBalanceCurrent;

                        }
                        finally {
                            //subclassUnlockWrite(current);
                            current.unlockStructure();
                        }
                    }
                    finally {
                        //subclassUnlockWrite(parent);
                        parent.unlockStructure();
                    }
                }

                current = nextToBalance;

            }
        }

        private static <K extends Comparable<K>, V> void unbalanceAtLocked(AvlTree.Node<K, V> parent, AvlTree.Node<K, V> current, int leftRightWasRepaired, boolean goLeft, boolean doubleRotate) {

            AvlTree.Node<K, V> left = current.left;
            AvlTree.Node<K, V> right = current.right;
            boolean leftLocked = false;
            boolean rightLocked = false;

            if (left == null && right == null) {
                //subclassRecalculateHeight(current);
                current.recalculateHeightLocked();
                return;
            }

            if (left != null) {
                //subclassLockWrite(left);
                left.tLockStructureWrite();
                leftLocked = true;
            }
            if (right != null) {
                //subclassLockWrite(right);
                right.tLockStructureWrite();
                rightLocked = true;
            }

            // After acquiring locks, check if current's references changed
            if (current.left != left || current.right != right) {
                // Path changed - unlock what we locked and retry
                if (rightLocked) {
                    //subclassUnlockWrite(right);
                    right.unlockStructure();
                }
                if (leftLocked) {
                    //subclassUnlockWrite(left);
                    left.unlockStructure();
                }
                System.err.println("this can not be, because current is locked");
            }

            try {

                unbalanceAtLocked(parent, current, leftRightWasRepaired, left, right, goLeft, doubleRotate);

            }
            finally {
                if (rightLocked) {
                    //subclassUnlockWrite(right);
                    right.unlockStructure();
                }
                if (leftLocked) {
                    //subclassUnlockWrite(left);
                    left.unlockStructure();
                }
            }
        }

        private static <K extends Comparable<K>, V> void unbalanceAtLocked(AvlTree.Node<K, V> parent, AvlTree.Node<K, V> current, int leftRightWasRepaired, AvlTree.Node<K, V> left, AvlTree.Node<K, V> right, boolean goleft, boolean doubleRotate) {
            //subclassRecalculateHeight(current);
            current.recalculateHeightLocked();
                if (goleft) {
                    if(left != null){
                        LocalRebalanceStatus re = unbalanceLeftHeavyLocked(parent, current, left, doubleRotate);
                    }
                    else if(right != null){
                        LocalRebalanceStatus re = unbalanceRightHeavyLocked(parent, current, right, doubleRotate);
                    }
                }
                else {
                    if(right != null){
                        LocalRebalanceStatus re = unbalanceRightHeavyLocked(parent, current, right, doubleRotate);
                    }
                    else if(left != null){
                        LocalRebalanceStatus re = unbalanceLeftHeavyLocked(parent, current, left, doubleRotate);
                    }
                }

        }

        private static <K extends Comparable<K>, V> LocalRebalanceStatus unbalanceLeftHeavyLocked(AvlTree.Node<K, V> parent, AvlTree.Node<K, V> current, AvlTree.Node<K, V> left, boolean doubleRotate) {

            AvlTree.Node<K, V> leftLeft = left.left;
            AvlTree.Node<K, V> leftRight = left.right;
            boolean leftLeftLocked = false;
            boolean leftRightLocked = false;
            if (leftLeft != null) {
                //subclassLockWrite(leftLeft);
                leftLeft.tLockStructureWrite();
                leftLeftLocked = true;
            }
            if (leftRight != null) {
                //subclassLockWrite(leftRight);
                leftRight.tLockStructureWrite();
                leftRightLocked = true;
            }

            // Check if left's children changed during locking
            if (left.left != leftLeft || left.right != leftRight) {
                // Unlock and retry
                if (leftRightLocked) {
                    //subclassUnlockWrite(leftRight);
                    leftRight.unlockStructure();
                }
                if (leftLeftLocked) {
                    //subclassUnlockWrite(leftLeft);
                    leftLeft.unlockStructure();
                }
                System.err.println("this can not be, because left is locked");
            }

            try {

                if (doubleRotate && leftRight != null) {

                    AvlTree.Node<K, V> innerLeft = leftRight.left;
                    AvlTree.Node<K, V> innerRight = leftRight.right;
                    boolean innerLeftLocked = false;
                    boolean innerRightLocked = false;
                    if (innerLeft != null) {
                        //subclassLockWrite(innerLeft);
                        innerLeft.tLockStructureWrite();
                        innerLeftLocked = true;
                    }
                    if (innerRight != null) {
                        //subclassLockWrite(innerRight);
                        innerRight.tLockStructureWrite();
                        innerRightLocked = true;
                    }

                    // Check if leftRight's children changed during locking
                    if (leftRight.left != innerLeft || leftRight.right != innerRight) {
                        // Unlock and retry
                        if (innerRightLocked) {
                            //subclassUnlockWrite(innerRight);
                            innerRight.unlockStructure();
                        }
                        if (innerLeftLocked) {
                            //subclassUnlockWrite(innerLeft);
                            innerLeft.unlockStructure();
                        }
                        System.err.println("this can not be, because leftRight is locked");
                    }

                    try {
                        //subclassRotateLeftRight(parent, current, left, leftRight);
                        current.rotateLeftRightLocked(parent, current, left, leftRight);
                        return LocalRebalanceStatus.ROTATED;
                    } finally {
                        if (innerRightLocked) {
                            //subclassUnlockWrite(innerRight);
                            innerRight.unlockStructure();
                        }
                        if (innerLeftLocked) {
                            //subclassUnlockWrite(innerLeft);
                            innerLeft.unlockStructure();
                        }
                    }
                }
                //subclassRotateRight(parent, current, left);
                current.rotateRightLocked(parent, current, left);
                return LocalRebalanceStatus.ROTATED;
            } finally {
                if (leftRightLocked) {
                    //subclassUnlockWrite(leftRight);
                    leftRight.unlockStructure();
                }
                if (leftLeftLocked) {
                    //subclassUnlockWrite(leftLeft);
                    leftLeft.unlockStructure();
                }
            }

        }

        private static <K extends Comparable<K>, V> LocalRebalanceStatus unbalanceRightHeavyLocked(AvlTree.Node<K, V> parent, AvlTree.Node<K, V> current, AvlTree.Node<K, V> right, boolean doubleRotate) {
            AvlTree.Node<K, V> rightLeft = right.left;
            AvlTree.Node<K, V> rightRight = right.right;
            boolean rightLeftLocked = false;
            boolean rightRightLocked = false;
            if (rightLeft != null) {
                //subclassLockWrite(rightLeft);
                rightLeft.tLockStructureWrite();
                rightLeftLocked = true;
            }
            if (rightRight != null) {
                //subclassLockWrite(rightRight);
                rightRight.tLockStructureWrite();
                rightRightLocked = true;
            }

            // Check if right's children changed during locking
            if (right.left != rightLeft || right.right != rightRight) {
                // Unlock and retry
                if (rightRightLocked) {
                    //subclassUnlockWrite(rightRight);
                    rightRight.unlockStructure();
                }
                if (rightLeftLocked) {
                    //subclassUnlockWrite(rightLeft);
                    rightLeft.unlockStructure();
                }
                System.err.println("this can not be, because right is locked");
            }

            try {

                if (doubleRotate && rightLeft != null) {
                    AvlTree.Node<K, V> innerLeft = rightLeft.left;
                    AvlTree.Node<K, V> innerRight = rightLeft.right;
                    boolean innerLeftLocked = false;
                    boolean innerRightLocked = false;
                    if (innerLeft != null) {
                        //subclassLockWrite(innerLeft);
                        innerLeft.tLockStructureWrite();
                        innerLeftLocked = true;
                    }
                    if (innerRight != null) {
                        //subclassLockWrite(innerRight);
                        innerRight.tLockStructureWrite();
                        innerRightLocked = true;
                    }

                    // Check if rightLeft's children changed during locking
                    if (rightLeft.left != innerLeft || rightLeft.right != innerRight) {
                        // Unlock and retry
                        if (innerRightLocked) {
                            //subclassUnlockWrite(innerRight);
                            innerRight.unlockStructure();
                        }
                        if (innerLeftLocked) {
                            //subclassUnlockWrite(innerLeft);
                            innerLeft.unlockStructure();
                        }
                        System.err.println("this can not be, because rightLeft is locked");
                    }

                    try {
                        //subclassRotateRightLeft(parent, current, right, rightLeft);
                        current.rotateRightLeftLocked(parent, current, right, rightLeft);
                        return LocalRebalanceStatus.ROTATED;
                    } finally {
                        if (innerRightLocked) {
                            //subclassUnlockWrite(innerRight);
                            innerRight.unlockStructure();
                        }
                        if (innerLeftLocked) {
                            //subclassUnlockWrite(innerLeft);
                            innerLeft.unlockStructure();
                        }
                    }
                }
                //subclassRotateLeft(parent, current, right);
                current.rotateLeftLocked(parent, current, right);
                return LocalRebalanceStatus.ROTATED;
            } finally {
                if (rightRightLocked) {
                    //subclassUnlockWrite(rightRight);
                    rightRight.unlockStructure();
                }
                if (rightLeftLocked) {
                    //subclassUnlockWrite(rightLeft);
                    rightLeft.unlockStructure();
                }
            }
        }
    }

    public static final class StressRootSentinel<K extends Comparable<K>, V>
            extends InstrumentedAvlTreeSupport.TestRootSentinel<K, V> {
        @Override
        protected AvlTree.Node<K, V> createChildNode(K key, V value) {
            return new StressNode<>(this, null, key, value, null, 1);
        }
    }

    public static final class StressMap<K extends Comparable<K>, V>
            extends InstrumentedAvlTreeSupport.TestMap<K, V> {
        public StressMap() { super(new StressRootSentinel<>()); }
    }
}
