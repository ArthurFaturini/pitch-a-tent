package com.pitchatent.compat.tan;

import com.pitchatent.tent.TentDoorState;
import com.pitchatent.tent.TentStage;
import com.pitchatent.thermal.TentThermalProfile;
import com.pitchatent.thermal.TentThermalRules;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TanThermalMapperTest {
    private static final double EPS = 1.0E-9D;

    @Test
    void zeroProfileAndNullProfileReturnUnchangedLevelAndZeroDelta() {
        assertEquals(0, TanThermalMapper.computeStepDelta(TanThermalMapper.LEVEL_ICY, TentThermalProfile.ZERO));
        assertEquals(0, TanThermalMapper.computeStepDelta(TanThermalMapper.LEVEL_HOT, TentThermalProfile.ZERO));
        assertEquals(0, TanThermalMapper.computeStepDelta(TanThermalMapper.LEVEL_COLD, null));

        assertEquals(TanThermalMapper.LEVEL_ICY, TanThermalMapper.applyOrdinal(TanThermalMapper.LEVEL_ICY, TentThermalProfile.ZERO));
        assertEquals(TanThermalMapper.LEVEL_HOT, TanThermalMapper.applyOrdinal(TanThermalMapper.LEVEL_HOT, null));
    }

    @Test
    void extremeColdWithClosedDoorsAndGroundsheetPullsOneToTwoStepsTowardNeutralWithoutOvershooting() {
        TentThermalProfile closedNoGroundsheet = TentThermalRules.evaluate(
                new TentThermalRules.ThermalInput(
                        TentStage.COMPLETE,
                        TentDoorState.CLOSED,
                        TentDoorState.CLOSED,
                        false,
                        false,
                        false,
                        0.0D,
                        0.0D
                ),
                TentThermalRules.ThermalConfig.DEFAULT
        );

        TentThermalProfile closedWithGroundsheet = TentThermalRules.evaluate(
                new TentThermalRules.ThermalInput(
                        TentStage.COMPLETE,
                        TentDoorState.CLOSED,
                        TentDoorState.CLOSED,
                        true,
                        false,
                        false,
                        0.0D,
                        0.0D
                ),
                TentThermalRules.ThermalConfig.DEFAULT
        );

        TentThermalProfile closedWithLantern = TentThermalRules.evaluate(
                new TentThermalRules.ThermalInput(
                        TentStage.COMPLETE,
                        TentDoorState.CLOSED,
                        TentDoorState.CLOSED,
                        false,
                        true,
                        false,
                        0.0D,
                        0.0D
                ),
                TentThermalRules.ThermalConfig.DEFAULT
        );

        int fromIcyClosed = TanThermalMapper.applyOrdinal(TanThermalMapper.LEVEL_ICY, closedNoGroundsheet);
        int fromIcyClosedGroundsheet = TanThermalMapper.applyOrdinal(TanThermalMapper.LEVEL_ICY, closedWithGroundsheet);
        int fromIcyClosedLantern = TanThermalMapper.applyOrdinal(TanThermalMapper.LEVEL_ICY, closedWithLantern);

        assertEquals(TanThermalMapper.LEVEL_COLD, fromIcyClosed, "Closed tent alone should pull ICY up by 1 step to COLD");
        assertEquals(TanThermalMapper.LEVEL_NEUTRAL, fromIcyClosedGroundsheet, "Closed tent + Groundsheet should pull ICY up by 2 steps to NEUTRAL");
        assertEquals(TanThermalMapper.LEVEL_NEUTRAL, fromIcyClosedLantern, "Closed tent + Lantern should pull ICY up by 2 steps to NEUTRAL");

        // Starting from COLD: passive insulation must stop at NEUTRAL (never overshoot to WARM)
        assertEquals(TanThermalMapper.LEVEL_NEUTRAL, TanThermalMapper.applyOrdinal(TanThermalMapper.LEVEL_COLD, closedWithGroundsheet));
    }

    @Test
    void coldInsulationNeverOverheatsInWarmOrHotEnvironment() {
        TentThermalProfile coldOnlyProfile = new TentThermalProfile(
                true,
                1.0D,  // max coldInsulation
                0.0D,  // zero heatRelief
                1.0D,
                0.0D,
                0.0D,
                0.0D,
                0.0D
        );

        assertEquals(0, TanThermalMapper.computeStepDelta(TanThermalMapper.LEVEL_WARM, coldOnlyProfile));
        assertEquals(0, TanThermalMapper.computeStepDelta(TanThermalMapper.LEVEL_HOT, coldOnlyProfile));
        assertEquals(TanThermalMapper.LEVEL_HOT, TanThermalMapper.applyOrdinal(TanThermalMapper.LEVEL_HOT, coldOnlyProfile));
    }

    @Test
    void desertHeatWithShadeAndVentilationPullsTowardNeutralWithoutChillingBelowNeutral() {
        TentThermalProfile closedShadeOnly = TentThermalRules.evaluate(
                new TentThermalRules.ThermalInput(
                        TentStage.COMPLETE,
                        TentDoorState.CLOSED,
                        TentDoorState.CLOSED,
                        true,
                        false,
                        false,
                        0.0D,
                        0.0D
                ),
                TentThermalRules.ThermalConfig.DEFAULT
        );

        TentThermalProfile oneDoorOpen = TentThermalRules.evaluate(
                new TentThermalRules.ThermalInput(
                        TentStage.COMPLETE,
                        TentDoorState.OPEN,
                        TentDoorState.CLOSED,
                        true,
                        false,
                        false,
                        0.0D,
                        0.0D
                ),
                TentThermalRules.ThermalConfig.DEFAULT
        );

        TentThermalProfile bothDoorsOpen = TentThermalRules.evaluate(
                new TentThermalRules.ThermalInput(
                        TentStage.COMPLETE,
                        TentDoorState.OPEN,
                        TentDoorState.OPEN,
                        true,
                        false,
                        false,
                        0.0D,
                        0.0D
                ),
                TentThermalRules.ThermalConfig.DEFAULT
        );

        int hotClosed = TanThermalMapper.applyOrdinal(TanThermalMapper.LEVEL_HOT, closedShadeOnly);
        int hotOneOpen = TanThermalMapper.applyOrdinal(TanThermalMapper.LEVEL_HOT, oneDoorOpen);
        int hotBothOpen = TanThermalMapper.applyOrdinal(TanThermalMapper.LEVEL_HOT, bothDoorsOpen);

        assertTrue(hotOneOpen < hotClosed, "Opening a door should cool more than a sealed tent in desert heat");
        assertEquals(TanThermalMapper.LEVEL_WARM, hotOneOpen, "One open door should cool HOT down by 1 step to WARM");
        assertEquals(TanThermalMapper.LEVEL_NEUTRAL, hotBothOpen, "Cross-ventilation should cool HOT down by 2 steps to NEUTRAL");
        assertEquals(TanThermalMapper.LEVEL_NEUTRAL, TanThermalMapper.applyOrdinal(TanThermalMapper.LEVEL_WARM, bothDoorsOpen),
                "Passive shade/ventilation must not chill below NEUTRAL");
    }

    @Test
    void heatReliefNeverChillsInColdOrIcyEnvironment() {
        TentThermalProfile heatReliefOnly = new TentThermalProfile(
                true,
                0.0D,  // zero coldInsulation
                1.0D,  // max heatRelief
                0.35D,
                1.0D,
                1.0D,
                0.0D,
                0.0D
        );

        assertEquals(0, TanThermalMapper.computeStepDelta(TanThermalMapper.LEVEL_COLD, heatReliefOnly));
        assertEquals(0, TanThermalMapper.computeStepDelta(TanThermalMapper.LEVEL_ICY, heatReliefOnly));
        assertEquals(TanThermalMapper.LEVEL_COLD, TanThermalMapper.applyOrdinal(TanThermalMapper.LEVEL_COLD, heatReliefOnly));
    }

    @Test
    void lanternWarmsAndSoulLanternCoolsSymmetrically() {
        TentThermalProfile warmLantern = TentThermalRules.evaluate(
                new TentThermalRules.ThermalInput(
                        TentStage.COMPLETE,
                        TentDoorState.CLOSED,
                        TentDoorState.CLOSED,
                        false,
                        true,
                        false,
                        0.0D,
                        0.0D
                ),
                TentThermalRules.ThermalConfig.DEFAULT
        );

        TentThermalProfile soulLantern = TentThermalRules.evaluate(
                new TentThermalRules.ThermalInput(
                        TentStage.COMPLETE,
                        TentDoorState.CLOSED,
                        TentDoorState.CLOSED,
                        false,
                        false,
                        true,
                        0.0D,
                        0.0D
                ),
                TentThermalRules.ThermalConfig.DEFAULT
        );

        int warmDelta = TanThermalMapper.computeStepDelta(TanThermalMapper.LEVEL_NEUTRAL, warmLantern);
        int soulDelta = TanThermalMapper.computeStepDelta(TanThermalMapper.LEVEL_NEUTRAL, soulLantern);

        assertEquals(1, warmDelta, "Closed-tent warm lantern should nudge NEUTRAL up by +1 step");
        assertEquals(-1, soulDelta, "Closed-tent soul lantern should nudge NEUTRAL down by -1 step");
        assertEquals(
                -TanThermalMapper.computeContinuousShift(TanThermalMapper.LEVEL_NEUTRAL, warmLantern),
                TanThermalMapper.computeContinuousShift(TanThermalMapper.LEVEL_NEUTRAL, soulLantern),
                EPS
        );
    }

    @Test
    void campfireBlockedWhenDoorsClosedAndScalesWithPartialAndOpenDoor() {
        double proximity = TentThermalRules.computeCampfireProximity(1.0D, TentThermalRules.DEFAULT_CAMPFIRE_SEARCH_RADIUS);

        TentThermalProfile campfireClosed = TentThermalRules.evaluate(
                new TentThermalRules.ThermalInput(
                        TentStage.COMPLETE,
                        TentDoorState.CLOSED,
                        TentDoorState.CLOSED,
                        false,
                        false,
                        false,
                        proximity,
                        0.0D
                ),
                TentThermalRules.ThermalConfig.DEFAULT
        );

        TentThermalProfile campfirePartial = TentThermalRules.evaluate(
                new TentThermalRules.ThermalInput(
                        TentStage.COMPLETE,
                        TentDoorState.PARTIAL,
                        TentDoorState.CLOSED,
                        false,
                        false,
                        false,
                        proximity,
                        0.0D
                ),
                TentThermalRules.ThermalConfig.DEFAULT
        );

        TentThermalProfile campfireOpen = TentThermalRules.evaluate(
                new TentThermalRules.ThermalInput(
                        TentStage.COMPLETE,
                        TentDoorState.OPEN,
                        TentDoorState.CLOSED,
                        false,
                        false,
                        false,
                        proximity,
                        0.0D
                ),
                TentThermalRules.ThermalConfig.DEFAULT
        );

        TentThermalProfile soulCampfireOpen = TentThermalRules.evaluate(
                new TentThermalRules.ThermalInput(
                        TentStage.COMPLETE,
                        TentDoorState.OPEN,
                        TentDoorState.CLOSED,
                        false,
                        false,
                        false,
                        0.0D,
                        proximity
                ),
                TentThermalRules.ThermalConfig.DEFAULT
        );

        int closedDelta = TanThermalMapper.computeStepDelta(TanThermalMapper.LEVEL_NEUTRAL, campfireClosed);
        int partialDelta = TanThermalMapper.computeStepDelta(TanThermalMapper.LEVEL_NEUTRAL, campfirePartial);
        int openDelta = TanThermalMapper.computeStepDelta(TanThermalMapper.LEVEL_NEUTRAL, campfireOpen);
        int soulOpenDelta = TanThermalMapper.computeStepDelta(TanThermalMapper.LEVEL_NEUTRAL, soulCampfireOpen);

        double partialShift = TanThermalMapper.computeContinuousShift(TanThermalMapper.LEVEL_NEUTRAL, campfirePartial);
        double openShift = TanThermalMapper.computeContinuousShift(TanThermalMapper.LEVEL_NEUTRAL, campfireOpen);

        assertEquals(0, closedDelta, "Closed doors must block external campfire heat");
        assertEquals(1, partialDelta, "Partial door should admit moderate campfire heat (+1 step)");
        assertEquals(1, openDelta, "Open door extra campfire bonus is capped at +1 step so TAN's native +1 never causes HOT in mild biomes");
        assertTrue(openShift > partialShift, "Open door should still produce a stronger continuous shift than partial door");
        assertEquals(-openDelta, soulOpenDelta, "Soul campfire should cool symmetrically without pushing NEUTRAL to ICY");
        assertEquals(TanThermalMapper.LEVEL_WARM, TanThermalMapper.applyOrdinal(TanThermalMapper.LEVEL_NEUTRAL, campfireOpen));
        assertEquals(TanThermalMapper.LEVEL_COLD, TanThermalMapper.applyOrdinal(TanThermalMapper.LEVEL_NEUTRAL, soulCampfireOpen));
    }

    @Test
    void highIntensityScaleNeverInvertsSignForPassiveShelterAndClampsWithinValidRange() {
        TentThermalRules.ThermalConfig highScale = new TentThermalRules.ThermalConfig(true, 5, 3.0D);

        TentThermalProfile extremeColdShelter = TentThermalRules.evaluate(
                new TentThermalRules.ThermalInput(
                        TentStage.COMPLETE,
                        TentDoorState.CLOSED,
                        TentDoorState.CLOSED,
                        true,
                        false,
                        false,
                        0.0D,
                        0.0D
                ),
                highScale
        );

        TentThermalProfile extremeHeatShelter = TentThermalRules.evaluate(
                new TentThermalRules.ThermalInput(
                        TentStage.COMPLETE,
                        TentDoorState.OPEN,
                        TentDoorState.OPEN,
                        false,
                        false,
                        false,
                        0.0D,
                        0.0D
                ),
                highScale
        );

        assertEquals(TanThermalMapper.LEVEL_NEUTRAL,
                TanThermalMapper.applyOrdinal(TanThermalMapper.LEVEL_ICY, extremeColdShelter),
                "High-scale passive cold insulation must stop at NEUTRAL without overheating");
        assertEquals(TanThermalMapper.LEVEL_NEUTRAL,
                TanThermalMapper.applyOrdinal(TanThermalMapper.LEVEL_COLD, extremeColdShelter),
                "High-scale passive cold insulation must stop at NEUTRAL without overheating");
        assertEquals(TanThermalMapper.LEVEL_NEUTRAL,
                TanThermalMapper.applyOrdinal(TanThermalMapper.LEVEL_HOT, extremeHeatShelter),
                "High-scale passive heat relief must stop at NEUTRAL without chilling");
        assertEquals(TanThermalMapper.LEVEL_NEUTRAL,
                TanThermalMapper.applyOrdinal(TanThermalMapper.LEVEL_WARM, extremeHeatShelter),
                "High-scale passive heat relief must stop at NEUTRAL without chilling");

        // Out-of-range ordinals and NaN profile fields must clamp safely
        TentThermalProfile nonFiniteProfile = new TentThermalProfile(
                true, Double.NaN, Double.POSITIVE_INFINITY, 1.0D, 0.0D, 0.0D, Double.NaN, 0.0D
        );
        assertEquals(TanThermalMapper.LEVEL_ICY, TanThermalMapper.applyOrdinal(-5, nonFiniteProfile));
        assertEquals(TanThermalMapper.LEVEL_HOT, TanThermalMapper.applyOrdinal(99, nonFiniteProfile));
    }
}
