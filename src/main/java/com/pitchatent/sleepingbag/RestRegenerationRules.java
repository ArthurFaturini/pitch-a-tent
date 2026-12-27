package com.pitchatent.sleepingbag;

/**
 * Pure-Java eligibility and tick-accumulation logic for gentle Cozy Rest Mode regeneration.
 * Designed to heal via {@code player.heal(1.0F)} with light food exhaustion and ZERO potion
 * status icons or particles, keeping the experience clean and Vanilla+.
 */
public final class RestRegenerationRules {
    private RestRegenerationRules() {
    }

    public record RegenConfig(
            boolean enabled,
            int intervalTicks,
            int minFoodLevel,
            float healAmount,
            float exhaustionCost
    ) {
        public static final RegenConfig DEFAULT = new RegenConfig(
                SleepingBagRules.DEFAULT_REST_REGEN_ENABLED,
                SleepingBagRules.DEFAULT_REST_REGEN_INTERVAL_TICKS,
                SleepingBagRules.DEFAULT_REST_REGEN_FOOD_LEVEL,
                SleepingBagRules.REST_REGEN_HEAL_AMOUNT,
                SleepingBagRules.REST_REGEN_EXHAUSTION_COST
        );

        public RegenConfig {
            intervalTicks = SleepingBagRules.clampRestRegenInterval(intervalTicks);
            minFoodLevel = SleepingBagRules.clampRestRegenMinFood(minFoodLevel);
            healAmount = (Float.isFinite(healAmount) && healAmount > 0.0F)
                    ? healAmount
                    : SleepingBagRules.REST_REGEN_HEAL_AMOUNT;
            exhaustionCost = (Float.isFinite(exhaustionCost) && exhaustionCost >= 0.0F)
                    ? exhaustionCost
                    : SleepingBagRules.REST_REGEN_EXHAUSTION_COST;
        }
    }

    public record RegenState(
            boolean insideCompleteTent,
            float currentHealth,
            float maxHealth,
            int foodLevel,
            boolean monstersNearby
    ) {
    }

    public record TickResult(
            int nextAccumulator,
            boolean shouldHeal,
            float healAmount,
            float exhaustionCost
    ) {
        public static final TickResult IDLE = new TickResult(0, false, 0.0F, 0.0F);
    }

    /**
     * Checks whether the resting player is currently eligible to accumulate rest healing.
     */
    public static boolean isEligible(RegenState state, RegenConfig config) {
        if (state == null || config == null || !config.enabled()) {
            return false;
        }
        if (!state.insideCompleteTent() || state.monstersNearby()) {
            return false;
        }
        if (!Float.isFinite(state.currentHealth()) || !Float.isFinite(state.maxHealth())) {
            return false;
        }
        if (state.currentHealth() <= 0.0F || state.currentHealth() >= state.maxHealth()) {
            return false;
        }
        return state.foodLevel() >= config.minFoodLevel();
    }

    /**
     * Advances the rest regeneration accumulator by 1 server tick.
     * Resets the accumulator whenever the player becomes ineligible so healing cannot
     * be "pre-charged" while unsafe or hungry.
     */
    public static TickResult step(int currentAccumulator, RegenState state, RegenConfig config) {
        if (!isEligible(state, config)) {
            return TickResult.IDLE;
        }
        int next = Math.max(0, currentAccumulator) + 1;
        if (next >= config.intervalTicks()) {
            return new TickResult(0, true, config.healAmount(), config.exhaustionCost());
        }
        return new TickResult(next, false, 0.0F, 0.0F);
    }

    /**
     * Computes normalized fill progress in {@code [0.0F, 1.0F]} for the subtle HUD heart-timer.
     */
    public static float computeProgress(boolean active, float elapsedTicks, int intervalTicks) {
        if (!active || intervalTicks <= 0 || !Float.isFinite(elapsedTicks) || elapsedTicks <= 0.0F) {
            return 0.0F;
        }
        float ratio = elapsedTicks / (float) intervalTicks;
        return Math.max(0.0F, Math.min(1.0F, ratio));
    }
}
