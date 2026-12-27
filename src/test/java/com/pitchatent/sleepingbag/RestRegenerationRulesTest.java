package com.pitchatent.sleepingbag;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class RestRegenerationRulesTest {
    @Test
    void eligibilityEnforcesToggleTentSafetyHealthAndFood() {
        RestRegenerationRules.RegenConfig config = RestRegenerationRules.RegenConfig.DEFAULT;
        assertEquals(8, config.minFoodLevel(), "Default rest regeneration food threshold should be 8 (4 drumsticks)");

        assertTrue(RestRegenerationRules.isEligible(
                new RestRegenerationRules.RegenState(true, 16.0F, 20.0F, 8, false), config
        ));
        assertFalse(RestRegenerationRules.isEligible(
                new RestRegenerationRules.RegenState(true, 16.0F, 20.0F, 8, false),
                new RestRegenerationRules.RegenConfig(false, 80, 8, 1.0F, 0.5F)
        ), "Disabled config must block regeneration");
        assertFalse(RestRegenerationRules.isEligible(
                new RestRegenerationRules.RegenState(false, 16.0F, 20.0F, 20, false), config
        ), "Outdoors resting must not grant tent regeneration");
        assertFalse(RestRegenerationRules.isEligible(
                new RestRegenerationRules.RegenState(true, 20.0F, 20.0F, 20, false), config
        ), "Full health must not trigger healing or food exhaustion");
        assertFalse(RestRegenerationRules.isEligible(
                new RestRegenerationRules.RegenState(true, 16.0F, 20.0F, 7, false), config
        ), "Food below minFoodLevel must block regeneration");
        assertFalse(RestRegenerationRules.isEligible(
                new RestRegenerationRules.RegenState(true, 16.0F, 20.0F, 20, true), config
        ), "Nearby hostile monsters must block regeneration");
    }

    @Test
    void accumulatorHealsAtExactIntervalAndResetsWhenInterrupted() {
        RestRegenerationRules.RegenConfig config = new RestRegenerationRules.RegenConfig(true, 40, 14, 1.0F, 0.5F);
        RestRegenerationRules.RegenState injured = new RestRegenerationRules.RegenState(true, 12.0F, 20.0F, 18, false);
        RestRegenerationRules.RegenState unsafe = new RestRegenerationRules.RegenState(true, 12.0F, 20.0F, 18, true);

        int acc = 0;
        for (int tick = 1; tick < 40; tick++) {
            RestRegenerationRules.TickResult step = RestRegenerationRules.step(acc, injured, config);
            assertFalse(step.shouldHeal(), "Must not heal early at tick " + tick);
            assertEquals(tick, step.nextAccumulator());
            acc = step.nextAccumulator();
        }

        // 40th tick triggers gentle 1.0F heal + 0.5F exhaustion and resets accumulator
        RestRegenerationRules.TickResult healStep = RestRegenerationRules.step(acc, injured, config);
        assertTrue(healStep.shouldHeal());
        assertEquals(0, healStep.nextAccumulator());
        assertEquals(1.0F, healStep.healAmount());
        assertEquals(0.5F, healStep.exhaustionCost());

        // Advancing halfway then getting interrupted by a nearby monster resets progress to 0
        RestRegenerationRules.TickResult partial = RestRegenerationRules.step(15, injured, config);
        assertEquals(16, partial.nextAccumulator());
        RestRegenerationRules.TickResult interrupted = RestRegenerationRules.step(partial.nextAccumulator(), unsafe, config);
        assertFalse(interrupted.shouldHeal());
        assertEquals(0, interrupted.nextAccumulator());
    }

    @Test
    void configClampsInvalidBoundsSafely() {
        RestRegenerationRules.RegenConfig clampedLow = new RestRegenerationRules.RegenConfig(true, 1, -5, -1.0F, -2.0F);
        assertEquals(SleepingBagRules.MIN_REST_REGEN_INTERVAL_TICKS, clampedLow.intervalTicks());
        assertEquals(SleepingBagRules.MIN_REST_REGEN_FOOD_LEVEL, clampedLow.minFoodLevel());
        assertEquals(SleepingBagRules.REST_REGEN_HEAL_AMOUNT, clampedLow.healAmount());
        assertEquals(SleepingBagRules.REST_REGEN_EXHAUSTION_COST, clampedLow.exhaustionCost());

        RestRegenerationRules.RegenConfig clampedHigh = new RestRegenerationRules.RegenConfig(true, 99999, 50, 1.0F, 0.5F);
        assertEquals(SleepingBagRules.MAX_REST_REGEN_INTERVAL_TICKS, clampedHigh.intervalTicks());
        assertEquals(SleepingBagRules.MAX_REST_REGEN_FOOD_LEVEL, clampedHigh.minFoodLevel());
    }

    @Test
    void progressComputationHandlesInactiveBoundsAndClamping() {
        assertEquals(0.0F, RestRegenerationRules.computeProgress(false, 40.0F, 80));
        assertEquals(0.0F, RestRegenerationRules.computeProgress(true, 40.0F, 0));
        assertEquals(0.0F, RestRegenerationRules.computeProgress(true, -5.0F, 80));
        assertEquals(0.0F, RestRegenerationRules.computeProgress(true, Float.NaN, 80));
        assertEquals(0.25F, RestRegenerationRules.computeProgress(true, 20.0F, 80), 1e-5F);
        assertEquals(0.5F, RestRegenerationRules.computeProgress(true, 40.0F, 80), 1e-5F);
        assertEquals(1.0F, RestRegenerationRules.computeProgress(true, 80.0F, 80), 1e-5F);
        assertEquals(1.0F, RestRegenerationRules.computeProgress(true, 120.0F, 80), 1e-5F);
    }
}
