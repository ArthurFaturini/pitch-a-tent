package com.pitchatent.tent;

import org.junit.jupiter.api.Test;

import java.util.concurrent.atomic.AtomicBoolean;

import static org.junit.jupiter.api.Assertions.*;

class HammeringRulesTest {

    @Test
    void hitRangeNormalizesSwappedAndOutOfBoundsValues() {
        // Swapped min > max is safely inverted
        HammeringRules.HitRange swapped = HammeringRules.HitRange.of(4, 2);
        assertEquals(2, swapped.min());
        assertEquals(4, swapped.max());
        assertEquals(2, swapped.roll(bound -> 0));
        assertEquals(4, swapped.roll(bound -> bound - 1));

        // Equal min == max never invokes RNG
        AtomicBoolean rngCalled = new AtomicBoolean(false);
        HammeringRules.HitRange fixed = HammeringRules.HitRange.of(3, 3);
        assertEquals(3, fixed.roll(bound -> {
            rngCalled.set(true);
            return 0;
        }));
        assertFalse(rngCalled.get());

        // Out-of-bounds values clamp cleanly to [1, 10]
        HammeringRules.HitRange clamped = HammeringRules.HitRange.of(-5, 99);
        assertEquals(HammeringRules.MIN_ALLOWED_HITS, clamped.min());
        assertEquals(HammeringRules.MAX_ALLOWED_HITS, clamped.max());
    }

    @Test
    void effectiveTargetHitsReturnsOneWhenProgressiveHammeringDisabled() {
        AtomicBoolean rngCalled = new AtomicBoolean(false);
        int target = HammeringRules.resolveEffectiveTargetHits(false, 4, 2, bound -> {
            rngCalled.set(true);
            return 0;
        });
        assertEquals(1, target);
        assertFalse(rngCalled.get());

        // Enabled returns normalized range roll
        int softMax = HammeringRules.resolveEffectiveTargetHits(true, 1, 3, bound -> bound - 1);
        int hardSwappedMin = HammeringRules.resolveEffectiveTargetHits(true, 4, 2, bound -> 0);
        assertEquals(3, softMax);
        assertEquals(2, hardSwappedMin);
    }

    @Test
    void singleHitDriveHandlesZeroOneAndFirstHitOnlySemantics() {
        // Disabled progressive hammering -> never reports instant-skip (already 1-hit)
        assertFalse(HammeringRules.rollSingleHitDrive(false, 1.0D, 1, 4, () -> 0.0D));

        // Zero / negative / NaN probability -> never triggers
        assertFalse(HammeringRules.rollSingleHitDrive(true, 0.0D, 1, 4, () -> 0.0D));
        assertFalse(HammeringRules.rollSingleHitDrive(true, -0.5D, 1, 4, () -> 0.0D));
        assertFalse(HammeringRules.rollSingleHitDrive(true, Double.NaN, 1, 4, () -> 0.0D));

        // 1.0 (Diamond) always drives immediately even on already-started stakes/poles
        assertTrue(HammeringRules.rollSingleHitDrive(true, 1.0D, 1, 4, () -> 0.99D));
        assertTrue(HammeringRules.rollSingleHitDrive(true, 1.0D, 2, 4, () -> 0.99D));
        assertTrue(HammeringRules.rollSingleHitDrive(true, 1.5D, 3, 4, () -> 0.99D));

        // Already reached target -> false (normal completion, not an instant-skip)
        assertFalse(HammeringRules.rollSingleHitDrive(true, 1.0D, 4, 4, () -> 0.0D));

        // Fractional probability rolls ONLY on first hit (nextHits == 1)
        assertTrue(HammeringRules.rollSingleHitDrive(true, 0.5D, 1, 4, () -> 0.49D));
        assertFalse(HammeringRules.rollSingleHitDrive(true, 0.5D, 1, 4, () -> 0.50D));

        AtomicBoolean secondHitRngCalled = new AtomicBoolean(false);
        assertFalse(HammeringRules.rollSingleHitDrive(true, 0.5D, 2, 4, () -> {
            secondHitRngCalled.set(true);
            return 0.0D;
        }));
        assertFalse(secondHitRngCalled.get());
    }

    @Test
    void durabilityConsumptionRespectsConfigAndCreativeMode() {
        assertTrue(HammeringRules.shouldConsumeDurability(true, false));
        assertFalse(HammeringRules.shouldConsumeDurability(true, true));
        assertFalse(HammeringRules.shouldConsumeDurability(false, false));
        assertFalse(HammeringRules.shouldConsumeDurability(false, true));
    }

    @Test
    void ropeStretchDistanceClampsWithinSafeBounds() {
        assertEquals(HammeringRules.MIN_ROPE_STRETCH_DISTANCE, HammeringRules.clampRopeStretchDistance(2.0D));
        assertEquals(HammeringRules.MAX_ROPE_STRETCH_DISTANCE, HammeringRules.clampRopeStretchDistance(100.0D));
        assertEquals(HammeringRules.DEFAULT_ROPE_STRETCH_DISTANCE, HammeringRules.clampRopeStretchDistance(Double.NaN));
        assertEquals(18.5D, HammeringRules.clampRopeStretchDistance(18.5D));
    }
}
