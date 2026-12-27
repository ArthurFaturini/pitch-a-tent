package com.pitchatent.sleepingbag;

import net.minecraft.core.Direction;

/**
 * Pure-Java rules and config bounds for Pitch A Tent sleeping bags:
 * placement modes, unroll spatial validation, sneak roll/pickup resolution,
 * and bed-orientation math (100% JUnit 5 testable).
 */
public final class SleepingBagRules {
    public enum PlacementMode {
        /** Place rolled 1x1 first, Right-Click to unroll to 2x1, Shift+RMB to roll up then pick up. */
        TACTILE,
        /** Place unrolled 2x1 immediately if valid; Shift+RMB picks up directly. */
        INSTANT
    }

    public enum RespawnMode {
        /** Sets the sleeping bag as a temporary respawn while placed; restores the previous primary bed if removed. */
        TEMPORARY_FALLBACK,
        /** Never modifies the player's respawn point. */
        NEVER_OVERRIDE
    }

    public enum PlacementValidation {
        VALID,
        HEAD_OBSTRUCTED,
        HEAD_NO_SUPPORT,
        FOOT_OBSTRUCTED,
        FOOT_NO_SUPPORT
    }

    public enum SneakPickupAction {
        /** Fold an unrolled 2x1 bag back into its compact 1x1 ROLLED state. */
        ROLL_UP,
        /** Remove the sleeping bag block and return the exact ItemStack to the player. */
        PICK_UP,
        /** Do nothing (occupied or non-empty main hand). */
        NONE
    }

    public static final PlacementMode DEFAULT_PLACEMENT_MODE = PlacementMode.TACTILE;
    public static final RespawnMode DEFAULT_RESPAWN_MODE = RespawnMode.TEMPORARY_FALLBACK;

    public static final boolean DEFAULT_REST_REGEN_ENABLED = true;
    public static final int MIN_REST_REGEN_INTERVAL_TICKS = 20;
    public static final int DEFAULT_REST_REGEN_INTERVAL_TICKS = 80;
    public static final int MAX_REST_REGEN_INTERVAL_TICKS = 1200;

    public static final int MIN_REST_REGEN_FOOD_LEVEL = 0;
    public static final int DEFAULT_REST_REGEN_FOOD_LEVEL = 8;
    public static final int MAX_REST_REGEN_FOOD_LEVEL = 20;

    public static final float REST_REGEN_HEAL_AMOUNT = 1.0F;
    public static final float REST_REGEN_EXHAUSTION_COST = 0.5F;

    public static final double MIN_INSULATED_COLD_BONUS = 0.0D;
    public static final double DEFAULT_INSULATED_COLD_BONUS = 0.45D;
    public static final double MAX_INSULATED_COLD_BONUS = 2.0D;

    /**
     * Outdoor cold-insulation multiplier applied to an Insulated Sleeping Bag when used
     * outside a complete tent (default 0.45 * 0.78 ≈ 0.351: helpful standalone relief,
     * meaningfully weaker than combining it with a pitched tent).
     */
    public static final double OUTDOOR_INSULATED_COLD_RATIO = 0.78D;

    public static final double MIN_THIRD_PARTY_TENT_SYNERGY = 0.0D;
    public static final double DEFAULT_THIRD_PARTY_TENT_SYNERGY = 0.20D;
    public static final double MAX_THIRD_PARTY_TENT_SYNERGY = 1.0D;

    /** Maximum squared horizontal/total drift from headPos center before Rest Mode exits safely. */
    public static final double MAX_REST_DRIFT_DISTANCE_SQ = 0.75D * 0.75D;

    private SleepingBagRules() {
    }

    public static int clampRestRegenInterval(int ticks) {
        return Math.max(MIN_REST_REGEN_INTERVAL_TICKS, Math.min(MAX_REST_REGEN_INTERVAL_TICKS, ticks));
    }

    public static int clampRestRegenMinFood(int foodLevel) {
        return Math.max(MIN_REST_REGEN_FOOD_LEVEL, Math.min(MAX_REST_REGEN_FOOD_LEVEL, foodLevel));
    }

    public static double clampInsulatedColdBonus(double bonus) {
        if (!Double.isFinite(bonus)) {
            return DEFAULT_INSULATED_COLD_BONUS;
        }
        return Math.max(MIN_INSULATED_COLD_BONUS, Math.min(MAX_INSULATED_COLD_BONUS, bonus));
    }

    public static double clampThirdPartyTentSynergy(double bonus) {
        if (!Double.isFinite(bonus)) {
            return DEFAULT_THIRD_PARTY_TENT_SYNERGY;
        }
        return Math.max(MIN_THIRD_PARTY_TENT_SYNERGY, Math.min(MAX_THIRD_PARTY_TENT_SYNERGY, bonus));
    }

    /**
     * Validates whether a rolled sleeping bag can unroll its FOOT half into the target cell.
     */
    public static PlacementValidation validateUnroll(
            boolean footReplaceable,
            boolean footFluidFree,
            boolean footSupportSturdy
    ) {
        if (!footReplaceable || !footFluidFree) {
            return PlacementValidation.FOOT_OBSTRUCTED;
        }
        if (!footSupportSturdy) {
            return PlacementValidation.FOOT_NO_SUPPORT;
        }
        return PlacementValidation.VALID;
    }

    /**
     * Validates whether a single-block rolled placement is allowed on the target cell.
     */
    public static PlacementValidation validateRolledPlacement(
            boolean headReplaceable,
            boolean headFluidFree,
            boolean headSupportSturdy
    ) {
        if (!headReplaceable || !headFluidFree) {
            return PlacementValidation.HEAD_OBSTRUCTED;
        }
        if (!headSupportSturdy) {
            return PlacementValidation.HEAD_NO_SUPPORT;
        }
        return PlacementValidation.VALID;
    }

    /**
     * Validates whether an INSTANT 2x1 placement is allowed on HEAD and FOOT cells.
     */
    public static PlacementValidation validateInstantPlacement(
            boolean headReplaceable,
            boolean headFluidFree,
            boolean headSupportSturdy,
            boolean footReplaceable,
            boolean footFluidFree,
            boolean footSupportSturdy
    ) {
        PlacementValidation headCheck = validateRolledPlacement(headReplaceable, headFluidFree, headSupportSturdy);
        if (headCheck != PlacementValidation.VALID) {
            return headCheck;
        }
        return validateUnroll(footReplaceable, footFluidFree, footSupportSturdy);
    }

    /**
     * Resolves empty-hand Shift + Right-Click behavior on a sleeping bag block.
     */
    public static SneakPickupAction resolveSneakAction(
            PlacementMode mode,
            SleepingBagPart part,
            boolean emptyMainHand,
            boolean occupied
    ) {
        if (mode == null || part == null || !emptyMainHand || occupied) {
            return SneakPickupAction.NONE;
        }
        if (part == SleepingBagPart.ROLLED) {
            return SneakPickupAction.PICK_UP;
        }
        return mode == PlacementMode.TACTILE
                ? SneakPickupAction.ROLL_UP
                : SneakPickupAction.PICK_UP;
    }

    /**
     * Given the horizontal direction the player is looking when unrolling from HEAD toward FOOT,
     * returns the block's canonical bed FACING (pointing from FOOT toward HEAD, matching vanilla BedBlock).
     */
    public static Direction computeBedFacingForUnroll(Direction unrollDirection) {
        Direction sanitized = (unrollDirection != null && unrollDirection.getAxis().isHorizontal())
                ? unrollDirection
                : Direction.NORTH;
        return sanitized.getOpposite();
    }

    /**
     * Returns the direction from HEAD toward FOOT for a given canonical bed FACING.
     */
    public static Direction computeFootDirection(Direction bedFacing) {
        Direction sanitized = (bedFacing != null && bedFacing.getAxis().isHorizontal())
                ? bedFacing
                : Direction.NORTH;
        return sanitized.getOpposite();
    }

    /**
     * Matches vanilla {@code LivingEntityRenderer.sleepDirectionToRotation(Direction)} so a player
     * in forced {@code Pose.SLEEPING} (Rest Mode) aligns identically with vanilla bed orientation.
     */
    public static float sleepDirectionToBodyYaw(Direction bedFacing) {
        if (bedFacing == null) {
            return 0.0F;
        }
        return switch (bedFacing) {
            case SOUTH -> 90.0F;
            case WEST -> 0.0F;
            case NORTH -> 270.0F;
            case EAST -> 180.0F;
            default -> 0.0F;
        };
    }

    /**
     * Checks whether a resting player has been displaced too far from their sleeping bag HEAD anchor.
     */
    public static boolean isDisplacedFromAnchor(
            double playerX,
            double playerY,
            double playerZ,
            double anchorX,
            double anchorY,
            double anchorZ
    ) {
        if (!Double.isFinite(playerX) || !Double.isFinite(playerY) || !Double.isFinite(playerZ)) {
            return true;
        }
        double dx = playerX - anchorX;
        double dy = playerY - anchorY;
        double dz = playerZ - anchorZ;
        return (dx * dx + dy * dy + dz * dz) > MAX_REST_DRIFT_DISTANCE_SQ;
    }
}
