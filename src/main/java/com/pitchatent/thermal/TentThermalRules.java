package com.pitchatent.thermal;

import com.pitchatent.sleepingbag.SleepingBagRules;
import com.pitchatent.tent.TentDoorState;
import com.pitchatent.tent.TentStage;

/**
 * Pure-Java microclimate rules for Pitch A Tent (100% unit-testable with JUnit 5,
 * zero Minecraft/Forge runtime state required).
 */
public final class TentThermalRules {
    public static final boolean DEFAULT_ENABLED = true;

    public static final int MIN_CAMPFIRE_SEARCH_RADIUS = 1;
    public static final int DEFAULT_CAMPFIRE_SEARCH_RADIUS = 5;
    public static final int MAX_CAMPFIRE_SEARCH_RADIUS = 10;

    public static final double MIN_INTENSITY_SCALE = 0.0D;
    public static final double DEFAULT_INTENSITY_SCALE = 1.0D;
    public static final double MAX_INTENSITY_SCALE = 3.0D;

    // Normalized structural thermal weights (before thermalIntensityScale)
    public static final double BASE_COLD_INSULATION = 0.25D;
    public static final double CLOSED_DOORS_COLD_BONUS = 0.50D;
    public static final double GROUNDSHEET_COLD_BONUS = 0.25D;

    public static final double BASE_SHADE_HEAT_RELIEF = 0.25D;
    public static final double VENTILATION_HEAT_RELIEF_BONUS = 0.75D;

    public static final double MIN_HEAT_RETENTION = 0.35D;
    public static final double MAX_HEAT_RETENTION = 1.00D;

    public static final double CAMPFIRE_PARTIAL_DOOR_INTAKE = 0.60D;
    public static final double CAMPFIRE_OPEN_DOOR_INTAKE = 1.00D;

    public static final double LANTERN_BASE_DELTA = 0.30D;
    public static final double CAMPFIRE_BASE_DELTA = 1.00D;

    // Local interior containment bounds aligned to TentCanvasBlock collision geometry (EXPEDITION_A_FRAME):
    // - BASE_WALL inner face at |localX| = 1.50 (margin to 1.45 excludes resting on outer wall edge)
    // - BASE_DOOR_CLOSED inner faces at localZ = 0.0625 (front) and localZ = 2.9375 (back)
    // - INTERIOR_MIN_Y = -0.15 covers sunken sturdy ground blocks (mud/soul_sand at -0.125, dirt_path at -0.0625)
    // - Stepped roof underside: < 2.0 under RIDGE (|x| < 0.5), < 1.5625 under inner roof (|x| < 1.0),
    //   < 1.0 under outer roof step (|x| < 1.45)
    public static final double INTERIOR_MAX_ABS_X = 1.45D;
    public static final double INTERIOR_RIDGE_HALF_WIDTH_X = 0.5D;
    public static final double INTERIOR_INNER_ROOF_MAX_X = 1.0D;
    public static final double INTERIOR_MIN_Z = 0.0625D;
    public static final double INTERIOR_MAX_Z = 2.9375D;
    public static final double INTERIOR_MIN_Y = -0.15D;
    public static final double INTERIOR_RIDGE_CEILING_Y = 2.0D;
    public static final double INTERIOR_INNER_ROOF_CEILING_Y = 1.5625D;
    public static final double INTERIOR_OUTER_ROOF_CEILING_Y = 1.0D;

    // Horizontal tent perimeter box in local space used to measure campfire search radius
    public static final double PERIMETER_HALF_WIDTH_X = 1.5D;
    public static final double PERIMETER_MIN_Z = 0.0D;
    public static final double PERIMETER_MAX_Z = 3.0D;

    private TentThermalRules() {
    }

    public enum SleepingBagThermalState {
        NONE,
        BASIC,
        INSULATED,
        THIRD_PARTY_TAG
    }

    public record ThermalConfig(
            boolean enabled,
            int campfireSearchRadius,
            double thermalIntensityScale
    ) {
        public static final ThermalConfig DEFAULT = new ThermalConfig(
                DEFAULT_ENABLED,
                DEFAULT_CAMPFIRE_SEARCH_RADIUS,
                DEFAULT_INTENSITY_SCALE
        );

        public ThermalConfig {
            campfireSearchRadius = clampCampfireSearchRadius(campfireSearchRadius);
            thermalIntensityScale = clampIntensityScale(thermalIntensityScale);
        }
    }

    public record ThermalInput(
            TentStage stage,
            TentDoorState frontDoor,
            TentDoorState backDoor,
            boolean hasGroundsheet,
            boolean hasWarmLantern,
            boolean hasSoulLantern,
            double warmCampfireProximity,
            double soulCampfireProximity
    ) {
    }

    public static int clampCampfireSearchRadius(int radius) {
        return Math.max(MIN_CAMPFIRE_SEARCH_RADIUS, Math.min(MAX_CAMPFIRE_SEARCH_RADIUS, radius));
    }

    public static double clampIntensityScale(double scale) {
        if (!Double.isFinite(scale)) {
            return DEFAULT_INTENSITY_SCALE;
        }
        return Math.max(MIN_INTENSITY_SCALE, Math.min(MAX_INTENSITY_SCALE, scale));
    }

    public static double doorOpenness(TentDoorState state) {
        if (state == null) {
            return 0.0D;
        }
        return switch (state) {
            case CLOSED -> 0.0D;
            case PARTIAL -> 0.5D;
            case OPEN -> 1.0D;
        };
    }

    /**
     * External campfire heat/cool intake factor controlled by the tent's doors:
     * - Both doors CLOSED -> 0.0 (completely sealed off)
     * - At least one door OPEN -> 1.0 (full intake)
     * - No door OPEN, at least one door PARTIAL -> 0.6 (partial intake)
     */
    public static double computeCampfireIntake(TentDoorState frontDoor, TentDoorState backDoor) {
        TentDoorState front = frontDoor != null ? frontDoor : TentDoorState.CLOSED;
        TentDoorState back = backDoor != null ? backDoor : TentDoorState.CLOSED;
        if (front == TentDoorState.OPEN || back == TentDoorState.OPEN) {
            return CAMPFIRE_OPEN_DOOR_INTAKE;
        }
        if (front == TentDoorState.PARTIAL || back == TentDoorState.PARTIAL) {
            return CAMPFIRE_PARTIAL_DOOR_INTAKE;
        }
        return 0.0D;
    }

    /**
     * Smooth distance falloff in [0.0, 1.0] for a lit campfire at {@code distance} blocks
     * from the tent's interior center within {@code searchRadius}.
     */
    public static double computeCampfireProximity(double distance, int searchRadius) {
        int clampedRadius = clampCampfireSearchRadius(searchRadius);
        if (!Double.isFinite(distance) || distance < 0.0D || distance > clampedRadius) {
            return 0.0D;
        }
        return clampUnit(1.0D - (distance / (clampedRadius + 1.0D)));
    }

    /**
     * Evaluates the microclimate profile of a tent from its state and thermal config.
     * Incomplete tents, disabled config, or zero scale always return {@link TentThermalProfile#ZERO}.
     */
    public static TentThermalProfile evaluate(ThermalInput input, ThermalConfig config) {
        if (input == null || config == null || !config.enabled()) {
            return TentThermalProfile.ZERO;
        }
        if (input.stage() != TentStage.COMPLETE) {
            return TentThermalProfile.ZERO;
        }

        double scale = clampIntensityScale(config.thermalIntensityScale());
        if (scale <= 0.0D) {
            return TentThermalProfile.ZERO;
        }

        double ventilation = (doorOpenness(input.frontDoor()) + doorOpenness(input.backDoor())) * 0.5D;
        double closure = 1.0D - ventilation;

        double heatRetention = MIN_HEAT_RETENTION + (MAX_HEAT_RETENTION - MIN_HEAT_RETENTION) * closure;
        double rawColdInsulation = BASE_COLD_INSULATION
                + CLOSED_DOORS_COLD_BONUS * closure
                + (input.hasGroundsheet() ? GROUNDSHEET_COLD_BONUS : 0.0D);
        double rawHeatRelief = BASE_SHADE_HEAT_RELIEF + VENTILATION_HEAT_RELIEF_BONUS * ventilation;

        double campfireIntake = computeCampfireIntake(input.frontDoor(), input.backDoor());

        double lanternSign = (input.hasWarmLantern() ? 1.0D : 0.0D) - (input.hasSoulLantern() ? 1.0D : 0.0D);
        double lanternDelta = lanternSign * LANTERN_BASE_DELTA * heatRetention * scale;

        double warmCampfire = clampUnit(input.warmCampfireProximity());
        double soulCampfire = clampUnit(input.soulCampfireProximity());
        double campfireDelta = (warmCampfire - soulCampfire) * CAMPFIRE_BASE_DELTA * campfireIntake * scale;

        return new TentThermalProfile(
                true,
                rawColdInsulation * scale,
                rawHeatRelief * scale,
                heatRetention,
                ventilation,
                campfireIntake,
                lanternDelta,
                campfireDelta
        );
    }

    /**
     * Computes raw (pre-scale) cold-insulation bonus contributed by a sleeping bag.
     * - Basic sleeping bags grant zero thermal bonus.
     * - Insulated sleeping bags grant full bonus inside a complete tent and reduced bonus outdoors.
     * - Third-party {@code #pitchatent:sleeping_bags} grant tent shelter synergy only inside a complete tent.
     */
    public static double computeSleepingBagColdBonus(
            SleepingBagThermalState bagState,
            boolean insideCompleteTent,
            double insulatedColdBonus,
            double thirdPartyTentSynergy
    ) {
        if (bagState == null || bagState == SleepingBagThermalState.NONE || bagState == SleepingBagThermalState.BASIC) {
            return 0.0D;
        }
        if (bagState == SleepingBagThermalState.INSULATED) {
            double clamped = SleepingBagRules.clampInsulatedColdBonus(insulatedColdBonus);
            return insideCompleteTent ? clamped : clamped * SleepingBagRules.OUTDOOR_INSULATED_COLD_RATIO;
        }
        if (bagState == SleepingBagThermalState.THIRD_PARTY_TAG && insideCompleteTent) {
            return SleepingBagRules.clampThirdPartyTentSynergy(thirdPartyTentSynergy);
        }
        return 0.0D;
    }

    /**
     * Combines a base tent thermal profile (or {@link TentThermalProfile#ZERO} outdoors) with
     * the player's active sleeping bag state (Rest Mode or vanilla sleep).
     */
    public static TentThermalProfile applySleepingBag(
            TentThermalProfile baseProfile,
            SleepingBagThermalState bagState,
            ThermalConfig config,
            double insulatedColdBonus,
            double thirdPartyTentSynergy
    ) {
        if (config == null || !config.enabled()) {
            return TentThermalProfile.ZERO;
        }
        double scale = clampIntensityScale(config.thermalIntensityScale());
        if (scale <= 0.0D) {
            return TentThermalProfile.ZERO;
        }

        boolean insideCompleteTent = baseProfile != null && baseProfile.active();
        double extraCold = computeSleepingBagColdBonus(
                bagState,
                insideCompleteTent,
                insulatedColdBonus,
                thirdPartyTentSynergy
        ) * scale;

        if (extraCold <= 0.0D) {
            return insideCompleteTent ? baseProfile : TentThermalProfile.ZERO;
        }

        if (insideCompleteTent) {
            return new TentThermalProfile(
                    true,
                    baseProfile.coldInsulation() + extraCold,
                    baseProfile.heatRelief(),
                    baseProfile.heatRetention(),
                    baseProfile.ventilation(),
                    baseProfile.campfireIntake(),
                    baseProfile.lanternDelta(),
                    baseProfile.campfireDelta()
            );
        }

        // Standalone outdoor Insulated Sleeping Bag: cold protection only (no shade/campfire/lantern deltas)
        return new TentThermalProfile(
                true,
                extraCold,
                0.0D,
                0.0D,
                1.0D,
                0.0D,
                0.0D,
                0.0D
        );
    }

    /**
     * Checks whether a point expressed in tent-local coordinates (centered on the core block's XZ center)
     * lies strictly inside the A-frame interior volume underneath {@code TentCanvasBlock}'s collision shapes.
     */
    public static boolean isLocalPointInsideInterior(double localX, double localY, double localZ) {
        if (!Double.isFinite(localX) || !Double.isFinite(localY) || !Double.isFinite(localZ)) {
            return false;
        }
        double absX = Math.abs(localX);
        if (absX >= INTERIOR_MAX_ABS_X) {
            return false;
        }
        if (localZ <= INTERIOR_MIN_Z || localZ >= INTERIOR_MAX_Z) {
            return false;
        }
        double ceilingY;
        if (absX < INTERIOR_RIDGE_HALF_WIDTH_X) {
            ceilingY = INTERIOR_RIDGE_CEILING_Y;
        } else if (absX < INTERIOR_INNER_ROOF_MAX_X) {
            ceilingY = INTERIOR_INNER_ROOF_CEILING_Y;
        } else {
            ceilingY = INTERIOR_OUTER_ROOF_CEILING_Y;
        }
        return localY >= INTERIOR_MIN_Y && localY < ceilingY;
    }

    /**
     * Computes horizontal distance in blocks from a point to an axis-aligned horizontal rectangle
     * {@code [minX, maxX] x [minZ, maxZ]} (returns {@code 0.0} when inside or on the boundary).
     */
    public static double computeHorizontalDistanceToBox(
            double x,
            double z,
            double minX,
            double maxX,
            double minZ,
            double maxZ
    ) {
        double dx = 0.0D;
        if (x < minX) {
            dx = minX - x;
        } else if (x > maxX) {
            dx = x - maxX;
        }
        double dz = 0.0D;
        if (z < minZ) {
            dz = minZ - z;
        } else if (z > maxZ) {
            dz = z - maxZ;
        }
        return Math.hypot(dx, dz);
    }

    private static double clampUnit(double value) {
        if (!Double.isFinite(value)) {
            return 0.0D;
        }
        return Math.max(0.0D, Math.min(1.0D, value));
    }
}
