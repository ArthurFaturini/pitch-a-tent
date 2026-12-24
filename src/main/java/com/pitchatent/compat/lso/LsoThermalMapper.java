package com.pitchatent.compat.lso;

import com.pitchatent.thermal.TentThermalProfile;

/**
 * Pure-Java conversion math translating {@link TentThermalProfile} signals into
 * Legendary Survival Overhaul's continuous temperature scale ({@code 0.0..40.0};
 * {@code FROSTBITE = 5.0}, {@code COLD = 10.0}, {@code NORMAL = 20.0},
 * {@code HOT = 30.0}, {@code HEAT_STROKE = 35.0}).
 *
 * <p>Separates active heating/cooling ({@link #computeActiveDelta(TentThermalProfile)}, applied in
 * LSO's {@code ModifierBase} pass) from passive shelter attenuation
 * ({@link #computePassiveDelta(float, float, TentThermalProfile)}, applied in LSO's
 * {@code DynamicModifierBase} pass) so LSO's {@code currentResistance} invariant is always preserved.
 *
 * <p>Has zero Minecraft, Forge, or Legendary Survival Overhaul dependencies so it is
 * 100% unit-testable with JUnit 5.
 */
public final class LsoThermalMapper {
    /** LSO minimum temperature ({@code TemperatureEnum.getMin()}). */
    public static final float MIN_TEMP = 0.0F;

    /** LSO maximum temperature ({@code TemperatureEnum.getMax()}). */
    public static final float MAX_TEMP = 40.0F;

    /** LSO comfortable neutral target ({@code TemperatureEnum.NORMAL.getValue()}). */
    public static final float COMFORT_TARGET = 20.0F;

    /** Fraction of cold deficit neutralized per unit of {@code coldInsulation} (0.55 at closed + groundsheet). */
    public static final float COLD_ATTENUATION_PER_UNIT = 0.55F;

    /** Fraction of heat excess neutralized per unit of {@code heatRelief} (0.50 at open + shade). */
    public static final float HEAT_ATTENUATION_PER_UNIT = 0.50F;

    /** Hard cap on passive attenuation so high intensity scales never overshoot {@link #COMFORT_TARGET}. */
    public static final float MAX_PASSIVE_ATTENUATION = 0.85F;

    /**
     * LSO temperature-unit shift per normalized unit of {@link TentThermalProfile#netThermalDelta()}.
     * Calibrated with LSO's native {@code BlockModifier} (±10.0 for campfires) in mind:
     * at 4.0, a closed-tent lantern (+0.30) yields +1.20, a partial-door campfire (+0.50) yields +2.00,
     * and an adjacent open-door campfire (+0.833 to +1.00) yields +3.33 to +4.00.
     */
    public static final float ACTIVE_DELTA_SCALE = 4.0F;

    /** Safety cap on active thermal delta magnitude under extreme config intensity scales. */
    public static final float MAX_ACTIVE_DELTA = 12.0F;

    private LsoThermalMapper() {
    }

    /**
     * Computes ONLY the active heating/cooling delta from lanterns and nearby campfires.
     * Applied in LSO's first pass ({@code ModifierBase}) so it contributes to base target temperature
     * rather than LSO's {@code currentResistance} dynamic accumulator.
     */
    public static float computeActiveDelta(TentThermalProfile profile) {
        if (profile == null || profile.isNeutral()) {
            return 0.0F;
        }
        double rawNetDelta = profile.netThermalDelta();
        if (!Double.isFinite(rawNetDelta)) {
            return 0.0F;
        }
        return (float) clamp(rawNetDelta * ACTIVE_DELTA_SCALE, -MAX_ACTIVE_DELTA, MAX_ACTIVE_DELTA);
    }

    /**
     * Computes ONLY the passive shelter attenuation delta (toward {@link #COMFORT_TARGET}) with zero
     * prior dynamic resistance.
     */
    public static float computePassiveDelta(float currentTemperature, TentThermalProfile profile) {
        return computePassiveDelta(currentTemperature, 0.0F, profile);
    }

    /**
     * Computes ONLY the passive shelter attenuation delta for LSO's {@code DynamicModifierBase} pass.
     *
     * <p>Evaluates {@code effectiveTemp = currentTemperature + currentResistance} against
     * {@link #COMFORT_TARGET} so prior resistances (e.g. armor/coats) and tent shelter never combine
     * to invert sign past {@link #COMFORT_TARGET}:
     * <ul>
     *   <li>{@code coldInsulation} only warms temperatures below {@link #COMFORT_TARGET} (never overheats in heat).</li>
     *   <li>{@code heatRelief} only cools temperatures above {@link #COMFORT_TARGET} (never chills in cold).</li>
     * </ul>
     */
    public static float computePassiveDelta(
            float currentTemperature,
            float currentResistance,
            TentThermalProfile profile
    ) {
        if (profile == null
                || profile.isNeutral()
                || !Float.isFinite(currentTemperature)
                || !Float.isFinite(currentResistance)) {
            return 0.0F;
        }

        double effectiveTemp = (double) currentTemperature + (double) currentResistance;
        if (effectiveTemp < COMFORT_TARGET) {
            double coldInsulation = sanitizeNonNegative(profile.coldInsulation());
            double attenuation = clamp(coldInsulation * COLD_ATTENUATION_PER_UNIT, 0.0D, MAX_PASSIVE_ATTENUATION);
            return (float) ((COMFORT_TARGET - effectiveTemp) * attenuation);
        }
        if (effectiveTemp > COMFORT_TARGET) {
            double heatRelief = sanitizeNonNegative(profile.heatRelief());
            double attenuation = clamp(heatRelief * HEAT_ATTENUATION_PER_UNIT, 0.0D, MAX_PASSIVE_ATTENUATION);
            return (float) (-(effectiveTemp - COMFORT_TARGET) * attenuation);
        }
        return 0.0F;
    }

    /**
     * Computes the combined two-pass LSO delta (Pass 1 active delta added to {@code currentTemperature},
     * followed by Pass 2 passive attenuation with {@code currentResistance}).
     */
    public static float computeDelta(float currentTemperature, TentThermalProfile profile) {
        return computeDelta(currentTemperature, 0.0F, profile);
    }

    /**
     * Computes the combined two-pass LSO delta matching LSO's actual execution pipeline:
     * Pass 1 adds {@link #computeActiveDelta(TentThermalProfile)} to {@code currentTemperature},
     * then Pass 2 adds {@link #computePassiveDelta(float, float, TentThermalProfile)}.
     */
    public static float computeDelta(
            float currentTemperature,
            float currentResistance,
            TentThermalProfile profile
    ) {
        if (profile == null
                || profile.isNeutral()
                || !Float.isFinite(currentTemperature)
                || !Float.isFinite(currentResistance)) {
            return 0.0F;
        }
        float activeDelta = computeActiveDelta(profile);
        float passiveDelta = computePassiveDelta(currentTemperature + activeDelta, currentResistance, profile);
        return activeDelta + passiveDelta;
    }

    /**
     * Applies the combined two-pass tent delta to {@code currentTemperature} with zero prior resistance.
     */
    public static float apply(float currentTemperature, TentThermalProfile profile) {
        return apply(currentTemperature, 0.0F, profile);
    }

    /**
     * Applies the combined two-pass tent delta to {@code currentTemperature + currentResistance}.
     */
    public static float apply(
            float currentTemperature,
            float currentResistance,
            TentThermalProfile profile
    ) {
        if (!Float.isFinite(currentTemperature) || !Float.isFinite(currentResistance)) {
            return currentTemperature;
        }
        float effectiveTemp = currentTemperature + currentResistance;
        if (profile == null || profile.isNeutral()) {
            return effectiveTemp;
        }
        return effectiveTemp + computeDelta(currentTemperature, currentResistance, profile);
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
