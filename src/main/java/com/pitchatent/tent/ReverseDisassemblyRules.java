package com.pitchatent.tent;

import org.jetbrains.annotations.Nullable;

/**
 * Pure, registry-independent state machine for step-by-step REVERSE tent disassembly.
 * Resolves exact physical removal order (Groundsheet -> Hanging Lantern -> 4 Corner Tensions
 * -> Canvas Tarp -> 5 Ropes -> 2 Poles -> 4 Stakes) and selective hammer durability rules.
 */
public final class ReverseDisassemblyRules {
    public enum DisassemblyMode {
        /** Shift + Right-Click packs the entire tent immediately (v1.0/v1.1 default). */
        INSTANT,
        /** Shift + Right-Click disassembles step by step in reverse physical order. */
        REVERSE
    }

    public enum TargetKind {
        CANVAS,
        CORNER,
        POLE
    }

    public enum ActionType {
        REMOVE_GROUNDSHEET,
        REMOVE_LANTERN,
        UNTENSION_CORNER,
        REMOVE_TARP,
        UNTIE_ROPE,
        PULL_POLE,
        PULL_STAKE,
        BLOCKED
    }

    public enum BlockReason {
        NONE,
        UNTENSION_CORNERS_FIRST,
        UNTIE_ROPES_FIRST,
        REMOVE_POLES_FIRST,
        NO_PHYSICAL_PART
    }

    public record TentSnapshot(
            boolean hasGroundsheet,
            boolean hasLantern,
            boolean hasTarp,
            int tightCornersMask,
            byte ropesMask,
            int physicalPolesMask,
            int hammeredPolesMask,
            int physicalStakesMask,
            int hammeredStakesMask
    ) {
        public int countTightCorners() {
            return Integer.bitCount(this.tightCornersMask & 0x0F);
        }

        public int countRopes() {
            return Integer.bitCount(this.ropesMask & 0xFF);
        }

        public int countPhysicalPoles() {
            return Integer.bitCount(this.physicalPolesMask & 0x03);
        }

        public int countHammeredPoles() {
            return Integer.bitCount(this.hammeredPolesMask & 0x03);
        }

        public int countPhysicalStakes() {
            return Integer.bitCount(this.physicalStakesMask & 0x0F);
        }

        public boolean isEmpty() {
            return !this.hasGroundsheet
                    && !this.hasTarp
                    && (this.ropesMask & 0xFF) == 0
                    && (this.physicalPolesMask & 0x03) == 0
                    && (this.physicalStakesMask & 0x0F) == 0;
        }
    }

    public record ReverseStep(
            ActionType action,
            int targetIndex,
            @Nullable TentRopeEdge ropeEdge,
            boolean consumesHammerDurability,
            BlockReason blockReason
    ) {
        public static ReverseStep simple(ActionType action) {
            return new ReverseStep(action, -1, null, false, BlockReason.NONE);
        }

        public static ReverseStep indexed(ActionType action, int index, boolean consumesDurability) {
            return new ReverseStep(action, index, null, consumesDurability, BlockReason.NONE);
        }

        public static ReverseStep untie(TentRopeEdge edge) {
            return new ReverseStep(ActionType.UNTIE_ROPE, -1, edge, false, BlockReason.NONE);
        }

        public static ReverseStep blocked(BlockReason reason) {
            return new ReverseStep(ActionType.BLOCKED, -1, null, false, reason);
        }
    }

    private ReverseDisassemblyRules() {
    }

    /**
     * Resolves the exact reverse disassembly action (or out-of-order block reason) for a click
     * on the given tent part.
     */
    public static ReverseStep resolveStep(TentSnapshot snapshot, TargetKind targetKind, int targetIndex) {
        // 1. Interior Groundsheet always comes up first
        if (snapshot.hasGroundsheet()) {
            return ReverseStep.simple(ActionType.REMOVE_GROUNDSHEET);
        }

        // 2. Canvas tarp phase: untension all 4 corners -> remove hanging lantern -> fold tarp
        if (snapshot.hasTarp()) {
            if (targetKind == TargetKind.CORNER) {
                int bit = 1 << targetIndex;
                if ((snapshot.tightCornersMask() & bit) != 0) {
                    return ReverseStep.indexed(ActionType.UNTENSION_CORNER, targetIndex, false);
                }
                if ((snapshot.tightCornersMask() & 0x0F) != 0) {
                    return ReverseStep.blocked(BlockReason.UNTENSION_CORNERS_FIRST);
                }
                return snapshot.hasLantern()
                        ? ReverseStep.simple(ActionType.REMOVE_LANTERN)
                        : ReverseStep.simple(ActionType.REMOVE_TARP);
            }
            if (snapshot.hasLantern()) {
                return ReverseStep.simple(ActionType.REMOVE_LANTERN);
            }
            if ((snapshot.tightCornersMask() & 0x0F) != 0) {
                return ReverseStep.blocked(BlockReason.UNTENSION_CORNERS_FIRST);
            }
            return ReverseStep.simple(ActionType.REMOVE_TARP);
        }

        // 3. Ropes phase (4 corner guy-lines + 1 ridgeline)
        int ropes = snapshot.ropesMask() & 0xFF;
        if (ropes != 0) {
            if (targetKind == TargetKind.CORNER) {
                TentRopeEdge cornerEdge = cornerGuyEdge(targetIndex);
                if (cornerEdge != null && (ropes & cornerEdge.getBitMask()) != 0) {
                    return ReverseStep.untie(cornerEdge);
                }
                return ReverseStep.blocked(BlockReason.UNTIE_ROPES_FIRST);
            }
            if (targetKind == TargetKind.POLE) {
                if ((ropes & TentRopeEdge.RIDGELINE.getBitMask()) != 0) {
                    return ReverseStep.untie(TentRopeEdge.RIDGELINE);
                }
                TentRopeEdge attached = firstGuyEdgeForPole(targetIndex, ropes);
                if (attached != null) {
                    return ReverseStep.untie(attached);
                }
                return ReverseStep.blocked(BlockReason.UNTIE_ROPES_FIRST);
            }
            return ReverseStep.blocked(BlockReason.UNTIE_ROPES_FIRST);
        }

        // 4. Poles phase (must pull poles before stakes; durability only when pulling HAMMERED poles)
        int poles = snapshot.physicalPolesMask() & 0x03;
        if (poles != 0) {
            if (targetKind == TargetKind.POLE) {
                int bit = 1 << targetIndex;
                if ((poles & bit) != 0) {
                    boolean hammered = (snapshot.hammeredPolesMask() & bit) != 0;
                    return ReverseStep.indexed(ActionType.PULL_POLE, targetIndex, hammered);
                }
                return ReverseStep.blocked(BlockReason.NO_PHYSICAL_PART);
            }
            if (targetKind == TargetKind.CORNER) {
                return ReverseStep.blocked(BlockReason.REMOVE_POLES_FIRST);
            }
            return ReverseStep.blocked(BlockReason.REMOVE_POLES_FIRST);
        }

        // 5. Stakes phase (pull remaining stakes; durability only when pulling HAMMERED stakes)
        int stakes = snapshot.physicalStakesMask() & 0x0F;
        if (stakes != 0) {
            if (targetKind == TargetKind.CORNER) {
                int bit = 1 << targetIndex;
                if ((stakes & bit) != 0) {
                    boolean hammered = (snapshot.hammeredStakesMask() & bit) != 0;
                    return ReverseStep.indexed(ActionType.PULL_STAKE, targetIndex, hammered);
                }
                return ReverseStep.blocked(BlockReason.NO_PHYSICAL_PART);
            }
            return ReverseStep.blocked(BlockReason.NO_PHYSICAL_PART);
        }

        return ReverseStep.blocked(BlockReason.NO_PHYSICAL_PART);
    }

    /**
     * Resolves the canonical {@link TentStage} corresponding to the physical state
     * captured in {@code snapshot} after any reverse disassembly step.
     */
    public static TentStage resolveStageForSnapshot(TentSnapshot snapshot) {
        if (snapshot.hasTarp()) {
            return snapshot.countTightCorners() == 4 ? TentStage.COMPLETE : TentStage.TARP_TENSION;
        }
        if (snapshot.countRopes() >= TentRopeEdge.TOTAL_EDGES && snapshot.countHammeredPoles() == 2) {
            return TentStage.TARP_DRAPE;
        }
        if (snapshot.countHammeredPoles() == 2) {
            return TentStage.ROPES;
        }
        if (snapshot.countPhysicalPoles() > 0) {
            return TentStage.POLES;
        }
        return TentStage.STAKES;
    }

    @Nullable
    public static TentRopeEdge cornerGuyEdge(int cornerIndex) {
        return switch (cornerIndex) {
            case 0 -> TentRopeEdge.GUY_FL;
            case 1 -> TentRopeEdge.GUY_FR;
            case 2 -> TentRopeEdge.GUY_BL;
            case 3 -> TentRopeEdge.GUY_BR;
            default -> null;
        };
    }

    @Nullable
    private static TentRopeEdge firstGuyEdgeForPole(int poleIndex, int ropesMask) {
        if (poleIndex == 0) {
            if ((ropesMask & TentRopeEdge.GUY_FL.getBitMask()) != 0) {
                return TentRopeEdge.GUY_FL;
            }
            if ((ropesMask & TentRopeEdge.GUY_FR.getBitMask()) != 0) {
                return TentRopeEdge.GUY_FR;
            }
        } else if (poleIndex == 1) {
            if ((ropesMask & TentRopeEdge.GUY_BL.getBitMask()) != 0) {
                return TentRopeEdge.GUY_BL;
            }
            if ((ropesMask & TentRopeEdge.GUY_BR.getBitMask()) != 0) {
                return TentRopeEdge.GUY_BR;
            }
        }
        return null;
    }
}
