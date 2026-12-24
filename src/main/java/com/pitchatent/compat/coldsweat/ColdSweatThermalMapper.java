package com.pitchatent.compat.coldsweat;

import com.pitchatent.thermal.TentThermalProfile;

/**
 * Pure-Java conversion math translating {@link TentThermalProfile} signals into
 * Cold Sweat's internal Minecraft temperature scale (1.0 MC unit = 25 °C = 45 °F;
 * default habitable bounds are 50 °F = 0.40 MC to 100 °F ≈ 1.511 MC).
 *
 * <p>Has zero Minecraft, Forge, or Cold Sweat dependencies so it is 100% unit-testable with JUnit 5.
 */
public final class ColdSweatThermalMapper {
    /** Cold Sweat default minimum habitable temperature: 50 °F (10 °C) = 0.40 MC. */
    public static final double DEFAULT_MIN_HABITABLE_MC = (50.0D - 32.0D) / 45.0D;

    /** Cold Sweat default maximum habitable temperature: 100 °F (37.78 °C) ≈ 1.5111 MC. */
    public static final double DEFAULT_MAX_HABITABLE_MC = (100.0D - 32.0D) / 45.0D;

    /** Midpoint of the default habitable range: 75 °F (23.89 °C) ≈ 0.9556 MC. */
    public static final double DEFAULT_COMFORT_TARGET_MC =
            (DEFAULT_MIN_HABITABLE_MC + DEFAULT_MAX_HABITABLE_MC) * 0.5D;

    /** Fraction of cold deficit neutralized per unit of {@code coldInsulation} (0.55 at full closed+groundsheet). */
    public static final double COLD_ATTENUATION_PER_UNIT = 0.55D;

    /** Fraction of heat excess neutralized per unit of {@code heatRelief} (0.50 at full open+shade). */
    public static final double HEAT_ATTENUATION_PER_UNIT = 0.50D;

    /** Hard cap on passive attenuation so high intensity scales never overshoot the comfort target. */
    public static final double MAX_PASSIVE_ATTENUATION = 0.85D;

    /**
     * MC-unit shift per normalized unit of {@link TentThermalProfile#netThermalDelta()}.
     * At 0.50 MC/unit (+12.5 °C / +22.5 °F): closed warm lantern (+0.30) yields +0.15 MC (+3.75 °C),
     * and an adjacent lit campfire through an open door (~+0.83 to +1.00) yields +0.42 to +0.50 MC.
     */
    public static final double ACTIVE_DELTA_MC_SCALE = 0.50D;

    /** Safety cap on active thermal delta magnitude (2.0 MC = ±50 °C) under extreme config scales. */
    public static final double MAX_ACTIVE_DELTA_MC = 2.0D;

    private ColdSweatThermalMapper() {
    }

    /**
     * Resolves a valid comfortable target midpoint in MC units, falling back to Cold Sweat's
     * default habitable range if the supplied bounds are non-finite, degenerate ({@code min >= max}),
     * or inverted.
     */
    public static double resolveComfortTarget(double minHabitableMc, double maxHabitableMc) {
        if (!Double.isFinite(minHabitableMc)
                || !Double.isFinite(maxHabitableMc)
                || minHabitableMc >= maxHabitableMc) {
            return DEFAULT_COMFORT_TARGET_MC;
        }
        return (minHabitableMc + maxHabitableMc) * 0.5D;
    }

    /**
     * Computes the Cold Sweat MC-unit temperature delta using Cold Sweat's default habitable range.
     */
    public static double computeDelta(double ambientTempMc, TentThermalProfile profile) {
        return computeDelta(ambientTempMc, profile, DEFAULT_MIN_HABITABLE_MC, DEFAULT_MAX_HABITABLE_MC);
    }

    /**
     * Computes the Cold Sweat MC-unit temperature delta for a player experiencing {@code ambientTempMc}
     * inside a tent with {@code profile} and habitable bounds {@code [minHabitableMc, maxHabitableMc]}.
     *
     * <ul>
     *   <li>{@code coldInsulation} only warms temperatures below the comfort target (never overheats in heat).</li>
     *   <li>{@code heatRelief} only cools temperatures above the comfort target (never chills in cold).</li>
     *   <li>{@code netThermalDelta()} adds active lantern and campfire heating (+) or soul cooling (-).</li>
     * </ul>
     */
    public static double computeDelta(
            double ambientTempMc,
            TentThermalProfile profile,
            double minHabitableMc,
            double maxHabitableMc
    ) {
        if (profile == null || profile.isNeutral() || !Double.isFinite(ambientTempMc)) {
            return 0.0D;
        }

        double comfortTarget = resolveComfortTarget(minHabitableMc, maxHabitableMc);
        double passiveDelta = 0.0D;

        if (ambientTempMc < comfortTarget) {
            double coldInsulation = sanitizeNonNegative(profile.coldInsulation());
            double attenuation = clamp(coldInsulation * COLD_ATTENUATION_PER_UNIT, 0.0D, MAX_PASSIVE_ATTENUATION);
            passiveDelta = (comfortTarget - ambientTempMc) * attenuation;
        } else if (ambientTempMc > comfortTarget) {
            double heatRelief = sanitizeNonNegative(profile.heatRelief());
            double attenuation = clamp(heatRelief * HEAT_ATTENUATION_PER_UNIT, 0.0D, MAX_PASSIVE_ATTENUATION);
            passiveDelta = -(ambientTempMc - comfortTarget) * attenuation;
        }

        double rawNetDelta = profile.netThermalDelta();
        double activeDelta = Double.isFinite(rawNetDelta)
                ? clamp(rawNetDelta * ACTIVE_DELTA_MC_SCALE, -MAX_ACTIVE_DELTA_MC, MAX_ACTIVE_DELTA_MC)
                : 0.0D;

        return passiveDelta + activeDelta;
    }

    /**
     * Applies the tent's thermal microclimate delta to {@code ambientTempMc} using Cold Sweat's
     * default habitable bounds.
     */
    public static double apply(double ambientTempMc, TentThermalProfile profile) {
        return apply(ambientTempMc, profile, DEFAULT_MIN_HABITABLE_MC, DEFAULT_MAX_HABITABLE_MC);
    }

    /**
     * Applies the tent's thermal microclimate delta to {@code ambientTempMc} using the entity's
     * habitable bounds.
     */
    public static double apply(
            double ambientTempMc,
            TentThermalProfile profile,
            double minHabitableMc,
            double maxHabitableMc
    ) {
        if (profile == null || profile.isNeutral() || !Double.isFinite(ambientTempMc)) {
            return ambientTempMc;
        }
        return ambientTempMc + computeDelta(ambientTempMc, profile, minHabitableMc, maxHabitableMc);
    }

    private static double sanitizeNonNegative(double value) {
        if (!Double.isFinite(value) || value <= 0.0D) {
            return 0.0D;
        }
        return value;
    }

    private static double clamp(double value, double min, double max) {
        return Math.max(min, Math.min(max, value));
    }
}
