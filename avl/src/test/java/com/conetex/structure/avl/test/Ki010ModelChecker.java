package com.conetex.structure.avl.test;

import java.util.*;

/**
 * Explicit-State Model Checker for KI010 in AvlTree.java.
 * <p>
 * Experiments:
 * - 1A & 1B: Baseline Successor & Predecessor Transplant (M3 = false)
 * - 2A & 2B: M3 Successor & Predecessor Transplant (M3 = true)
 * - 3A & 3B: Unrestricted Concurrent Single Right Rotation + Successor Transplant (M3 = false / true)
 * - 4A & 4B: Focused Ordered Witness Search (Descent -> Rotation -> Recovery@65 -> Transplant -> Terminal)
 */
public final class Ki010ModelChecker {

    static final int NULL = -1;
    static final int SENTINEL = 0;

    static final int OWNER_NONE = 0;
    static final int OWNER_WRITER = 1;
    static final int OWNER_ROTATOR = 2;

    static final int DEFAULT_MAX_STATES = 500_000;

    enum TerminationStatus {
        WITNESS_FOUND,
        VIOLATION_FOUND,
        EXHAUSTED_STATE_SPACE,
        STATE_LIMIT_REACHED
    }

    enum ReaderPC {
        R00_START_CHECK_DETACHED,
        R01_START_READ_ROOT_VER,
        R02_START_READ_FIRST_CHILD,
        R03_START_READ_FIRST_GEN,
        R04_START_READ_START_GEN,
        R05_START_RECHECK_ROOT_VER,

        R10_LOOP_HEAD_CHECK_START,
        R11_READ_CUR_VER,
        R12_READ_CUR_GEN,
        R13_CHECK_EXP_PAR_VER,
        R14_CHECK_RECIPROCAL_EDGE_PARENT,
        R15_CHECK_RECIPROCAL_EDGE_CHILD,
        R16_CMP_AND_READ_SEL_CHILD,
        R17_READ_SEL_CHILD_GEN,
        R18_RECHECK_CUR_VER,
        R19_CUR_VER_MISMATCH_CHECK_GEN,
        R20_RECHECK_EXP_PAR_VER,
        R21_EVAL_OUTCOME,
        R22_TERMINAL_M3_CHECK_AR,
        R23_TERMINAL_M3_CHECK_AL,

        // Fine-grained tryCreateRecoveryAnchor(candidateIdx) steps
        RA0_INIT_LIST,
        RA1_CHECK_CANDIDATE_BASIC,
        RA2_READ_CANDIDATE_VER,
        RA3A_READ_CANDIDATE_GEN,
        RA3B_READ_CANDIDATE_PAR,
        RA4_READ_PAR_VER,
        RA5A_READ_PAR_GEN,
        RA5B_READ_PAR_LEFT,
        RA6A_RECHECK_PAR_RIGHT,
        RA6B_RECHECK_CANDIDATE_PAR,
        RA6C_RECHECK_CANDIDATE_VER,
        RA6D_RECHECK_CANDIDATE_GEN,
        RA6E_RECHECK_PAR_VER_AND_APPLY,

        R_RETURN_FOUND,
        R_RETURN_NOT_FOUND
    }

    enum WriterPC {
        W00_LOCK_TARGET_PARENT,
        W01_LOCK_TARGET,
        W02_CHOOSE_SIDE_AND_LOCK_SIDE_ROOT,
        W03_FIND_EXTREME_AND_LOCK_CANDIDATE_PARENT,
        W04_LOCK_EXTREME_CANDIDATE,
        W05_MARK_CANDIDATE_PARENT_ON,
        W06_MARK_EXTREME_CANDIDATE_ON,

        // extractExtremeChildLocked: cutting childToExtract from candidateParent
        W07_INSPECT_EXTREME_CHILDREN,
        W08A_LOCK_AND_MARK_REP_CHILD_ON,
        W08B_RECORD_REMOVED_EDGE,
        W08C_WRITE_CANDIDATE_PARENT_CHILD_EDGE,
        W08D_WRITE_REP_CHILD_PARENT,
        W08E_MARK_REP_CHILD_OFF_AND_UNLOCK,

        W09A_CLEAR_CANDIDATE_LEFT,
        W09B_CLEAR_CANDIDATE_RIGHT,

        // Replace mode in extractExtremeChildLocked
        W10_MARK_TARGET_PARENT_ON,
        W11_MARK_TARGET_ON,
        W12A_READ_TARGET_LEFT,
        W12B_READ_TARGET_RIGHT,
        W13A_WRITE_CANDIDATE_LEFT,
        W13B_WRITE_TARGET_LEFT_PARENT,
        W14A_WRITE_CANDIDATE_RIGHT,
        W14B_WRITE_TARGET_RIGHT_PARENT,
        W15_WRITE_TARGET_PARENT_CHILD_EDGE,
        W16A_WRITE_CANDIDATE_PARENT,
        W16B_WRITE_CANDIDATE_HEIGHT,
        W17A_CLEAR_TARGET_LEFT,
        W17B_CLEAR_TARGET_RIGHT,
        W17C_CLEAR_TARGET_PARENT,
        W18_INCREMENT_CANDIDATE_PARENT_SHRINK_GEN,

        // Unmarking in finally blocks
        W19_MARK_TARGET_OFF,
        W20_MARK_TARGET_PARENT_OFF,
        W21_MARK_EXTREME_CANDIDATE_OFF,
        W22_MARK_CANDIDATE_PARENT_OFF,

        // Unlocking in finally blocks
        W23_UNLOCK_EXTREME_CANDIDATE,
        W24_UNLOCK_CANDIDATE_PARENT,
        W25_UNLOCK_SIDE_ROOT,
        W26_UNLOCK_TARGET,
        W27_UNLOCK_TARGET_PARENT,
        W28_DONE
    }

    enum RotatorPC {
        T_DISABLED,
        T00_LOCK_PARENT_75,
        T01_LOCK_CURRENT_70,
        T02_LOCK_HEAVY_65,
        T03_LOCK_LEFT_LEFT_60,
        T04_MARK_PARENT_75_ON,
        T05_MARK_CURRENT_70_ON,
        T06_MARK_HEAVY_65_ON,
        T07_READ_LEFT_RIGHT,
        T08_WRITE_CURRENT_LEFT,
        T09_WRITE_HEAVY_RIGHT,
        T10_WRITE_CURRENT_PARENT,
        T11_REPLACE_PARENT_CHILD,
        T12_WRITE_HEAVY_PARENT,
        T13_INC_CURRENT_70_SHRINK_GEN,
        T14_RECALC_CURRENT_70_HEIGHT,
        T15_RECALC_HEAVY_65_HEIGHT,
        T16_MARK_HEAVY_65_OFF,
        T17_MARK_CURRENT_70_OFF,
        T18_MARK_PARENT_75_OFF,
        T19_UNLOCK_LEFT_LEFT_60,
        T20_UNLOCK_HEAVY_65,
        T21_UNLOCK_CURRENT_70,
        T22_UNLOCK_PARENT_75,
        T23_DONE
    }

    static final class State {
        final int numNodes;
        final int[] keys;
        final boolean[] logicallyPresent;

        // Mutable per-node arrays
        final int[] left;
        final int[] right;
        final int[] parent;
        final int[] height;
        final int[] removedLeft;
        final int[] removedRight;
        final long[] ver;
        final int[] shrinkGen;
        final int[] owner;

        // Reader registers
        ReaderPC rpc = ReaderPC.R00_START_CHECK_DETACHED;
        int rTargetKey = 0;
        boolean rResume = false;
        int rCurrent = NULL;
        int rExpCurGen = 0;
        int rExpParent = NULL;
        long rExpParVer = 0L;
        int rExpParGen = 0;
        boolean rExpLeft = false;
        int rExpGrand = NULL;
        int rExpGrandGen = 0;
        int rExpGreat = NULL;
        int rExpGreatGen = 0;

        long rRootVer = 0L;
        boolean rFirstLeft = false;
        int rFirst = NULL;
        int rFirstGen = 0;
        int rStartGen = 0;
        long rCurVer = 0L;
        int rCurGen = 0;
        int rCmp = 0;
        int rSelChild = NULL;
        int rChildGen = 0;

        final int[] rRecCandidates = new int[4];
        final int[] rRecGens = new int[4];
        int rRecIdx = 0;
        long rAnchorCandidateVer = 0L;
        int rAnchorCandidateGen = 0;
        int rAnchorObsPar = NULL;
        long rAnchorParVer = 0L;
        int rAnchorParGen = 0;
        boolean rAnchorIsLeft = false;

        // M3 Historical Boundary Registers
        int rAR = NULL;
        long rVerAR = 0L;
        int rAL = NULL;
        long rVerAL = 0L;

        // Writer registers
        WriterPC wpc = WriterPC.W00_LOCK_TARGET_PARENT;
        int wDeleteNode = NULL;
        int wTargetParent = NULL;
        boolean wSmallest = true;
        int wSideRoot = NULL;
        int wCandidateParent = NULL;
        int wCandidate = NULL;
        boolean wExtractLeft = true;
        int wRepChild = NULL;
        int wTargetLeft = NULL;
        int wTargetRight = NULL;

        // Rotator registers
        RotatorPC tpc = RotatorPC.T_DISABLED;
        int tParent = NULL;
        int tCurrent = NULL;
        int tHeavy = NULL;
        int tLeftLeft = NULL;
        int tLeftRight = NULL;

        // Ordered Witness Ghost State (only updated when trackGhost == true; never affects transitions)
        boolean trackGhost = false;
        boolean rotationCompleted = false;
        boolean recoveredAt65AfterRotation = false;
        boolean successorTransplantedAfterRecovery = false;
        boolean terminalReachedAfterTransplant = false;
        boolean certificateRejected = false;
        boolean negativeResultAccepted = false;

        // Snapshot of terminal boundary state when terminalReachedAfterTransplant becomes true
        int witnessTermNode = NULL;
        long witnessTermNodeVer = 0L;
        int witnessAR = NULL;
        long witnessCapturedVerAR = 0L;
        long witnessActualVerAR = 0L;
        int witnessAL = NULL;
        long witnessCapturedVerAL = 0L;
        long witnessActualVerAL = 0L;

        State(int numNodes, int[] keys) {
            this.numNodes = numNodes;
            this.keys = keys;
            this.logicallyPresent = new boolean[numNodes];
            this.left = new int[numNodes];
            this.right = new int[numNodes];
            this.parent = new int[numNodes];
            this.height = new int[numNodes];
            this.removedLeft = new int[numNodes];
            this.removedRight = new int[numNodes];
            this.ver = new long[numNodes];
            this.shrinkGen = new int[numNodes];
            this.owner = new int[numNodes];
            Arrays.fill(this.left, NULL);
            Arrays.fill(this.right, NULL);
            Arrays.fill(this.parent, NULL);
            Arrays.fill(this.height, 1);
            Arrays.fill(this.removedLeft, NULL);
            Arrays.fill(this.removedRight, NULL);
            Arrays.fill(this.shrinkGen, Integer.MIN_VALUE);
            Arrays.fill(this.rRecCandidates, NULL);
        }

        State(State o) {
            this.numNodes = o.numNodes;
            this.keys = o.keys;
            this.logicallyPresent = o.logicallyPresent.clone();
            this.left = o.left.clone();
            this.right = o.right.clone();
            this.parent = o.parent.clone();
            this.height = o.height.clone();
            this.removedLeft = o.removedLeft.clone();
            this.removedRight = o.removedRight.clone();
            this.ver = o.ver.clone();
            this.shrinkGen = o.shrinkGen.clone();
            this.owner = o.owner.clone();

            this.rpc = o.rpc;
            this.rTargetKey = o.rTargetKey;
            this.rResume = o.rResume;
            this.rCurrent = o.rCurrent;
            this.rExpCurGen = o.rExpCurGen;
            this.rExpParent = o.rExpParent;
            this.rExpParVer = o.rExpParVer;
            this.rExpParGen = o.rExpParGen;
            this.rExpLeft = o.rExpLeft;
            this.rExpGrand = o.rExpGrand;
            this.rExpGrandGen = o.rExpGrandGen;
            this.rExpGreat = o.rExpGreat;
            this.rExpGreatGen = o.rExpGreatGen;

            this.rRootVer = o.rRootVer;
            this.rFirstLeft = o.rFirstLeft;
            this.rFirst = o.rFirst;
            this.rFirstGen = o.rFirstGen;
            this.rStartGen = o.rStartGen;
            this.rCurVer = o.rCurVer;
            this.rCurGen = o.rCurGen;
            this.rCmp = o.rCmp;
            this.rSelChild = o.rSelChild;
            this.rChildGen = o.rChildGen;

            System.arraycopy(o.rRecCandidates, 0, this.rRecCandidates, 0, 4);
            System.arraycopy(o.rRecGens, 0, this.rRecGens, 0, 4);
            this.rRecIdx = o.rRecIdx;
            this.rAnchorCandidateVer = o.rAnchorCandidateVer;
            this.rAnchorCandidateGen = o.rAnchorCandidateGen;
            this.rAnchorObsPar = o.rAnchorObsPar;
            this.rAnchorParVer = o.rAnchorParVer;
            this.rAnchorParGen = o.rAnchorParGen;
            this.rAnchorIsLeft = o.rAnchorIsLeft;

            this.rAR = o.rAR;
            this.rVerAR = o.rVerAR;
            this.rAL = o.rAL;
            this.rVerAL = o.rVerAL;

            this.wpc = o.wpc;
            this.wDeleteNode = o.wDeleteNode;
            this.wTargetParent = o.wTargetParent;
            this.wSmallest = o.wSmallest;
            this.wSideRoot = o.wSideRoot;
            this.wCandidateParent = o.wCandidateParent;
            this.wCandidate = o.wCandidate;
            this.wExtractLeft = o.wExtractLeft;
            this.wRepChild = o.wRepChild;
            this.wTargetLeft = o.wTargetLeft;
            this.wTargetRight = o.wTargetRight;

            this.tpc = o.tpc;
            this.tParent = o.tParent;
            this.tCurrent = o.tCurrent;
            this.tHeavy = o.tHeavy;
            this.tLeftLeft = o.tLeftLeft;
            this.tLeftRight = o.tLeftRight;

            this.trackGhost = o.trackGhost;
            this.rotationCompleted = o.rotationCompleted;
            this.recoveredAt65AfterRotation = o.recoveredAt65AfterRotation;
            this.successorTransplantedAfterRecovery = o.successorTransplantedAfterRecovery;
            this.terminalReachedAfterTransplant = o.terminalReachedAfterTransplant;
            this.certificateRejected = o.certificateRejected;
            this.negativeResultAccepted = o.negativeResultAccepted;

            this.witnessTermNode = o.witnessTermNode;
            this.witnessTermNodeVer = o.witnessTermNodeVer;
            this.witnessAR = o.witnessAR;
            this.witnessCapturedVerAR = o.witnessCapturedVerAR;
            this.witnessActualVerAR = o.witnessActualVerAR;
            this.witnessAL = o.witnessAL;
            this.witnessCapturedVerAL = o.witnessCapturedVerAL;
            this.witnessActualVerAL = o.witnessActualVerAL;
        }

        @Override
        public boolean equals(Object obj) {
            if (this == obj) return true;
            if (!(obj instanceof State o)) return false;
            return numNodes == o.numNodes
                    && rpc == o.rpc
                    && rTargetKey == o.rTargetKey
                    && rResume == o.rResume
                    && rCurrent == o.rCurrent
                    && rExpCurGen == o.rExpCurGen
                    && rExpParent == o.rExpParent
                    && rExpParVer == o.rExpParVer
                    && rExpParGen == o.rExpParGen
                    && rExpLeft == o.rExpLeft
                    && rExpGrand == o.rExpGrand
                    && rExpGrandGen == o.rExpGrandGen
                    && rExpGreat == o.rExpGreat
                    && rExpGreatGen == o.rExpGreatGen
                    && rRootVer == o.rRootVer
                    && rFirstLeft == o.rFirstLeft
                    && rFirst == o.rFirst
                    && rFirstGen == o.rFirstGen
                    && rStartGen == o.rStartGen
                    && rCurVer == o.rCurVer
                    && rCurGen == o.rCurGen
                    && rCmp == o.rCmp
                    && rSelChild == o.rSelChild
                    && rChildGen == o.rChildGen
                    && rRecIdx == o.rRecIdx
                    && rAnchorCandidateVer == o.rAnchorCandidateVer
                    && rAnchorCandidateGen == o.rAnchorCandidateGen
                    && rAnchorObsPar == o.rAnchorObsPar
                    && rAnchorParVer == o.rAnchorParVer
                    && rAnchorParGen == o.rAnchorParGen
                    && rAnchorIsLeft == o.rAnchorIsLeft
                    && rAR == o.rAR
                    && rVerAR == o.rVerAR
                    && rAL == o.rAL
                    && rVerAL == o.rVerAL
                    && wpc == o.wpc
                    && wDeleteNode == o.wDeleteNode
                    && wTargetParent == o.wTargetParent
                    && wSmallest == o.wSmallest
                    && wSideRoot == o.wSideRoot
                    && wCandidateParent == o.wCandidateParent
                    && wCandidate == o.wCandidate
                    && wExtractLeft == o.wExtractLeft
                    && wRepChild == o.wRepChild
                    && wTargetLeft == o.wTargetLeft
                    && wTargetRight == o.wTargetRight
                    && tpc == o.tpc
                    && tParent == o.tParent
                    && tCurrent == o.tCurrent
                    && tHeavy == o.tHeavy
                    && tLeftLeft == o.tLeftLeft
                    && tLeftRight == o.tLeftRight
                    && trackGhost == o.trackGhost
                    && rotationCompleted == o.rotationCompleted
                    && recoveredAt65AfterRotation == o.recoveredAt65AfterRotation
                    && successorTransplantedAfterRecovery == o.successorTransplantedAfterRecovery
                    && terminalReachedAfterTransplant == o.terminalReachedAfterTransplant
                    && certificateRejected == o.certificateRejected
                    && negativeResultAccepted == o.negativeResultAccepted
                    && witnessTermNode == o.witnessTermNode
                    && witnessTermNodeVer == o.witnessTermNodeVer
                    && witnessAR == o.witnessAR
                    && witnessCapturedVerAR == o.witnessCapturedVerAR
                    && witnessActualVerAR == o.witnessActualVerAR
                    && witnessAL == o.witnessAL
                    && witnessCapturedVerAL == o.witnessCapturedVerAL
                    && witnessActualVerAL == o.witnessActualVerAL
                    && Arrays.equals(keys, o.keys)
                    && Arrays.equals(logicallyPresent, o.logicallyPresent)
                    && Arrays.equals(left, o.left)
                    && Arrays.equals(right, o.right)
                    && Arrays.equals(parent, o.parent)
                    && Arrays.equals(height, o.height)
                    && Arrays.equals(removedLeft, o.removedLeft)
                    && Arrays.equals(removedRight, o.removedRight)
                    && Arrays.equals(ver, o.ver)
                    && Arrays.equals(shrinkGen, o.shrinkGen)
                    && Arrays.equals(owner, o.owner)
                    && Arrays.equals(rRecCandidates, o.rRecCandidates)
                    && Arrays.equals(rRecGens, o.rRecGens);
        }

        @Override
        public int hashCode() {
            int h = 1;
            h = 31 * h + numNodes;
            h = 31 * h + rpc.ordinal();
            h = 31 * h + rTargetKey;
            h = 31 * h + (rResume ? 1 : 0);
            h = 31 * h + rCurrent;
            h = 31 * h + rExpCurGen;
            h = 31 * h + rExpParent;
            h = 31 * h + Long.hashCode(rExpParVer);
            h = 31 * h + rExpParGen;
            h = 31 * h + (rExpLeft ? 1 : 0);
            h = 31 * h + rExpGrand;
            h = 31 * h + rExpGrandGen;
            h = 31 * h + rExpGreat;
            h = 31 * h + rExpGreatGen;
            h = 31 * h + Long.hashCode(rRootVer);
            h = 31 * h + (rFirstLeft ? 1 : 0);
            h = 31 * h + rFirst;
            h = 31 * h + rFirstGen;
            h = 31 * h + rStartGen;
            h = 31 * h + Long.hashCode(rCurVer);
            h = 31 * h + rCurGen;
            h = 31 * h + rCmp;
            h = 31 * h + rSelChild;
            h = 31 * h + rChildGen;
            h = 31 * h + rRecIdx;
            h = 31 * h + Long.hashCode(rAnchorCandidateVer);
            h = 31 * h + rAnchorCandidateGen;
            h = 31 * h + rAnchorObsPar;
            h = 31 * h + Long.hashCode(rAnchorParVer);
            h = 31 * h + rAnchorParGen;
            h = 31 * h + (rAnchorIsLeft ? 1 : 0);
            h = 31 * h + rAR;
            h = 31 * h + Long.hashCode(rVerAR);
            h = 31 * h + rAL;
            h = 31 * h + Long.hashCode(rVerAL);
            h = 31 * h + wpc.ordinal();
            h = 31 * h + wDeleteNode;
            h = 31 * h + wTargetParent;
            h = 31 * h + (wSmallest ? 1 : 0);
            h = 31 * h + wSideRoot;
            h = 31 * h + wCandidateParent;
            h = 31 * h + wCandidate;
            h = 31 * h + (wExtractLeft ? 1 : 0);
            h = 31 * h + wRepChild;
            h = 31 * h + wTargetLeft;
            h = 31 * h + wTargetRight;
            h = 31 * h + tpc.ordinal();
            h = 31 * h + tParent;
            h = 31 * h + tCurrent;
            h = 31 * h + tHeavy;
            h = 31 * h + tLeftLeft;
            h = 31 * h + tLeftRight;
            h = 31 * h + (trackGhost ? 1 : 0);
            h = 31 * h + (rotationCompleted ? 1 : 0);
            h = 31 * h + (recoveredAt65AfterRotation ? 1 : 0);
            h = 31 * h + (successorTransplantedAfterRecovery ? 1 : 0);
            h = 31 * h + (terminalReachedAfterTransplant ? 1 : 0);
            h = 31 * h + (certificateRejected ? 1 : 0);
            h = 31 * h + (negativeResultAccepted ? 1 : 0);
            h = 31 * h + witnessTermNode;
            h = 31 * h + Long.hashCode(witnessTermNodeVer);
            h = 31 * h + witnessAR;
            h = 31 * h + Long.hashCode(witnessCapturedVerAR);
            h = 31 * h + Long.hashCode(witnessActualVerAR);
            h = 31 * h + witnessAL;
            h = 31 * h + Long.hashCode(witnessCapturedVerAL);
            h = 31 * h + Long.hashCode(witnessActualVerAL);
            h = 31 * h + Arrays.hashCode(keys);
            h = 31 * h + Arrays.hashCode(logicallyPresent);
            h = 31 * h + Arrays.hashCode(left);
            h = 31 * h + Arrays.hashCode(right);
            h = 31 * h + Arrays.hashCode(parent);
            h = 31 * h + Arrays.hashCode(height);
            h = 31 * h + Arrays.hashCode(removedLeft);
            h = 31 * h + Arrays.hashCode(removedRight);
            h = 31 * h + Arrays.hashCode(ver);
            h = 31 * h + Arrays.hashCode(shrinkGen);
            h = 31 * h + Arrays.hashCode(owner);
            h = 31 * h + Arrays.hashCode(rRecCandidates);
            h = 31 * h + Arrays.hashCode(rRecGens);
            return h;
        }

        String nodeStr(int n) {
            if (n == NULL) return "null";
            if (n == SENTINEL) return "RootSentinel";
            return String.valueOf(keys[n]);
        }
    }

    record StepRecord(String actor, String description, State postState) {
    }

    // -------------------------------------------------------------------------
    // FIXTURE AND STATE-IDENTITY VERIFICATION
    // -------------------------------------------------------------------------

    static void verifyStateIdentityContract(State base) {
        State copy = new State(base);
        if (!base.equals(copy) || base.hashCode() != copy.hashCode()) {
            throw new IllegalStateException("Copy constructor / equals / hashCode mismatch on identical state");
        }
        State m1 = new State(base);
        m1.wTargetRight = 999;
        if (base.equals(m1)) throw new IllegalStateException("wTargetRight omitted from equals");
        State m2 = new State(base);
        m2.rAnchorCandidateGen = 999;
        if (base.equals(m2)) throw new IllegalStateException("rAnchorCanedGen omitted from equals");
        State m3 = new State(base);
        m3.owner[0] = OWNER_WRITER;
        if (base.equals(m3)) throw new IllegalStateException("owner[] omitted from equals");
        State m4 = new State(base);
        m4.rAR = 999;
        if (base.equals(m4)) throw new IllegalStateException("rAR omitted from equals");
        State m5 = new State(base);
        m5.tpc = RotatorPC.T23_DONE;
        if (base.equals(m5)) throw new IllegalStateException("tpc omitted from equals");
        State m6 = new State(base);
        m6.recoveredAt65AfterRotation = !base.recoveredAt65AfterRotation;
        if (base.equals(m6)) throw new IllegalStateException("recoveredAt65AfterRotation omitted from equals");
        State m7 = new State(base);
        m7.certificateRejected = !base.certificateRejected;
        if (base.equals(m7)) throw new IllegalStateException("certificateRejected omitted from equals");
    }

    static void validateInitialAvlFixture(State s, boolean expectedSmallest, int expectedExtremeKey) {
        if (s.parent[SENTINEL] != SENTINEL) {
            throw new IllegalArgumentException("RootSentinel.parent must be RootSentinel");
        }
        if (s.left[SENTINEL] != NULL || s.right[SENTINEL] == NULL) {
            throw new IllegalArgumentException("RootSentinel must have null left and non-null right");
        }
        boolean[] visited = new boolean[s.numNodes];
        visited[SENTINEL] = true;
        int root = s.right[SENTINEL];
        if (s.parent[root] != SENTINEL) {
            throw new IllegalArgumentException("Root.parent must be RootSentinel");
        }
        int computedRootHeight = validateSubtree(s, root, Integer.MIN_VALUE + 1, Integer.MAX_VALUE, visited);
        if (s.height[SENTINEL] != computedRootHeight + 1) {
            throw new IllegalArgumentException("RootSentinel height mismatch");
        }
        for (int i = 0; i < s.numNodes; i++) {
            if (!visited[i]) {
                throw new IllegalArgumentException("Node " + i + " (" + s.nodeStr(i) + ") is unreachable in initial fixture");
            }
            if ((s.ver[i] & 1L) != 0L || s.owner[i] != OWNER_NONE) {
                throw new IllegalArgumentException("Node " + i + " must start unmarked and unlocked");
            }
        }
        int x = s.wDeleteNode;
        int l = s.left[x];
        int r = s.right[x];
        if (l == NULL || r == NULL) {
            throw new IllegalArgumentException("Delete target must have 2 children");
        }
        boolean actualSmallest = s.height[l] <= s.height[r];
        if (actualSmallest != expectedSmallest) {
            throw new IllegalArgumentException("Fixture smallest=" + actualSmallest + " != expected " + expectedSmallest);
        }
        int cur = actualSmallest ? r : l;
        while (true) {
            int next = actualSmallest ? s.left[cur] : s.right[cur];
            if (next == NULL) break;
            cur = next;
        }
        if (s.keys[cur] != expectedExtremeKey) {
            throw new IllegalArgumentException("Fixture extreme key=" + s.keys[cur] + " != expected " + expectedExtremeKey);
        }
    }

    private static int validateSubtree(State s, int u, int minKey, int maxKey, boolean[] visited) {
        if (u == NULL) return 0;
        if (visited[u]) {
            throw new IllegalArgumentException("Cycle detected at node " + u);
        }
        visited[u] = true;
        int k = s.keys[u];
        if (k < minKey || k > maxKey) {
            throw new IllegalArgumentException("BST order violation at node " + s.nodeStr(u) + " (key=" + k + " not in [" + minKey + ", " + maxKey + "])");
        }
        if (!s.logicallyPresent[u]) {
            throw new IllegalArgumentException("Reachable initial node " + s.nodeStr(u) + " must be logicallyPresent");
        }
        int l = s.left[u];
        int r = s.right[u];
        if (l != NULL && s.parent[l] != u) {
            throw new IllegalArgumentException("Reciprocal parent mismatch on left child of " + s.nodeStr(u));
        }
        if (r != NULL && s.parent[r] != u) {
            throw new IllegalArgumentException("Reciprocal parent mismatch on right child of " + s.nodeStr(u));
        }
        int lh = validateSubtree(s, l, minKey, k - 1, visited);
        int rh = validateSubtree(s, r, k + 1, maxKey, visited);
        int expectedH = Math.max(lh, rh) + 1;
        if (s.height[u] != expectedH) {
            throw new IllegalArgumentException("Stored height mismatch at " + s.nodeStr(u) + ": stored=" + s.height[u] + ", actual=" + expectedH);
        }
        int balance = lh - rh;
        if (balance < -1 || balance > 1) {
            throw new IllegalArgumentException("AVL balance violation at " + s.nodeStr(u) + ": balance=" + balance);
        }
        return expectedH;
    }

    static void validateRightRotationPreconditions(State s) {
        int p = s.tParent;
        int c = s.tCurrent;
        int l = s.tHeavy;
        int ll = s.tLeftLeft;
        if (s.parent[c] != p || (s.left[p] != c && s.right[p] != c)) {
            throw new IllegalStateException("Rotation precondition failed: current is not direct child of parent");
        }
        if (s.left[c] != l || s.parent[l] != c) {
            throw new IllegalStateException("Rotation precondition failed: heavyChild is not current.left");
        }
        if (s.left[l] != ll || (ll != NULL && s.parent[ll] != l)) {
            throw new IllegalStateException("Rotation precondition failed: leftLeft is not heavyChild.left");
        }
        int leftHeight = s.height[l];
        int rightHeight = (s.right[c] == NULL) ? 0 : s.height[s.right[c]];
        int computedCurrentHeight = Math.max(leftHeight, rightHeight) + 1;
        int balance = leftHeight - rightHeight;
        if (computedCurrentHeight < 3 || balance <= 1) {
            throw new IllegalStateException("Rotation precondition failed at current: computedHeight="
                    + computedCurrentHeight + ", balance=" + balance);
        }
        int llHeight = (ll == NULL) ? 0 : s.height[ll];
        int lrHeight = (s.right[l] == NULL) ? 0 : s.height[s.right[l]];
        if (llHeight - lrHeight > 1 || llHeight - lrHeight < -1
                || Math.max(llHeight, lrHeight) + 1 != s.height[l]) {
            throw new IllegalStateException("Rotation precondition failed: heavyChild is invalid rotation input");
        }
        if (lrHeight > llHeight) {
            throw new IllegalStateException("Rotation precondition failed: double rotation required instead of single");
        }
    }

    // -------------------------------------------------------------------------
    // READER STATE MACHINE (Node.optimisticSearch & tryCreateRecoveryAnchor)
    // -------------------------------------------------------------------------

    private static void setupRecovery(State s, int c1, int g1, int c2, int g2, int c3, int g3, int c4, int g4) {
        s.rRecCandidates[0] = c1;
        s.rRecGens[0] = g1;
        s.rRecCandidates[1] = c2;
        s.rRecGens[1] = g2;
        s.rRecCandidates[2] = c3;
        s.rRecGens[2] = g3;
        s.rRecCandidates[3] = c4;
        s.rRecGens[3] = g4;
        s.rRecIdx = 0;
        s.rpc = ReaderPC.RA0_INIT_LIST;
    }

    static StepRecord stepReader(State in, boolean useM3) {
        if (in.rpc == ReaderPC.R_RETURN_FOUND || in.rpc == ReaderPC.R_RETURN_NOT_FOUND) {
            return null;
        }
        State s = new State(in);
        String desc;

        switch (s.rpc) {
            case R00_START_CHECK_DETACHED -> {
                if (!s.rResume || s.rCurrent == SENTINEL) {
                    if (s.parent[SENTINEL] == NULL) {
                        throw new IllegalStateException("detached start node");
                    }
                    if (useM3) {
                        s.rAR = NULL;
                        s.rVerAR = 0L;
                        s.rAL = NULL;
                        s.rVerAL = 0L;
                    }
                    s.rpc = ReaderPC.R01_START_READ_ROOT_VER;
                    desc = "Start at RootSentinel" + (useM3 ? " (reset A_R/A_L)" : "");
                } else {
                    s.rResume = false;
                    s.rpc = ReaderPC.R10_LOOP_HEAD_CHECK_START;
                    desc = "Resume traversal at current=" + s.nodeStr(s.rCurrent);
                }
            }
            case R01_START_READ_ROOT_VER -> {
                s.rRootVer = s.ver[SENTINEL];
                if ((s.rRootVer & 1L) != 0L) {
                    s.rpc = ReaderPC.R00_START_CHECK_DETACHED;
                    desc = "RootSentinel busy (ver=" + s.rRootVer + "), retryRootBusy";
                } else {
                    s.rpc = ReaderPC.R02_START_READ_FIRST_CHILD;
                    desc = "Read RootSentinel.ver=" + s.rRootVer + " (even)";
                }
            }
            case R02_START_READ_FIRST_CHILD -> {
                s.rFirstLeft = false;
                s.rFirst = s.right[SENTINEL];
                s.rpc = ReaderPC.R03_START_READ_FIRST_GEN;
                desc = "Read RootSentinel.right=" + s.nodeStr(s.rFirst);
            }
            case R03_START_READ_FIRST_GEN -> {
                s.rFirstGen = (s.rFirst == NULL) ? 0 : s.shrinkGen[s.rFirst];
                s.rpc = ReaderPC.R04_START_READ_START_GEN;
                desc = "Read first.rangeShrinkGeneration=" + s.rFirstGen;
            }
            case R04_START_READ_START_GEN -> {
                s.rStartGen = s.shrinkGen[SENTINEL];
                s.rCurrent = s.rFirst;
                s.rExpCurGen = s.rFirstGen;
                s.rpc = ReaderPC.R05_START_RECHECK_ROOT_VER;
                desc = "Read RootSentinel.rangeShrinkGeneration=" + s.rStartGen;
            }
            case R05_START_RECHECK_ROOT_VER -> {
                if (s.ver[SENTINEL] != s.rRootVer) {
                    s.rpc = ReaderPC.R00_START_CHECK_DETACHED;
                    desc = "RootSentinel.ver changed during start, retryEdgeChanged";
                } else if (s.rCurrent == NULL) {
                    s.rpc = ReaderPC.R_RETURN_NOT_FOUND;
                    desc = "RootSentinel.right is null -> return NOT_FOUND";
                } else {
                    s.rExpParent = SENTINEL;
                    s.rExpParVer = s.rRootVer;
                    s.rExpParGen = s.rStartGen;
                    s.rExpLeft = s.rFirstLeft;
                    s.rExpGrand = NULL;
                    s.rExpGrandGen = 0;
                    s.rExpGreat = NULL;
                    s.rExpGreatGen = 0;
                    s.rResume = false;
                    s.rpc = ReaderPC.R10_LOOP_HEAD_CHECK_START;
                    desc = "Root start validated: current=" + s.nodeStr(s.rCurrent) + ", expectedParent=RootSentinel";
                }
            }
            case R10_LOOP_HEAD_CHECK_START -> {
                if (s.rCurrent == SENTINEL) {
                    s.rpc = ReaderPC.R00_START_CHECK_DETACHED;
                    desc = "current == RootSentinel, restart at root";
                } else {
                    s.rpc = ReaderPC.R11_READ_CUR_VER;
                    desc = "Inner loop head at current=" + s.nodeStr(s.rCurrent);
                }
            }
            case R11_READ_CUR_VER -> {
                s.rCurVer = s.ver[s.rCurrent];
                if ((s.rCurVer & 1L) != 0L) {
                    s.rpc = ReaderPC.R10_LOOP_HEAD_CHECK_START;
                    desc = "current(" + s.nodeStr(s.rCurrent) + ").ver=" + s.rCurVer + " is odd -> retryNodeBusy";
                } else {
                    s.rpc = ReaderPC.R12_READ_CUR_GEN;
                    desc = "Read current(" + s.nodeStr(s.rCurrent) + ").ver=" + s.rCurVer + " (even)";
                }
            }
            case R12_READ_CUR_GEN -> {
                s.rCurGen = s.shrinkGen[s.rCurrent];
                s.rpc = ReaderPC.R13_CHECK_EXP_PAR_VER;
                desc = "Read current(" + s.nodeStr(s.rCurrent) + ").shrinkGen=" + s.rCurGen;
            }
            case R13_CHECK_EXP_PAR_VER -> {
                long actualParVer = s.ver[s.rExpParent];
                if (actualParVer != s.rExpParVer) {
                    setupRecovery(s,
                            s.rCurrent, s.rExpCurGen,
                            s.rExpParent, s.rExpParGen,
                            s.rExpGrand, s.rExpGrandGen,
                            s.rExpGreat, s.rExpGreatGen);
                    desc = "expectedParent(" + s.nodeStr(s.rExpParent) + ").ver=" + actualParVer + " != " + s.rExpParVer + " -> findRecoveryAnchor(current..great)";
                } else {
                    s.rpc = ReaderPC.R14_CHECK_RECIPROCAL_EDGE_PARENT;
                    desc = "Checked expectedParent(" + s.nodeStr(s.rExpParent) + ").ver==" + s.rExpParVer;
                }
            }
            case R14_CHECK_RECIPROCAL_EDGE_PARENT -> {
                if (s.parent[s.rCurrent] != s.rExpParent) {
                    setupRecovery(s,
                            s.rCurrent, s.rExpCurGen,
                            s.rExpParent, s.rExpParGen,
                            s.rExpGrand, s.rExpGrandGen,
                            s.rExpGreat, s.rExpGreatGen);
                    desc = "isNotExpectedChild: current.parent(" + s.nodeStr(s.parent[s.rCurrent]) + ") != expectedParent(" + s.nodeStr(s.rExpParent) + ") -> findRecoveryAnchor";
                } else {
                    s.rpc = ReaderPC.R15_CHECK_RECIPROCAL_EDGE_CHILD;
                    desc = "Checked current(" + s.nodeStr(s.rCurrent) + ").parent == " + s.nodeStr(s.rExpParent);
                }
            }
            case R15_CHECK_RECIPROCAL_EDGE_CHILD -> {
                int actualChild = s.rExpLeft ? s.left[s.rExpParent] : s.right[s.rExpParent];
                if (actualChild != s.rCurrent) {
                    setupRecovery(s,
                            s.rCurrent, s.rExpCurGen,
                            s.rExpParent, s.rExpParGen,
                            s.rExpGrand, s.rExpGrandGen,
                            s.rExpGreat, s.rExpGreatGen);
                    desc = "isNotExpectedChild: expectedParent." + (s.rExpLeft ? "left" : "right") + " != " + s.nodeStr(s.rCurrent) + " -> findRecoveryAnchor";
                } else {
                    s.rpc = ReaderPC.R16_CMP_AND_READ_SEL_CHILD;
                    desc = "Checked expectedParent(" + s.nodeStr(s.rExpParent) + ")." + (s.rExpLeft ? "left" : "right") + " == " + s.nodeStr(s.rCurrent);
                }
            }
            case R16_CMP_AND_READ_SEL_CHILD -> {
                s.rCmp = Integer.compare(s.rTargetKey, s.keys[s.rCurrent]);
                s.rSelChild = (s.rCmp < 0) ? s.left[s.rCurrent] : (s.rCmp > 0) ? s.right[s.rCurrent] : NULL;
                s.rpc = ReaderPC.R17_READ_SEL_CHILD_GEN;
                desc = "Compare " + s.rTargetKey + " vs " + s.nodeStr(s.rCurrent) + " (cmp=" + s.rCmp + "), read selectedChild=" + s.nodeStr(s.rSelChild);
            }
            case R17_READ_SEL_CHILD_GEN -> {
                s.rChildGen = (s.rSelChild == NULL) ? 0 : s.shrinkGen[s.rSelChild];
                s.rpc = ReaderPC.R18_RECHECK_CUR_VER;
                desc = "Read selectedChild(" + s.nodeStr(s.rSelChild) + ").shrinkGen=" + s.rChildGen;
            }
            case R18_RECHECK_CUR_VER -> {
                if (s.ver[s.rCurrent] != s.rCurVer) {
                    s.rpc = ReaderPC.R19_CUR_VER_MISMATCH_CHECK_GEN;
                    desc = "Recheck failed: current(" + s.nodeStr(s.rCurrent) + ").ver=" + s.ver[s.rCurrent] + " != " + s.rCurVer;
                } else {
                    s.rpc = ReaderPC.R20_RECHECK_EXP_PAR_VER;
                    desc = "Rechecked current(" + s.nodeStr(s.rCurrent) + ").ver==" + s.rCurVer;
                }
            }
            case R19_CUR_VER_MISMATCH_CHECK_GEN -> {
                if (s.shrinkGen[s.rCurrent] == s.rExpCurGen) {
                    s.rpc = ReaderPC.R10_LOOP_HEAD_CHECK_START;
                    desc = "current(" + s.nodeStr(s.rCurrent) + ").shrinkGen unchanged -> continue (retry same current)";
                } else {
                    setupRecovery(s,
                            s.rExpParent, s.rExpParGen,
                            s.rExpGrand, s.rExpGrandGen,
                            s.rExpGreat, s.rExpGreatGen,
                            NULL, 0);
                    desc = "current(" + s.nodeStr(s.rCurrent) + ").shrinkGen changed -> findRecoveryAnchor(parent..great)";
                }
            }
            case R20_RECHECK_EXP_PAR_VER -> {
                if (s.ver[s.rExpParent] != s.rExpParVer) {
                    setupRecovery(s,
                            s.rCurrent, s.rExpCurGen,
                            s.rExpParent, s.rExpParGen,
                            s.rExpGrand, s.rExpGrandGen,
                            s.rExpGreat, s.rExpGreatGen);
                    desc = "Post-snapshot expectedParent(" + s.nodeStr(s.rExpParent) + ").ver mismatch -> findRecoveryAnchor(current..great)";
                } else {
                    s.rpc = ReaderPC.R21_EVAL_OUTCOME;
                    desc = "Rechecked expectedParent(" + s.nodeStr(s.rExpParent) + ").ver==" + s.rExpParVer;
                }
            }
            case R21_EVAL_OUTCOME -> {
                if (s.rCmp == 0) {
                    s.rpc = ReaderPC.R_RETURN_FOUND;
                    desc = "Return FOUND at node " + s.nodeStr(s.rCurrent);
                } else if (s.rSelChild != NULL) {
                    if (useM3) {
                        if (s.rCmp < 0) {
                            s.rAL = s.rCurrent;
                            s.rVerAL = s.rCurVer;
                        } else {
                            s.rAR = s.rCurrent;
                            s.rVerAR = s.rCurVer;
                        }
                    }
                    int oldCur = s.rCurrent;
                    s.rExpGreat = s.rExpGrand;
                    s.rExpGreatGen = s.rExpGrandGen;
                    s.rExpGrand = s.rExpParent;
                    s.rExpGrandGen = s.rExpParGen;
                    s.rExpParent = s.rCurrent;
                    s.rExpParVer = s.rCurVer;
                    s.rExpParGen = s.rCurGen;
                    s.rExpLeft = (s.rCmp < 0);
                    s.rCurrent = s.rSelChild;
                    s.rExpCurGen = s.rChildGen;
                    s.rpc = ReaderPC.R10_LOOP_HEAD_CHECK_START;
                    desc = "descendToChild: " + s.nodeStr(oldCur) + " -> " + s.nodeStr(s.rCurrent)
                            + (useM3 ? " [A_R=" + s.nodeStr(s.rAR) + "@" + s.rVerAR + ", A_L=" + s.nodeStr(s.rAL) + "@" + s.rVerAL + "]" : "");
                } else {
                    if (s.trackGhost && s.successorTransplantedAfterRecovery) {
                        s.terminalReachedAfterTransplant = true;
                        s.witnessTermNode = s.rCurrent;
                        s.witnessTermNodeVer = s.rCurVer;
                        s.witnessAR = s.rAR;
                        s.witnessCapturedVerAR = s.rVerAR;
                        s.witnessActualVerAR = (s.rAR == NULL) ? -1L : s.ver[s.rAR];
                        s.witnessAL = s.rAL;
                        s.witnessCapturedVerAL = s.rVerAL;
                        s.witnessActualVerAL = (s.rAL == NULL) ? -1L : s.ver[s.rAL];
                    }
                    if (!useM3) {
                        if (s.trackGhost && s.terminalReachedAfterTransplant) {
                            s.negativeResultAccepted = true;
                        }
                        s.rpc = ReaderPC.R_RETURN_NOT_FOUND;
                        desc = "selectedChild is null at " + s.nodeStr(s.rCurrent) + " -> return NOT_FOUND";
                    } else {
                        s.rpc = ReaderPC.R22_TERMINAL_M3_CHECK_AR;
                        desc = "selectedChild is null at " + s.nodeStr(s.rCurrent) + " -> check M3 A_R/A_L";
                    }
                }
            }
            case R22_TERMINAL_M3_CHECK_AR -> {
                if (s.rAR != NULL && s.ver[s.rAR] != s.rVerAR) {
                    if (s.trackGhost && s.terminalReachedAfterTransplant) {
                        s.certificateRejected = true;
                    }
                    s.rResume = false;
                    s.rpc = ReaderPC.R00_START_CHECK_DETACHED;
                    desc = "M3 INVALIDATION: A_R(" + s.nodeStr(s.rAR) + ").ver=" + s.ver[s.rAR] + " != " + s.rVerAR + " -> retryInsertAtRoot";
                } else {
                    s.rpc = ReaderPC.R23_TERMINAL_M3_CHECK_AL;
                    desc = "M3 A_R(" + s.nodeStr(s.rAR) + ") check passed";
                }
            }
            case R23_TERMINAL_M3_CHECK_AL -> {
                if (s.rAL != NULL && s.ver[s.rAL] != s.rVerAL) {
                    if (s.trackGhost && s.terminalReachedAfterTransplant) {
                        s.certificateRejected = true;
                    }
                    s.rResume = false;
                    s.rpc = ReaderPC.R00_START_CHECK_DETACHED;
                    desc = "M3 INVALIDATION: A_L(" + s.nodeStr(s.rAL) + ").ver=" + s.ver[s.rAL] + " != " + s.rVerAL + " -> retryInsertAtRoot";
                } else {
                    if (s.trackGhost && s.terminalReachedAfterTransplant) {
                        s.negativeResultAccepted = true;
                    }
                    s.rpc = ReaderPC.R_RETURN_NOT_FOUND;
                    desc = "M3 A_L(" + s.nodeStr(s.rAL) + ") check passed -> return NOT_FOUND";
                }
            }

            // tryCreateRecoveryAnchor fine-grained steps
            case RA0_INIT_LIST -> {
                if (s.rRecIdx >= 4) {
                    s.rResume = false;
                    s.rpc = ReaderPC.R00_START_CHECK_DETACHED;
                    desc = "findRecoveryAnchor returned null -> continue retryInsertAtRoot";
                } else {
                    s.rpc = ReaderPC.RA1_CHECK_CANDIDATE_BASIC;
                    desc = "tryCreateRecoveryAnchor(slot=" + s.rRecIdx + ", cand=" + s.nodeStr(s.rRecCandidates[s.rRecIdx]) + ")";
                }
            }
            case RA1_CHECK_CANDIDATE_BASIC -> {
                int candidate = s.rRecCandidates[s.rRecIdx];
                if (candidate == NULL || candidate == SENTINEL) {
                    s.rRecIdx++;
                    s.rpc = ReaderPC.RA0_INIT_LIST;
                    desc = "Candidate is null or RootSentinel -> reject";
                } else {
                    s.rpc = ReaderPC.RA2_READ_CANDIDATE_VER;
                    desc = "Candidate " + s.nodeStr(candidate) + " is non-sentinel Node";
                }
            }
            case RA2_READ_CANDIDATE_VER -> {
                int candidate = s.rRecCandidates[s.rRecIdx];
                s.rAnchorCandidateVer = s.ver[candidate];
                s.rpc = ReaderPC.RA3A_READ_CANDIDATE_GEN;
                desc = "Read candidate(" + s.nodeStr(candidate) + ").ver=" + s.rAnchorCandidateVer;
            }
            case RA3A_READ_CANDIDATE_GEN -> {
                int candidate = s.rRecCandidates[s.rRecIdx];
                s.rAnchorCandidateGen = s.shrinkGen[candidate];
                s.rpc = ReaderPC.RA3B_READ_CANDIDATE_PAR;
                desc = "Read candidate(" + s.nodeStr(candidate) + ").shrinkGen=" + s.rAnchorCandidateGen;
            }
            case RA3B_READ_CANDIDATE_PAR -> {
                int candidate = s.rRecCandidates[s.rRecIdx];
                int expGen = s.rRecGens[s.rRecIdx];
                s.rAnchorObsPar = s.parent[candidate];
                if ((s.rAnchorCandidateVer & 1L) != 0L
                        || s.rAnchorCandidateGen != expGen
                        || s.rAnchorObsPar == NULL) {
                    s.rRecIdx++;
                    s.rpc = ReaderPC.RA0_INIT_LIST;
                    desc = "Rejected candidate " + s.nodeStr(candidate) + " (odd ver, shrinkGen!=" + expGen + ", or parent==null)";
                } else {
                    s.rpc = ReaderPC.RA4_READ_PAR_VER;
                    desc = "Read candidate(" + s.nodeStr(candidate) + ").parent=" + s.nodeStr(s.rAnchorObsPar);
                }
            }
            case RA4_READ_PAR_VER -> {
                int par = s.rAnchorObsPar;
                s.rAnchorParVer = s.ver[par];
                if ((s.rAnchorParVer & 1L) != 0L) {
                    s.rRecIdx++;
                    s.rpc = ReaderPC.RA0_INIT_LIST;
                    desc = "Rejected candidate: parent(" + s.nodeStr(par) + ").ver=" + s.rAnchorParVer + " is odd";
                } else {
                    s.rpc = ReaderPC.RA5A_READ_PAR_GEN;
                    desc = "Read parent(" + s.nodeStr(par) + ").ver=" + s.rAnchorParVer + " (even)";
                }
            }
            case RA5A_READ_PAR_GEN -> {
                int par = s.rAnchorObsPar;
                s.rAnchorParGen = s.shrinkGen[par];
                s.rpc = ReaderPC.RA5B_READ_PAR_LEFT;
                desc = "Read parent(" + s.nodeStr(par) + ").shrinkGen=" + s.rAnchorParGen;
            }
            case RA5B_READ_PAR_LEFT -> {
                int candidate = s.rRecCandidates[s.rRecIdx];
                int par = s.rAnchorObsPar;
                s.rAnchorIsLeft = (s.left[par] == candidate);
                s.rpc = ReaderPC.RA6A_RECHECK_PAR_RIGHT;
                desc = "Read currentIsLeft = (parent(" + s.nodeStr(par) + ").left == " + s.nodeStr(candidate) + ") -> " + s.rAnchorIsLeft;
            }
            case RA6A_RECHECK_PAR_RIGHT -> {
                int candidates = s.rRecCandidates[s.rRecIdx];
                int par = s.rAnchorObsPar;
                if (!s.rAnchorIsLeft && s.right[par] != candidates) {
                    s.rRecIdx++;
                    s.rpc = ReaderPC.RA0_INIT_LIST;
                    desc = "Rejected candidate: parent.right != " + s.nodeStr(candidates);
                } else {
                    s.rpc = ReaderPC.RA6B_RECHECK_CANDIDATE_PAR;
                    desc = "Verified parent child edge to " + s.nodeStr(candidates);
                }
            }
            case RA6B_RECHECK_CANDIDATE_PAR -> {
                int candidates = s.rRecCandidates[s.rRecIdx];
                int par = s.rAnchorObsPar;
                if (s.parent[candidates] != par) {
                    s.rRecIdx++;
                    s.rpc = ReaderPC.RA0_INIT_LIST;
                    desc = "Rejected candidate: candidate.parent changed";
                } else {
                    s.rpc = ReaderPC.RA6C_RECHECK_CANDIDATE_VER;
                    desc = "Rechecked candidate(" + s.nodeStr(candidates) + ").parent == " + s.nodeStr(par);
                }
            }
            case RA6C_RECHECK_CANDIDATE_VER -> {
                int candidate = s.rRecCandidates[s.rRecIdx];
                if (s.ver[candidate] != s.rAnchorCandidateVer) {
                    s.rRecIdx++;
                    s.rpc = ReaderPC.RA0_INIT_LIST;
                    desc = "Rejected candidate: candidate.ver changed";
                } else {
                    s.rpc = ReaderPC.RA6D_RECHECK_CANDIDATE_GEN;
                    desc = "Rechecked candidate(" + s.nodeStr(candidate) + ").ver == " + s.rAnchorCandidateVer;
                }
            }
            case RA6D_RECHECK_CANDIDATE_GEN -> {
                int candidates = s.rRecCandidates[s.rRecIdx];
                int expGen = s.rRecGens[s.rRecIdx];
                if (s.shrinkGen[candidates] != expGen) {
                    s.rRecIdx++;
                    s.rpc = ReaderPC.RA0_INIT_LIST;
                    desc = "Rejected candidate: candidate.shrinkGen changed";
                } else {
                    s.rpc = ReaderPC.RA6E_RECHECK_PAR_VER_AND_APPLY;
                    desc = "Rechecked candidate(" + s.nodeStr(candidates) + ").shrinkGen == " + expGen;
                }
            }
            case RA6E_RECHECK_PAR_VER_AND_APPLY -> {
                int candidates = s.rRecCandidates[s.rRecIdx];
                int expGen = s.rRecGens[s.rRecIdx];
                int par = s.rAnchorObsPar;
                if (s.ver[par] != s.rAnchorParVer) {
                    s.rRecIdx++;
                    s.rpc = ReaderPC.RA0_INIT_LIST;
                    desc = "Rejected candidate: parent.ver changed";
                } else {
                    s.rCurrent = candidates;
                    s.rExpParent = par;
                    s.rExpParVer = s.rAnchorParVer;
                    s.rExpCurGen = expGen;
                    s.rExpParGen = s.rAnchorParGen;
                    s.rExpLeft = s.rAnchorIsLeft;
                    s.rExpGrand = NULL;
                    s.rExpGreat = NULL;
                    if (s.trackGhost && s.rotationCompleted && s.keys[candidates] == 65 && s.keys[par] == 75) {
                        s.recoveredAt65AfterRotation = true;
                    }
                    s.rpc = ReaderPC.R10_LOOP_HEAD_CHECK_START;
                    desc = "applyRecoveredAnchor: current=" + s.nodeStr(candidates) + ", expectedParent=" + s.nodeStr(par) + " (ver=" + s.rAnchorParVer + ")";
                }
            }
            default -> throw new IllegalStateException("Unhandled ReaderPC: " + s.rpc);
        }
        return new StepRecord("READER", desc, s);
    }

    // -------------------------------------------------------------------------
    // WRITER STATE MACHINE (AbstractTree.delete & Node.extractExtremeChildLocked)
    // -------------------------------------------------------------------------

    static StepRecord stepWriter(State in) {
        if (in.wpc == WriterPC.W28_DONE) {
            return null;
        }
        State s = new State(in);
        String desc;

        switch (s.wpc) {
            case W00_LOCK_TARGET_PARENT -> {
                int x = s.wDeleteNode;
                int tp = s.parent[x];
                if (tp == NULL || s.owner[tp] != OWNER_NONE) return null;
                s.wTargetParent = tp;
                s.owner[tp] = OWNER_WRITER;
                s.wpc = WriterPC.W01_LOCK_TARGET;
                desc = "candidateParent(" + s.nodeStr(tp) + ").lockStructureStable()";
            }
            case W01_LOCK_TARGET -> {
                int x = s.wDeleteNode;
                if (s.owner[x] != OWNER_NONE) return null;
                s.owner[x] = OWNER_WRITER;
                s.wpc = WriterPC.W02_CHOOSE_SIDE_AND_LOCK_SIDE_ROOT;
                desc = "candidate(" + s.nodeStr(x) + ").lockStructureStable()";
            }
            case W02_CHOOSE_SIDE_AND_LOCK_SIDE_ROOT -> {
                int x = s.wDeleteNode;
                int l = s.left[x];
                int r = s.right[x];
                s.wSmallest = s.height[l] <= s.height[r];
                int sr = s.wSmallest ? r : l;
                if (s.owner[sr] != OWNER_NONE) return null;
                s.wSideRoot = sr;
                s.owner[sr] = OWNER_WRITER;
                s.wpc = WriterPC.W03_FIND_EXTREME_AND_LOCK_CANDIDATE_PARENT;
                desc = "Select side (smallest=" + s.wSmallest + "), sideRoot(" + s.nodeStr(s.wSideRoot) + ").lockStructureStable()";
            }
            case W03_FIND_EXTREME_AND_LOCK_CANDIDATE_PARENT -> {
                int cur = s.wSideRoot;
                while (true) {
                    if ((s.ver[cur] & 1L) != 0L) return null;
                    int next = s.wSmallest ? s.left[cur] : s.right[cur];
                    if (next == NULL) break;
                    cur = next;
                }
                int cp = s.parent[cur];
                if (cp == NULL || (s.ver[cp] & 1L) != 0L) return null;
                if (cp != s.wSideRoot && s.owner[cp] != OWNER_NONE) {
                    return null;
                }
                s.wCandidate = cur;
                s.wCandidateParent = cp;
                if (cp != s.wSideRoot) {
                    s.owner[cp] = OWNER_WRITER;
                }
                s.wpc = WriterPC.W04_LOCK_EXTREME_CANDIDATE;
                desc = "Locate extreme cand=" + s.nodeStr(s.wCandidate) + ", candidateParent(" + s.nodeStr(s.wCandidateParent) + ").lockStructureStable()";
            }
            case W04_LOCK_EXTREME_CANDIDATE -> {
                if (s.owner[s.wCandidate] != OWNER_NONE) {
                    return null;
                }
                s.owner[s.wCandidate] = OWNER_WRITER;
                s.wpc = WriterPC.W05_MARK_CANDIDATE_PARENT_ON;
                desc = "extremeCandidate(" + s.nodeStr(s.wCandidate) + ").lockStructureStable()";
            }
            case W05_MARK_CANDIDATE_PARENT_ON -> {
                s.ver[s.wCandidateParent]++;
                s.wpc = WriterPC.W06_MARK_EXTREME_CANDIDATE_ON;
                desc = "candidateParent(" + s.nodeStr(s.wCandidateParent) + ").lockedMarkStructureOn() -> ver=" + s.ver[s.wCandidateParent];
            }
            case W06_MARK_EXTREME_CANDIDATE_ON -> {
                s.ver[s.wCandidate]++;
                s.wpc = WriterPC.W07_INSPECT_EXTREME_CHILDREN;
                desc = "extremeCandidate(" + s.nodeStr(s.wCandidate) + ").lockedMarkStructureOn() -> ver=" + s.ver[s.wCandidate];
            }
            case W07_INSPECT_EXTREME_CHILDREN -> {
                int cp = s.wCandidateParent;
                int c = s.wCandidate;
                s.wExtractLeft = (s.left[cp] == c);
                s.wRepChild = (s.left[c] == NULL) ? s.right[c] : s.left[c];
                if (s.wRepChild == NULL) {
                    s.wpc = WriterPC.W08B_RECORD_REMOVED_EDGE;
                } else {
                    s.wpc = WriterPC.W08A_LOCK_AND_MARK_REP_CHILD_ON;
                }
                desc = "Inspect extremeCandidate(" + s.nodeStr(c) + "): extractLeft=" + s.wExtractLeft + ", replacingChild=" + s.nodeStr(s.wRepChild);
            }
            case W08A_LOCK_AND_MARK_REP_CHILD_ON -> {
                int rc = s.wRepChild;
                if (s.owner[rc] != OWNER_NONE) return null;
                s.owner[rc] = OWNER_WRITER;
                s.ver[rc]++;
                s.wpc = WriterPC.W08B_RECORD_REMOVED_EDGE;
                desc = "replacingChild(" + s.nodeStr(rc) + ").lockStructureStable() + lockedMarkStructureOn()";
            }
            case W08B_RECORD_REMOVED_EDGE -> {
                int cp = s.wCandidateParent;
                if (s.wExtractLeft) {
                    s.removedLeft[cp] = s.left[cp];
                } else {
                    s.removedRight[cp] = s.right[cp];
                }
                s.wpc = WriterPC.W08C_WRITE_CANDIDATE_PARENT_CHILD_EDGE;
                desc = "Set candidateParent(" + s.nodeStr(cp) + ")." + (s.wExtractLeft ? "removedLeft" : "removedRight") + " = " + s.nodeStr(s.wCandidate);
            }
            case W08C_WRITE_CANDIDATE_PARENT_CHILD_EDGE -> {
                int cp = s.wCandidateParent;
                if (s.wExtractLeft) {
                    s.left[cp] = s.wRepChild;
                } else {
                    s.right[cp] = s.wRepChild;
                }
                if (s.wRepChild == NULL) {
                    s.wpc = WriterPC.W09A_CLEAR_CANDIDATE_LEFT;
                } else {
                    s.wpc = WriterPC.W08D_WRITE_REP_CHILD_PARENT;
                }
                desc = "Write candidateParent(" + s.nodeStr(cp) + ")." + (s.wExtractLeft ? "left" : "right") + " = " + s.nodeStr(s.wRepChild);
            }
            case W08D_WRITE_REP_CHILD_PARENT -> {
                s.parent[s.wRepChild] = s.wCandidateParent;
                s.wpc = WriterPC.W08E_MARK_REP_CHILD_OFF_AND_UNLOCK;
                desc = "Write replacingChild(" + s.nodeStr(s.wRepChild) + ").parent = " + s.nodeStr(s.wCandidateParent);
            }
            case W08E_MARK_REP_CHILD_OFF_AND_UNLOCK -> {
                int rc = s.wRepChild;
                s.ver[rc]++;
                s.owner[rc] = OWNER_NONE;
                s.wpc = WriterPC.W09A_CLEAR_CANDIDATE_LEFT;
                desc = "replacingChild(" + s.nodeStr(rc) + ").lockedMarkStructureOff() + unlockStructure()";
            }
            case W09A_CLEAR_CANDIDATE_LEFT -> {
                s.left[s.wCandidate] = NULL;
                s.wpc = WriterPC.W09B_CLEAR_CANDIDATE_RIGHT;
                desc = "Write childToExtract(" + s.nodeStr(s.wCandidate) + ").left = null";
            }
            case W09B_CLEAR_CANDIDATE_RIGHT -> {
                s.right[s.wCandidate] = NULL;
                s.wpc = WriterPC.W10_MARK_TARGET_PARENT_ON;
                desc = "Write childToExtract(" + s.nodeStr(s.wCandidate) + ").right = null";
            }
            case W10_MARK_TARGET_PARENT_ON -> {
                s.ver[s.wTargetParent]++;
                s.wpc = WriterPC.W11_MARK_TARGET_ON;
                desc = "targetParent(" + s.nodeStr(s.wTargetParent) + ").lockedMarkStructureOn() -> ver=" + s.ver[s.wTargetParent];
            }
            case W11_MARK_TARGET_ON -> {
                s.ver[s.wDeleteNode]++;
                s.wpc = WriterPC.W12A_READ_TARGET_LEFT;
                desc = "nodeToBeReplaced(" + s.nodeStr(s.wDeleteNode) + ").lockedMarkStructureOn() -> ver=" + s.ver[s.wDeleteNode];
            }
            case W12A_READ_TARGET_LEFT -> {
                s.wTargetLeft = s.left[s.wDeleteNode];
                s.wpc = WriterPC.W12B_READ_TARGET_RIGHT;
                desc = "Read targetLeft = " + s.nodeStr(s.wTargetLeft);
            }
            case W12B_READ_TARGET_RIGHT -> {
                s.wTargetRight = s.right[s.wDeleteNode];
                s.wpc = WriterPC.W13A_WRITE_CANDIDATE_LEFT;
                desc = "Read targetRight = " + s.nodeStr(s.wTargetRight);
            }
            case W13A_WRITE_CANDIDATE_LEFT -> {
                s.left[s.wCandidate] = s.wTargetLeft;
                s.wpc = (s.wTargetLeft == NULL) ? WriterPC.W14A_WRITE_CANDIDATE_RIGHT : WriterPC.W13B_WRITE_TARGET_LEFT_PARENT;
                desc = "Write childToExtract(" + s.nodeStr(s.wCandidate) + ").left = " + s.nodeStr(s.wTargetLeft);
            }
            case W13B_WRITE_TARGET_LEFT_PARENT -> {
                s.parent[s.wTargetLeft] = s.wCandidate;
                s.wpc = WriterPC.W14A_WRITE_CANDIDATE_RIGHT;
                desc = "Write targetLeft(" + s.nodeStr(s.wTargetLeft) + ").parent = " + s.nodeStr(s.wCandidate);
            }
            case W14A_WRITE_CANDIDATE_RIGHT -> {
                s.right[s.wCandidate] = s.wTargetRight;
                s.wpc = (s.wTargetRight == NULL) ? WriterPC.W15_WRITE_TARGET_PARENT_CHILD_EDGE : WriterPC.W14B_WRITE_TARGET_RIGHT_PARENT;
                desc = "Write childToExtract(" + s.nodeStr(s.wCandidate) + ").right = " + s.nodeStr(s.wTargetRight);
            }
            case W14B_WRITE_TARGET_RIGHT_PARENT -> {
                s.parent[s.wTargetRight] = s.wCandidate;
                s.wpc = WriterPC.W15_WRITE_TARGET_PARENT_CHILD_EDGE;
                desc = "Write targetRight(" + s.nodeStr(s.wTargetRight) + ").parent = " + s.nodeStr(s.wCandidate);
            }
            case W15_WRITE_TARGET_PARENT_CHILD_EDGE -> {
                int tp = s.wTargetParent;
                int x = s.wDeleteNode;
                if (s.left[tp] == x) {
                    s.left[tp] = s.wCandidate;
                } else {
                    s.right[tp] = s.wCandidate;
                }
                s.logicallyPresent[x] = false;
                s.wpc = WriterPC.W16A_WRITE_CANDIDATE_PARENT;
                desc = "Write targetParent(" + s.nodeStr(tp) + ") child = " + s.nodeStr(s.wCandidate);
            }
            case W16A_WRITE_CANDIDATE_PARENT -> {
                s.parent[s.wCandidate] = s.wTargetParent;
                s.wpc = WriterPC.W16B_WRITE_CANDIDATE_HEIGHT;
                desc = "Write childToExtract(" + s.nodeStr(s.wCandidate) + ").parent = " + s.nodeStr(s.wTargetParent);
            }
            case W16B_WRITE_CANDIDATE_HEIGHT -> {
                s.height[s.wCandidate] = s.height[s.wDeleteNode];
                s.wpc = WriterPC.W17A_CLEAR_TARGET_LEFT;
                desc = "Write childToExtract(" + s.nodeStr(s.wCandidate) + ").height = " + s.height[s.wDeleteNode];
            }
            case W17A_CLEAR_TARGET_LEFT -> {
                s.left[s.wDeleteNode] = NULL;
                s.wpc = WriterPC.W17B_CLEAR_TARGET_RIGHT;
                desc = "Write nodeToBeReplaced(" + s.nodeStr(s.wDeleteNode) + ").left = null";
            }
            case W17B_CLEAR_TARGET_RIGHT -> {
                s.right[s.wDeleteNode] = NULL;
                s.wpc = WriterPC.W17C_CLEAR_TARGET_PARENT;
                desc = "Write nodeToBeReplaced(" + s.nodeStr(s.wDeleteNode) + ").right = null";
            }
            case W17C_CLEAR_TARGET_PARENT -> {
                s.parent[s.wDeleteNode] = NULL;
                s.wpc = WriterPC.W18_INCREMENT_CANDIDATE_PARENT_SHRINK_GEN;
                desc = "Write nodeToBeReplaced(" + s.nodeStr(s.wDeleteNode) + ").parent = null";
            }
            case W18_INCREMENT_CANDIDATE_PARENT_SHRINK_GEN -> {
                s.shrinkGen[s.wCandidateParent]++;
                s.wpc = WriterPC.W19_MARK_TARGET_OFF;
                desc = "candidateParent(" + s.nodeStr(s.wCandidateParent) + ").lockedIncrementRangeShrinkGeneration() -> " + s.shrinkGen[s.wCandidateParent];
            }
            case W19_MARK_TARGET_OFF -> {
                s.ver[s.wDeleteNode]++;
                s.wpc = WriterPC.W20_MARK_TARGET_PARENT_OFF;
                desc = "nodeToBeReplaced(" + s.nodeStr(s.wDeleteNode) + ").lockedMarkStructureOff() -> ver=" + s.ver[s.wDeleteNode];
            }
            case W20_MARK_TARGET_PARENT_OFF -> {
                s.ver[s.wTargetParent]++;
                s.wpc = WriterPC.W21_MARK_EXTREME_CANDIDATE_OFF;
                desc = "targetParent(" + s.nodeStr(s.wTargetParent) + ").lockedMarkStructureOff() -> ver=" + s.ver[s.wTargetParent];
            }
            case W21_MARK_EXTREME_CANDIDATE_OFF -> {
                s.ver[s.wCandidate]++;
                s.wpc = WriterPC.W22_MARK_CANDIDATE_PARENT_OFF;
                desc = "extremeCandidate(" + s.nodeStr(s.wCandidate) + ").lockedMarkStructureOff() -> ver=" + s.ver[s.wCandidate];
            }
            case W22_MARK_CANDIDATE_PARENT_OFF -> {
                s.ver[s.wCandidateParent]++;
                s.wpc = WriterPC.W23_UNLOCK_EXTREME_CANDIDATE;
                desc = "candidateParent(" + s.nodeStr(s.wCandidateParent) + ").lockedMarkStructureOff() -> ver=" + s.ver[s.wCandidateParent];
            }
            case W23_UNLOCK_EXTREME_CANDIDATE -> {
                s.owner[s.wCandidate] = OWNER_NONE;
                s.wpc = WriterPC.W24_UNLOCK_CANDIDATE_PARENT;
                desc = "extremeCandidate(" + s.nodeStr(s.wCandidate) + ").unlockStructure()";
            }
            case W24_UNLOCK_CANDIDATE_PARENT -> {
                if (s.wCandidateParent != s.wSideRoot) {
                    s.owner[s.wCandidateParent] = OWNER_NONE;
                }
                s.wpc = WriterPC.W25_UNLOCK_SIDE_ROOT;
                desc = "candidateParent(" + s.nodeStr(s.wCandidateParent) + ").unlockStructure() (if != sideRoot)";
            }
            case W25_UNLOCK_SIDE_ROOT -> {
                s.owner[s.wSideRoot] = OWNER_NONE;
                s.wpc = WriterPC.W26_UNLOCK_TARGET;
                desc = "sideRoot(" + s.nodeStr(s.wSideRoot) + ").unlockStructure()";
            }
            case W26_UNLOCK_TARGET -> {
                s.owner[s.wDeleteNode] = OWNER_NONE;
                s.wpc = WriterPC.W27_UNLOCK_TARGET_PARENT;
                desc = "candidate(" + s.nodeStr(s.wDeleteNode) + ").unlockStructure()";
            }
            case W27_UNLOCK_TARGET_PARENT -> {
                s.owner[s.wTargetParent] = OWNER_NONE;
                s.wpc = WriterPC.W28_DONE;
                if (s.trackGhost && s.recoveredAt65AfterRotation) {
                    s.successorTransplantedAfterRecovery = true;
                }
                for (int i = 0; i < s.numNodes; i++) {
                    if (s.owner[i] == OWNER_WRITER) {
                        throw new IllegalStateException("Unreleased WRITER lock on node " + i);
                    }
                }
                desc = "candidateParent(" + s.nodeStr(s.wTargetParent) + ").unlockStructure() [WRITER DONE]";
            }
            default -> throw new IllegalStateException("Unhandled WriterPC: " + s.wpc);
        }
        return new StepRecord("WRITER", desc, s);
    }

    // -------------------------------------------------------------------------
    // ROTATOR STATE MACHINE (Single Right Rotation at current=70 under parent=75)
    // -------------------------------------------------------------------------

    static StepRecord stepRotator(State in) {
        if (in.tpc == RotatorPC.T_DISABLED || in.tpc == RotatorPC.T23_DONE) {
            return null;
        }
        State s = new State(in);
        String desc;

        switch (s.tpc) {
            case T00_LOCK_PARENT_75 -> {
                int p = s.tParent;
                if (s.owner[p] != OWNER_NONE) return null;
                s.owner[p] = OWNER_ROTATOR;
                s.tpc = RotatorPC.T01_LOCK_CURRENT_70;
                desc = "parent(" + s.nodeStr(p) + ").lockStructureStable()";
            }
            case T01_LOCK_CURRENT_70 -> {
                int p = s.tParent;
                int c = s.tCurrent;
                if (s.parent[c] != p || (s.left[p] != c && s.right[p] != c)) {
                    s.owner[p] = OWNER_NONE;
                    s.tpc = RotatorPC.T23_DONE;
                    desc = "parent/current relation changed -> abort rotation";
                } else {
                    if (s.owner[c] != OWNER_NONE) return null;
                    s.owner[c] = OWNER_ROTATOR;
                    s.tpc = RotatorPC.T02_LOCK_HEAVY_65;
                    desc = "current(" + s.nodeStr(c) + ").lockStructureStable()";
                }
            }
            case T02_LOCK_HEAVY_65 -> {
                int l = s.tHeavy;
                if (s.left[s.tCurrent] != l || s.owner[l] != OWNER_NONE) {
                    return null;
                }
                s.owner[l] = OWNER_ROTATOR;
                s.tpc = RotatorPC.T03_LOCK_LEFT_LEFT_60;
                desc = "heavyChild(" + s.nodeStr(l) + ").lockStructureStable()";
            }
            case T03_LOCK_LEFT_LEFT_60 -> {
                int ll = s.tLeftLeft;
                if (s.left[s.tHeavy] != ll || s.owner[ll] != OWNER_NONE) {
                    return null;
                }
                s.owner[ll] = OWNER_ROTATOR;
                validateRightRotationPreconditions(s);
                s.tpc = RotatorPC.T04_MARK_PARENT_75_ON;
                desc = "leftLeft(" + s.nodeStr(ll) + ").lockStructureStable() + verified preconditions";
            }
            case T04_MARK_PARENT_75_ON -> {
                s.ver[s.tParent]++;
                s.tpc = RotatorPC.T05_MARK_CURRENT_70_ON;
                desc = "parent(" + s.nodeStr(s.tParent) + ").lockedMarkStructureOn() -> ver=" + s.ver[s.tParent];
            }
            case T05_MARK_CURRENT_70_ON -> {
                s.ver[s.tCurrent]++;
                s.tpc = RotatorPC.T06_MARK_HEAVY_65_ON;
                desc = "current(" + s.nodeStr(s.tCurrent) + ").lockedMarkStructureOn() -> ver=" + s.ver[s.tCurrent];
            }
            case T06_MARK_HEAVY_65_ON -> {
                s.ver[s.tHeavy]++;
                s.tpc = RotatorPC.T07_READ_LEFT_RIGHT;
                desc = "left(" + s.nodeStr(s.tHeavy) + ").lockedMarkStructureOn() -> ver=" + s.ver[s.tHeavy];
            }
            case T07_READ_LEFT_RIGHT -> {
                s.tLeftRight = s.right[s.tHeavy];
                if (s.tLeftRight != NULL) {
                    throw new IllegalStateException("Expected left.right == null in single right rotation scenario");
                }
                s.tpc = RotatorPC.T08_WRITE_CURRENT_LEFT;
                desc = "Read leftRight = left(" + s.nodeStr(s.tHeavy) + ").right -> null";
            }
            case T08_WRITE_CURRENT_LEFT -> {
                s.left[s.tCurrent] = s.tLeftRight;
                s.tpc = RotatorPC.T09_WRITE_HEAVY_RIGHT;
                desc = "Write current(" + s.nodeStr(s.tCurrent) + ").left = null";
            }
            case T09_WRITE_HEAVY_RIGHT -> {
                s.right[s.tHeavy] = s.tCurrent;
                s.tpc = RotatorPC.T10_WRITE_CURRENT_PARENT;
                desc = "Write left(" + s.nodeStr(s.tHeavy) + ").right = " + s.nodeStr(s.tCurrent);
            }
            case T10_WRITE_CURRENT_PARENT -> {
                s.parent[s.tCurrent] = s.tHeavy;
                s.tpc = RotatorPC.T11_REPLACE_PARENT_CHILD;
                desc = "Write current(" + s.nodeStr(s.tCurrent) + ").parent = " + s.nodeStr(s.tHeavy);
            }
            case T11_REPLACE_PARENT_CHILD -> {
                int p = s.tParent;
                if (s.left[p] == s.tCurrent) {
                    s.left[p] = s.tHeavy;
                } else if (s.right[p] == s.tCurrent) {
                    s.right[p] = s.tHeavy;
                } else {
                    throw new IllegalStateException("AVL rotation parent/child link changed while locked");
                }
                s.tpc = RotatorPC.T12_WRITE_HEAVY_PARENT;
                desc = "replaceChildLocked: parent(" + s.nodeStr(p) + ").left = " + s.nodeStr(s.tHeavy);
            }
            case T12_WRITE_HEAVY_PARENT -> {
                s.parent[s.tHeavy] = s.tParent;
                s.tpc = RotatorPC.T13_INC_CURRENT_70_SHRINK_GEN;
                desc = "replaceChildLocked: newChild(" + s.nodeStr(s.tHeavy) + ").parent = " + s.nodeStr(s.tParent);
            }
            case T13_INC_CURRENT_70_SHRINK_GEN -> {
                s.shrinkGen[s.tCurrent]++;
                s.tpc = RotatorPC.T14_RECALC_CURRENT_70_HEIGHT;
                desc = "current(" + s.nodeStr(s.tCurrent) + ").lockedIncrementRangeShrinkGeneration() -> " + s.shrinkGen[s.tCurrent];
            }
            case T14_RECALC_CURRENT_70_HEIGHT -> {
                int c = s.tCurrent;
                int lh = (s.left[c] == NULL) ? 0 : s.height[s.left[c]];
                int rh = (s.right[c] == NULL) ? 0 : s.height[s.right[c]];
                s.height[c] = Math.max(lh, rh) + 1;
                s.tpc = RotatorPC.T15_RECALC_HEAVY_65_HEIGHT;
                desc = "current(" + s.nodeStr(c) + ").recalculateHeightLocked() -> " + s.height[c];
            }
            case T15_RECALC_HEAVY_65_HEIGHT -> {
                int l = s.tHeavy;
                int lh = (s.left[l] == NULL) ? 0 : s.height[s.left[l]];
                int rh = (s.right[l] == NULL) ? 0 : s.height[s.right[l]];
                s.height[l] = Math.max(lh, rh) + 1;
                s.tpc = RotatorPC.T16_MARK_HEAVY_65_OFF;
                desc = "left(" + s.nodeStr(l) + ").recalculateHeightLocked() -> " + s.height[l];
            }
            case T16_MARK_HEAVY_65_OFF -> {
                s.ver[s.tHeavy]++;
                s.tpc = RotatorPC.T17_MARK_CURRENT_70_OFF;
                desc = "left(" + s.nodeStr(s.tHeavy) + ").lockedMarkStructureOff() -> ver=" + s.ver[s.tHeavy];
            }
            case T17_MARK_CURRENT_70_OFF -> {
                s.ver[s.tCurrent]++;
                s.tpc = RotatorPC.T18_MARK_PARENT_75_OFF;
                desc = "current(" + s.nodeStr(s.tCurrent) + ").lockedMarkStructureOff() -> ver=" + s.ver[s.tCurrent];
            }
            case T18_MARK_PARENT_75_OFF -> {
                s.ver[s.tParent]++;
                s.tpc = RotatorPC.T19_UNLOCK_LEFT_LEFT_60;
                desc = "parent(" + s.nodeStr(s.tParent) + ").lockedMarkStructureOff() -> ver=" + s.ver[s.tParent];
            }
            case T19_UNLOCK_LEFT_LEFT_60 -> {
                s.owner[s.tLeftLeft] = OWNER_NONE;
                s.tpc = RotatorPC.T20_UNLOCK_HEAVY_65;
                desc = "leftLeft(" + s.nodeStr(s.tLeftLeft) + ").unlockStructure()";
            }
            case T20_UNLOCK_HEAVY_65 -> {
                s.owner[s.tHeavy] = OWNER_NONE;
                s.tpc = RotatorPC.T21_UNLOCK_CURRENT_70;
                desc = "left(" + s.nodeStr(s.tHeavy) + ").unlockStructure()";
            }
            case T21_UNLOCK_CURRENT_70 -> {
                s.owner[s.tCurrent] = OWNER_NONE;
                s.tpc = RotatorPC.T22_UNLOCK_PARENT_75;
                desc = "current(" + s.nodeStr(s.tCurrent) + ").unlockStructure()";
            }
            case T22_UNLOCK_PARENT_75 -> {
                s.owner[s.tParent] = OWNER_NONE;
                s.tpc = RotatorPC.T23_DONE;
                if (s.trackGhost) {
                    s.rotationCompleted = true;
                }
                for (int i = 0; i < s.numNodes; i++) {
                    if (s.owner[i] == OWNER_ROTATOR) {
                        throw new IllegalStateException("Unreleased ROTATOR lock on node " + i);
                    }
                }
                desc = "parent(" + s.nodeStr(s.tParent) + ").unlockStructure() [ROTATION DONE]";
            }
            default -> throw new IllegalStateException("Unhandled RotatorPC: " + s.tpc);
        }
        return new StepRecord("ROTATOR", desc, s);
    }

    // -------------------------------------------------------------------------
    // INITIAL FIXTURES
    // -------------------------------------------------------------------------

    static State buildSuccessorScenario() {
        int[] keys = {Integer.MIN_VALUE, 50, 20, 80, 10, 65, 90, 60, 70, 95};
        State s = new State(keys.length, keys);
        for (int i = 1; i < keys.length; i++) s.logicallyPresent[i] = true;

        s.parent[SENTINEL] = SENTINEL;
        link(s, SENTINEL, NULL, 1, 5);
        link(s, 1, 2, 3, 4);
        link(s, 2, 4, NULL, 2);
        link(s, 3, 5, 6, 3);
        link(s, 4, NULL, NULL, 1);
        link(s, 5, 7, 8, 2);
        link(s, 6, NULL, 9, 2);
        link(s, 7, NULL, NULL, 1);
        link(s, 8, NULL, NULL, 1);
        link(s, 9, NULL, NULL, 1);

        s.rTargetKey = 60;
        s.wDeleteNode = 1;
        s.tpc = RotatorPC.T_DISABLED;
        s.trackGhost = false;
        validateInitialAvlFixture(s, true, 60);
        verifyStateIdentityContract(s);
        return s;
    }

    static State buildPredecessorScenario() {
        int[] keys = {Integer.MIN_VALUE, 50, 20, 80, 10, 35, 90, 5, 30, 40};
        State s = new State(keys.length, keys);
        for (int i = 1; i < keys.length; i++) s.logicallyPresent[i] = true;

        s.parent[SENTINEL] = SENTINEL;
        link(s, SENTINEL, NULL, 1, 5);
        link(s, 1, 2, 3, 4);
        link(s, 2, 4, 5, 3);
        link(s, 3, NULL, 6, 2);
        link(s, 4, 7, NULL, 2);
        link(s, 5, 8, 9, 2);
        link(s, 6, NULL, NULL, 1);
        link(s, 7, NULL, NULL, 1);
        link(s, 8, NULL, NULL, 1);
        link(s, 9, NULL, NULL, 1);

        s.rTargetKey = 40;
        s.wDeleteNode = 1;
        s.tpc = RotatorPC.T_DISABLED;
        s.trackGhost = false;
        validateInitialAvlFixture(s, false, 40);
        verifyStateIdentityContract(s);
        return s;
    }

    static State buildRotationSuccessorScenario(boolean enableGhostTracking) {
        int[] keysT0 = {
                Integer.MIN_VALUE,
                50, 20, 80, 10, 30, 75, 90,
                5, 25, 70, 78, 85, 95, 65
        };
        State t0 = new State(keysT0.length, keysT0);
        for (int i = 1; i < keysT0.length; i++) t0.logicallyPresent[i] = true;

        t0.parent[SENTINEL] = SENTINEL;
        link(t0, SENTINEL, NULL, 1, 6);
        link(t0, 1, 2, 3, 5);
        link(t0, 2, 4, 5, 3);
        link(t0, 3, 6, 7, 4);
        link(t0, 4, 8, NULL, 2);
        link(t0, 5, 9, NULL, 2);
        link(t0, 6, 10, 11, 3);
        link(t0, 7, 12, 13, 2);
        link(t0, 8, NULL, NULL, 1);
        link(t0, 9, NULL, NULL, 1);
        link(t0, 10, 14, NULL, 2);
        link(t0, 11, NULL, NULL, 1);
        link(t0, 12, NULL, NULL, 1);
        link(t0, 13, NULL, NULL, 1);
        link(t0, 14, NULL, NULL, 1);

        t0.wDeleteNode = 1;
        validateInitialAvlFixture(t0, true, 65);

        int[] keysT1 = {
                Integer.MIN_VALUE,
                50, 20, 80, 10, 30, 75, 90,
                5, 25, 70, 78, 85, 95, 65, 60
        };
        State t1 = new State(keysT1.length, keysT1);
        for (int i = 1; i < keysT1.length; i++) t1.logicallyPresent[i] = true;

        t1.parent[SENTINEL] = SENTINEL;
        link(t1, SENTINEL, NULL, 1, 6);
        link(t1, 1, 2, 3, 5);
        link(t1, 2, 4, 5, 3);
        link(t1, 3, 6, 7, 4);
        link(t1, 4, 8, NULL, 2);
        link(t1, 5, 9, NULL, 2);
        link(t1, 6, 10, 11, 3);
        link(t1, 7, 12, 13, 2);
        link(t1, 8, NULL, NULL, 1);
        link(t1, 9, NULL, NULL, 1);
        link(t1, 10, 14, NULL, 2);
        link(t1, 11, NULL, NULL, 1);
        link(t1, 12, NULL, NULL, 1);
        link(t1, 13, NULL, NULL, 1);
        link(t1, 14, 15, NULL, 2);
        link(t1, 15, NULL, NULL, 1);

        t1.rTargetKey = 60;
        t1.wDeleteNode = 1;

        t1.tpc = RotatorPC.T00_LOCK_PARENT_75;
        t1.tParent = 6;     // 75
        t1.tCurrent = 10;   // 70
        t1.tHeavy = 14;     // 65
        t1.tLeftLeft = 15;  // 60
        t1.trackGhost = enableGhostTracking;

        validateRightRotationPreconditions(t1);
        verifyStateIdentityContract(t1);
        return t1;
    }

    private static void link(State s, int node, int l, int r, int h) {
        s.left[node] = l;
        if (l != NULL) s.parent[l] = node;
        s.right[node] = r;
        if (r != NULL) s.parent[r] = node;
        s.height[node] = h;
    }

    // -------------------------------------------------------------------------
    // EXPLICIT-STATE EXPLORERS (UNRESTRICTED BFS & FOCUSED WITNESS SEARCH)
    // -------------------------------------------------------------------------

    static final class ExplorationResult {
        TerminationStatus status = TerminationStatus.EXHAUSTED_STATE_SPACE;
        boolean violationFound = false;
        boolean witnessFound = false;
        int visitedStates = 0;
        int transitionsExplored = 0;
        int rotationCompletedStates = 0;
        int recoveredAt65WithParent75Count = 0;
        State terminalState = null;
        List<StepRecord> trace = Collections.emptyList();
    }

    static ExplorationResult explore(State initial, boolean useM3, int maxStates) {
        ExplorationResult res = new ExplorationResult();
        Queue<State> queue = new ArrayDeque<>();
        Map<State, State> parentState = new HashMap<>();
        Map<State, StepRecord> incomingStep = new HashMap<>();

        queue.add(initial);
        parentState.put(initial, null);

        while (!queue.isEmpty()) {
            if (res.visitedStates >= maxStates) {
                res.status = TerminationStatus.STATE_LIMIT_REACHED;
                return res;
            }

            State cur = queue.poll();
            res.visitedStates++;

            if (cur.tpc == RotatorPC.T23_DONE) {
                res.rotationCompletedStates++;
            }

            if (cur.rpc == ReaderPC.R_RETURN_NOT_FOUND) {
                int targetNode = findNodeByKey(cur, cur.rTargetKey);
                if (targetNode != NULL && cur.logicallyPresent[targetNode]) {
                    res.violationFound = true;
                    res.status = TerminationStatus.VIOLATION_FOUND;
                    res.terminalState = cur;
                    res.trace = reconstructAndVerifyTrace(initial, cur, useM3, parentState, incomingStep);
                    return res;
                }
            }

            StepRecord rStep = stepReader(cur, useM3);
            if (rStep != null) {
                res.transitionsExplored++;
                if (cur.rpc == ReaderPC.RA6E_RECHECK_PAR_VER_AND_APPLY
                        && rStep.postState.rpc == ReaderPC.R10_LOOP_HEAD_CHECK_START
                        && rStep.postState.keys[rStep.postState.rCurrent] == 65
                        && rStep.postState.keys[rStep.postState.rExpParent] == 75) {
                    res.recoveredAt65WithParent75Count++;
                }
                if (!parentState.containsKey(rStep.postState)) {
                    parentState.put(rStep.postState, cur);
                    incomingStep.put(rStep.postState, rStep);
                    queue.add(rStep.postState);
                }
            }

            StepRecord wStep = stepWriter(cur);
            if (wStep != null) {
                res.transitionsExplored++;
                if (!parentState.containsKey(wStep.postState)) {
                    parentState.put(rStepOrWStepState(wStep), cur);
                    incomingStep.put(wStep.postState, wStep);
                    queue.add(wStep.postState);
                }
            }

            StepRecord tStep = stepRotator(cur);
            if (tStep != null) {
                res.transitionsExplored++;
                if (!parentState.containsKey(tStep.postState)) {
                    parentState.put(tStep.postState, cur);
                    incomingStep.put(tStep.postState, tStep);
                    queue.add(tStep.postState);
                }
            }
        }
        res.status = TerminationStatus.EXHAUSTED_STATE_SPACE;
        return res;
    }

    private static State rStepOrWStepState(StepRecord sr) {
        return sr.postState;
    }

    /**
     * Focused witness search for the complete ordered execution:
     * 1. Reader descends 50 -> 80 -> 75 -> 70 -> 65 and pauses at 65.
     * 2. ROTATOR completes rotateRight(75, 70, 65).
     * 3. Reader recovers at 65 with new parent 75.
     * 4. WRITER transplants successor 60 to replace 50.
     * 5. Reader reaches terminal empty edge.
     * 6. M3 rejects (certificateRejected) OR baseline accepts (negativeResultAccepted).
     * <p>
     * Uses a stage-ranked priority queue over the exact unmodified stepReader/stepWriter/stepRotator
     * transitions so the ordered witness is reached well within the state limit without restricting
     * the transition semantics.
     */
    static ExplorationResult exploreOrderedWitness(State initial, boolean useM3, int maxStates) {
        ExplorationResult res = new ExplorationResult();

        record QueuedState(State state, int priority, int seq) implements Comparable<QueuedState> {
            @Override
            public int compareTo(QueuedState o) {
                int cmp = Integer.compare(o.priority, this.priority); // higher stage priority first
                return (cmp == 0) ? Integer.compare(this.seq, o.seq) : cmp; // FIFO within same priority
            }
        }

        PriorityQueue<QueuedState> pq = new PriorityQueue<>();
        Map<State, State> parentState = new HashMap<>();
        Map<State, StepRecord> incomingStep = new HashMap<>();
        int seqGen = 0;

        pq.add(new QueuedState(initial, witnessPriority(initial), seqGen++));
        parentState.put(initial, null);

        while (!pq.isEmpty()) {
            if (res.visitedStates >= maxStates) {
                res.status = TerminationStatus.STATE_LIMIT_REACHED;
                return res;
            }

            State cur = pq.poll().state();
            res.visitedStates++;

            if (cur.tpc == RotatorPC.T23_DONE) {
                res.rotationCompletedStates++;
            }

            if (cur.rotationCompleted
                    && cur.recoveredAt65AfterRotation
                    && cur.successorTransplantedAfterRecovery
                    && cur.terminalReachedAfterTransplant
                    && (cur.certificateRejected || cur.negativeResultAccepted)) {
                res.witnessFound = true;
                res.violationFound = cur.negativeResultAccepted;
                res.status = TerminationStatus.WITNESS_FOUND;
                res.terminalState = cur;
                res.trace = reconstructAndVerifyTrace(initial, cur, useM3, parentState, incomingStep);
                return res;
            }

            StepRecord rStep = stepReader(cur, useM3);
            if (rStep != null) {
                res.transitionsExplored++;
                if (cur.rpc == ReaderPC.RA6E_RECHECK_PAR_VER_AND_APPLY
                        && rStep.postState.rpc == ReaderPC.R10_LOOP_HEAD_CHECK_START
                        && rStep.postState.keys[rStep.postState.rCurrent] == 65
                        && rStep.postState.keys[rStep.postState.rExpParent] == 75) {
                    res.recoveredAt65WithParent75Count++;
                }
                if (!parentState.containsKey(rStep.postState)) {
                    parentState.put(rStep.postState, cur);
                    incomingStep.put(rStep.postState, rStep);
                    pq.add(new QueuedState(rStep.postState, witnessPriority(rStep.postState), seqGen++));
                }
            }

            StepRecord wStep = stepWriter(cur);
            if (wStep != null) {
                res.transitionsExplored++;
                if (!parentState.containsKey(wStep.postState)) {
                    parentState.put(wStep.postState, cur);
                    incomingStep.put(wStep.postState, wStep);
                    pq.add(new QueuedState(wStep.postState, witnessPriority(wStep.postState), seqGen++));
                }
            }

            StepRecord tStep = stepRotator(cur);
            if (tStep != null) {
                res.transitionsExplored++;
                if (!parentState.containsKey(tStep.postState)) {
                    parentState.put(tStep.postState, cur);
                    incomingStep.put(tStep.postState, tStep);
                    pq.add(new QueuedState(tStep.postState, witnessPriority(tStep.postState), seqGen++));
                }
            }
        }
        res.status = TerminationStatus.EXHAUSTED_STATE_SPACE;
        return res;
    }

    private static int witnessPriority(State s) {
        int score = 0;
        if (s.certificateRejected || s.negativeResultAccepted) score += 100_000;
        if (s.terminalReachedAfterTransplant) score += 50_000;
        if (s.successorTransplantedAfterRecovery) {
            score += 20_000 + s.rpc.ordinal() * 10;
        } else if (s.recoveredAt65AfterRotation) {
            score += 10_000 + s.wpc.ordinal() * 100;
        } else if (s.rotationCompleted) {
            if (s.rCurrent != NULL && s.keys[s.rCurrent] == 65) {
                score += 5_000 + s.rpc.ordinal() * 10;
            }
        } else {
            // Guide Reader to 65 with expectedParent=70 before Rotator completes
            if (s.rCurrent != NULL && s.keys[s.rCurrent] == 65
                    && s.rExpParent != NULL && s.keys[s.rExpParent] == 70
                    && s.wpc == WriterPC.W00_LOCK_TARGET_PARENT) {
                score += 2_000 + s.tpc.ordinal() * 50;
            } else if (s.tpc == RotatorPC.T00_LOCK_PARENT_75 && s.wpc == WriterPC.W00_LOCK_TARGET_PARENT) {
                if (s.rCurrent != NULL) {
                    int k = s.keys[s.rCurrent];
                    if (k == 50) score += 100;
                    else if (k == 80) score += 200;
                    else if (k == 75) score += 300;
                    else if (k == 70) score += 400;
                }
            }
        }
        return score;
    }

    private static int findNodeByKey(State s, int key) {
        for (int i = 1; i < s.numNodes; i++) {
            if (s.keys[i] == key) return i;
        }
        return NULL;
    }

    private static List<StepRecord> reconstructAndVerifyTrace(
            State initial, State terminal, boolean useM3,
            Map<State, State> parentState, Map<State, StepRecord> incomingStep) {
        List<StepRecord> trace = new ArrayList<>();
        State cur = terminal;
        while (incomingStep.containsKey(cur)) {
            trace.add(incomingStep.get(cur));
            cur = parentState.get(cur);
        }
        if (!cur.equals(initial)) {
            throw new IllegalStateException("Trace reconstruction did not start at initial state");
        }
        Collections.reverse(trace);

        State replay = initial;
        for (int i = 0; i < trace.size(); i++) {
            StepRecord sr = trace.get(i);
            StepRecord actual = switch (sr.actor) {
                case "READER" -> stepReader(replay, useM3);
                case "WRITER" -> stepWriter(replay);
                case "ROTATOR" -> stepRotator(replay);
                default -> throw new IllegalStateException("Unknown actor: " + sr.actor);
            };
            if (actual == null || !actual.postState.equals(sr.postState)) {
                throw new IllegalStateException("Trace verification failed at step " + (i + 1));
            }
            replay = actual.postState;
        }
        if (!replay.equals(terminal)) {
            throw new IllegalStateException("Replayed trace did not reach terminal state");
        }
        return trace;
    }

    private static void printReport(String title, ExplorationResult res, boolean showRotationStats, boolean showWitnessDetails) {
        System.out.println("================================================================");
        System.out.println(title);
        System.out.println("Visited states      : " + res.visitedStates);
        System.out.println("Transitions explored: " + res.transitionsExplored);
        System.out.println("Termination status  : " + res.status);
        System.out.println("Violation found     : " + res.violationFound);
        if (showRotationStats) {
            System.out.println("Rotation completed (states): " + res.rotationCompletedStates);
            System.out.println("Recovered at 65 (parent=75): " + res.recoveredAt65WithParent75Count);
        }
        if (showWitnessDetails && res.terminalState != null) {
            State ts = res.terminalState;
            System.out.println("--- ORDERED WITNESS GHOST STATE ---");
            System.out.println("  rotationCompleted                 : " + ts.rotationCompleted);
            System.out.println("  recoveredAt65AfterRotation        : " + ts.recoveredAt65AfterRotation);
            System.out.println("  successorTransplantedAfterRecovery: " + ts.successorTransplantedAfterRecovery);
            System.out.println("  terminalReachedAfterTransplant    : " + ts.terminalReachedAfterTransplant);
            System.out.println("  certificateRejected               : " + ts.certificateRejected);
            System.out.println("  negativeResultAccepted            : " + ts.negativeResultAccepted);
            System.out.println("--- TERMINAL BOUNDARY DIAGNOSTICS ---");
            System.out.println("  Terminal node        : " + ts.nodeStr(ts.witnessTermNode) + " (ver=" + ts.witnessTermNodeVer + ")");
            System.out.println("  Historical A_R       : " + ts.nodeStr(ts.witnessAR)
                    + " (captured ver=" + ts.witnessCapturedVerAR + ", actual ver=" + ts.witnessActualVerAR + ")");
            System.out.println("  Historical A_L       : " + ts.nodeStr(ts.witnessAL)
                    + " (captured ver=" + ts.witnessCapturedVerAL + ", actual ver=" + ts.witnessActualVerAL + ")");
            System.out.println("  M3 Terminal Decision : "
                    + (ts.certificateRejected ? "REJECTED NOT_FOUND (root restart)" : "ACCEPTED NOT_FOUND (FALSE NEGATIVE)"));
        }
        if (res.violationFound || res.witnessFound) {
            System.out.println("--- VERIFIED EXECUTION TRACE (" + res.trace.size() + " steps) ---");
            int stepNum = 1;
            for (StepRecord sr : res.trace) {
                System.out.printf("  %03d. [%-7s] %s%n", stepNum++, sr.actor, sr.description);
            }
        }
        System.out.println("================================================================\n");
    }

    public static void main(String[] args) {
        int maxStates = DEFAULT_MAX_STATES;
        if (args.length > 0) {
            maxStates = Integer.parseInt(args[0]);
        }

        // 1. Original 4 Experiments (unchanged: 9228, 9259, 28135, 29502)
        ExplorationResult baseSuccess = explore(buildSuccessorScenario(), false, maxStates);
        printReport("EXPERIMENT 1A: BASELINE SUCCESSOR TRANSPLANT (M3 = false)", baseSuccess, false, false);
        if (!baseSuccess.violationFound) {
            throw new IllegalStateException("Baseline successor regression was NOT reproduced!");
        }

        ExplorationResult basePred = explore(buildPredecessorScenario(), false, maxStates);
        printReport("EXPERIMENT 1B: BASELINE PREDECESSOR TRANSPLANT (M3 = false)", basePred, false, false);
        if (!basePred.violationFound) {
            throw new IllegalStateException("Baseline predecessor regression was NOT reproduced!");
        }

        ExplorationResult m3Success = explore(buildSuccessorScenario(), true, maxStates);
        printReport("EXPERIMENT 2A: M3 SUCCESSOR TRANSPLANT (M3 = true)", m3Success, false, false);

        ExplorationResult m3Pred = explore(buildPredecessorScenario(), true, maxStates);
        printReport("EXPERIMENT 2B: M3 PREDECESSOR TRANSPLANT (M3 = true)", m3Pred, false, false);

        // 2. Unrestricted Rotation + Transplant Exploration
        ExplorationResult rotBase = explore(buildRotationSuccessorScenario(false), false, maxStates);
        printReport("EXPERIMENT 3A: UNRESTRICTED ROTATION + SUCCESSOR TRANSPLANT (M3 = false)", rotBase, true, false);

        ExplorationResult rotM3 = explore(buildRotationSuccessorScenario(false), true, maxStates);
        printReport("EXPERIMENT 3B: UNRESTRICTED ROTATION + SUCCESSOR TRANSPLANT (M3 = true)", rotM3, true, false);

        // 3. Focused Ordered Witness Search (Descent -> Rotation -> Recovery@65 -> Transplant -> Terminal)
        ExplorationResult witBase = exploreOrderedWitness(buildRotationSuccessorScenario(true), false, maxStates);
        printReport("EXPERIMENT 4A: FOCUSED ORDERED WITNESS (M3 = false)", witBase, true, true);

        ExplorationResult witM3 = exploreOrderedWitness(buildRotationSuccessorScenario(true), true, maxStates);
        printReport("EXPERIMENT 4B: FOCUSED ORDERED WITNESS (M3 = true)", witM3, true, true);
    }
}