package com.pitchatent.thermal;

/**
 * Immutable thermal microclimate snapshot for a complete tent interior.
 * Pure value type with zero external mod dependencies; thermal mod adapters
 * translate these normalized signals into their native temperature systems.
 */
public record TentThermalProfile(
        boolean active,
        double coldInsulation,
        double heatRelief,
        double heatRetention,
        double ventilation,
        double campfireIntake,
        double lanternDelta,
        double campfireDelta
) {
    public static final TentThermalProfile ZERO = new TentThermalProfile(
            false, 0.0D, 0.0D, 0.0D, 0.0D, 0.0D, 0.0D, 0.0D
    );

    public boolean isNeutral() {
        return !this.active;
    }

    /**
     * Net active temperature shift from ridge lanterns and eligible nearby campfires.
     * Positive values warm the tent interior; negative values cool it.
     */
    public double netThermalDelta() {
        return this.lanternDelta + this.campfireDelta;
    }
}
