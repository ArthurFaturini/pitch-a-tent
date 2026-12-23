package com.pitchatent.tent;

import java.util.function.DoubleSupplier;
import java.util.function.IntUnaryOperator;

/**
 * Pure, registry-independent gameplay helpers for progressive hammering, hammer durability,
 * single-hit drive probability, and rope stretch limits.
 * Decoupled from Minecraft/Forge runtime types so every edge case is unit-tested in JUnit 5.
 */
public final class HammeringRules {
    public static final int MIN_ALLOWED_HITS = 1;
    public static final int MAX_ALLOWED_HITS = 10;

    public static final double MIN_ROPE_STRETCH_DISTANCE = 6.0D;
    public static final double DEFAULT_ROPE_STRETCH_DISTANCE = 12.0D;
    public static final double MAX_ROPE_STRETCH_DISTANCE = 32.0D;

    private HammeringRules() {
    }

    /**
     * Normalized inclusive [min, max] hit count range.
     * Clamps bounds to >= 1 and safely swaps if a user misconfigures min > max in TOML.
     */
    public record HitRange(int min, int max) {
        public static HitRange of(int rawMin, int rawMax) {
            int a = Math.max(MIN_ALLOWED_HITS, Math.min(MAX_ALLOWED_HITS, rawMin));
            int b = Math.max(MIN_ALLOWED_HITS, Math.min(MAX_ALLOWED_HITS, rawMax));
            return a <= b ? new HitRange(a, b) : new HitRange(b, a);
        }

        public int roll(IntUnaryOperator nextIntBound) {
            if (this.min == this.max) {
                return this.min;
            }
            return this.min + nextIntBound.applyAsInt(this.max - this.min + 1);
        }
    }

    /**
     * Computes effective target hits for a stake or pole.
     * When progressive hammering is disabled, always returns 1 (v1.0 single-hit behavior).
     */
    public static int resolveEffectiveTargetHits(
            boolean progressiveHammering,
            int rawMinHits,
            int rawMaxHits,
            IntUnaryOperator nextIntBound
    ) {
        if (!progressiveHammering) {
            return 1;
        }
        return HitRange.of(rawMinHits, rawMaxHits).roll(nextIntBound);
    }

    /**
     * Evaluates whether a hammer strike triggers an instant drive:
     * - Returns false when progressive hammering is disabled or the hit already reaches target.
     * - Chance >= 1.0 always drives immediately (e.g. Diamond hammer even on partially driven stakes).
     * - Chance <= 0.0 never triggers an instant skip.
     * - Fractional chances (0.0 < chance < 1.0) roll exclusively on the first hit (nextHits == 1).
     */
    public static boolean rollSingleHitDrive(
            boolean progressiveHammering,
            double rawChance,
            int nextHits,
            int target,
            DoubleSupplier nextDouble
    ) {
        if (!progressiveHammering || nextHits >= target) {
            return false;
        }
        double chance = clampProbability(rawChance);
        if (chance >= 1.0D) {
            return true;
        }
        if (chance <= 0.0D) {
            return false;
        }
        return nextHits == 1 && nextDouble.getAsDouble() < chance;
    }

    public static double clampProbability(double rawChance) {
        if (Double.isNaN(rawChance) || rawChance <= 0.0D) {
            return 0.0D;
        }
        return Math.min(1.0D, rawChance);
    }

    public static boolean shouldConsumeDurability(boolean consumeHammerDurability, boolean isCreative) {
        return consumeHammerDurability && !isCreative;
    }

    public static double clampRopeStretchDistance(double rawDistance) {
        if (Double.isNaN(rawDistance)) {
            return DEFAULT_ROPE_STRETCH_DISTANCE;
        }
        return Math.max(MIN_ROPE_STRETCH_DISTANCE, Math.min(MAX_ROPE_STRETCH_DISTANCE, rawDistance));
    }
}
