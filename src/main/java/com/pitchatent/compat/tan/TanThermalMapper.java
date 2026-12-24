package com.pitchatent.compat.tan;

import com.pitchatent.thermal.TentThermalProfile;

/**
 * Pure-Java conversion math translating {@link TentThermalProfile} signals into
 * Tough As Nails' discrete 5-step {@code TemperatureLevel} ordinal scale:
 * {@code 0 = ICY}, {@code 1 = COLD}, {@code 2 = NEUTRAL}, {@code 3 = WARM}, {@code 4 = HOT}.
 *
 * <p>Has zero Minecraft, Forge, or Tough As Nails dependencies so it is 100% unit-testable with JUnit 5.
 */
public final class TanThermalMapper {
    public static final int LEVEL_ICY = 0;
    public static final int LEVEL_COLD = 1;
    public static final int LEVEL_NEUTRAL = 2;
    public static final int LEVEL_WARM = 3;
    public static final int LEVEL_HOT = 4;

    /**
     * Discrete steps of cold attenuation per unit of {@code coldInsulation}, capped at the distance
     * to {@link #LEVEL_NEUTRAL}. At 1.50: closed doors (0.75 -> +1.125) shift {@code ICY -> COLD} (+1),
     * while closed doors + groundsheet (1.00 -> +1.50) shift {@code ICY -> NEUTRAL} (+2) without ever
     * overshooting past {@code NEUTRAL}.
     */
    public static final double COLD_STEPS_PER_UNIT = 1.50D;

    /**
     * Discrete steps of heat attenuation per unit of {@code heatRelief}, capped at the distance
     * to {@link #LEVEL_NEUTRAL}. At 1.50: one open door (0.625 -> -0.9375) shifts {@code HOT -> WARM} (-1),
     * while cross-ventilated open doors (1.00 -> -1.50) shift {@code HOT -> NEUTRAL} (-2) without ever
     * chilling below {@code NEUTRAL}.
     */
    public static final double HEAT_STEPS_PER_UNIT = 1.50D;

    /**
     * Discrete steps per normalized unit of {@link TentThermalProfile#netThermalDelta()}.
     * At 1.70 (capped at {@link #MAX_ACTIVE_STEPS} = 1.0): a closed-tent lantern (+0.30 -> +0.51)
     * shifts +1 step, a partial-door campfire (+0.50 -> +0.85) shifts +1 step, and an open-door
     * nearby campfire (+0.833 -> capped at +1.0) shifts +1 step without stacking on top of TAN's
     * native ±1 proximity modifier to push {@code NEUTRAL} directly into lethal {@code HOT}/{@code ICY}.
     */
    public static final double ACTIVE_STEPS_PER_UNIT = 1.70D;

    /**
     * Hard cap on extra active step magnitude (±1 step) because Tough As Nails already applies ±1
     * natively for nearby {@code campfire}/{@code lantern}/{@code soul_campfire}/{@code soul_lantern}.
     */
    public static final double MAX_ACTIVE_STEPS = 1.0D;

    private TanThermalMapper() {
    }

    /**
     * Computes the continuous (unrounded) step shift in Tough As Nails' discrete scale.
     *
     * <ul>
     *   <li>{@code coldInsulation} only warms levels below {@link #LEVEL_NEUTRAL} (never overheats in heat).</li>
     *   <li>{@code heatRelief} only cools levels above {@link #LEVEL_NEUTRAL} (never chills in cold).</li>
     *   <li>{@code netThermalDelta()} adds active lantern and campfire heating (+) or soul cooling (-),
     *       capped at {@code ±MAX_ACTIVE_STEPS}.</li>
     * </ul>
     */
    public static double computeContinuousShift(int currentOrdinal, TentThermalProfile profile) {
        if (profile == null || profile.isNeutral()) {
            return 0.0D;
        }

        int clampedCurrent = clampOrdinal(currentOrdinal);
        double passiveShift = 0.0D;

        if (clampedCurrent < LEVEL_NEUTRAL) {
            int coldDeficit = LEVEL_NEUTRAL - clampedCurrent;
            double coldInsulation = sanitizeNonNegative(profile.coldInsulation());
            passiveShift = Math.min(coldDeficit, coldInsulation * COLD_STEPS_PER_UNIT);
        } else if (clampedCurrent > LEVEL_NEUTRAL) {
            int heatExcess = clampedCurrent - LEVEL_NEUTRAL;
            double heatRelief = sanitizeNonNegative(profile.heatRelief());
            passiveShift = -Math.min(heatExcess, heatRelief * HEAT_STEPS_PER_UNIT);
        }

        double rawNetDelta = profile.netThermalDelta();
        double activeShift = Double.isFinite(rawNetDelta)
                ? clamp(rawNetDelta * ACTIVE_STEPS_PER_UNIT, -MAX_ACTIVE_STEPS, MAX_ACTIVE_STEPS)
                : 0.0D;

        return passiveShift + activeShift;
    }

    /**
     * Computes the integer step delta ({@code targetOrdinal - clampedCurrent}) after symmetric
     * half-up rounding and clamping to {@code [LEVEL_ICY, LEVEL_HOT]}.
     */
    public static int computeStepDelta(int currentOrdinal, TentThermalProfile profile) {
        int clampedCurrent = clampOrdinal(currentOrdinal);
        return applyOrdinal(clampedCurrent, profile) - clampedCurrent;
    }

    /**
     * Applies the tent's thermal microclimate to {@code currentOrdinal} and returns the resulting
     * Tough As Nails {@code TemperatureLevel} ordinal in {@code [LEVEL_ICY, LEVEL_HOT]}.
     */
    public static int applyOrdinal(int currentOrdinal, TentThermalProfile profile) {
        int clampedCurrent = clampOrdinal(currentOrdinal);
        if (profile == null || profile.isNeutral()) {
            return clampedCurrent;
        }
        int roundedShift = roundHalfAwayFromZero(computeContinuousShift(clampedCurrent, profile));
        return clampOrdinal(clampedCurrent + roundedShift);
    }

    private static int roundHalfAwayFromZero(double value) {
        if (!Double.isFinite(value) || value == 0.0D) {
            return 0;
        }
        return value > 0.0D
                ? (int) Math.floor(value + 0.5D)
                : -(int) Math.floor(-value + 0.5D);
    }

    private static int clampOrdinal(int ordinal) {
        return Math.max(LEVEL_ICY, Math.min(LEVEL_HOT, ordinal));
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
