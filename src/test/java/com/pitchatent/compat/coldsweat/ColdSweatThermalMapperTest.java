package com.pitchatent.compat.coldsweat;

import com.pitchatent.tent.TentDoorState;
import com.pitchatent.tent.TentStage;
import com.pitchatent.thermal.TentThermalProfile;
import com.pitchatent.thermal.TentThermalRules;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ColdSweatThermalMapperTest {
    private static final double EPS = 1.0E-9D;

    @Test
    void zeroProfileAndNullProfileReturnZeroDeltaAndUnchangedTemp() {
        assertEquals(0.0D, ColdSweatThermalMapper.computeDelta(-0.8D, TentThermalProfile.ZERO), EPS);
        assertEquals(0.0D, ColdSweatThermalMapper.computeDelta(2.2D, TentThermalProfile.ZERO), EPS);
        assertEquals(0.0D, ColdSweatThermalMapper.computeDelta(0.5D, null), EPS);

        assertEquals(-0.8D, ColdSweatThermalMapper.apply(-0.8D, TentThermalProfile.ZERO), EPS);
        assertEquals(2.2D, ColdSweatThermalMapper.apply(2.2D, null), EPS);
    }

    @Test
    void extremeColdWithClosedDoorsAndGroundsheetAttenuatesColdTowardComfortWithoutOvershooting() {
        double freezingAmbient = -0.60D; // -15 °C in Cold Sweat MC units

        TentThermalProfile openNoGroundsheet = TentThermalRules.evaluate(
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
                TentThermalRules.ThermalConfig.DEFAULT
        );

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

        double tempOpen = ColdSweatThermalMapper.apply(freezingAmbient, openNoGroundsheet);
        double tempClosed = ColdSweatThermalMapper.apply(freezingAmbient, closedNoGroundsheet);
        double tempClosedGroundsheet = ColdSweatThermalMapper.apply(freezingAmbient, closedWithGroundsheet);

        assertTrue(tempOpen > freezingAmbient, "Even an open tent provides base shelter against extreme cold");
        assertTrue(tempClosed > tempOpen, "Closing both doors should markedly increase cold insulation");
        assertTrue(tempClosedGroundsheet > tempClosed, "Groundsheet should provide extra insulation from cold ground");
        assertTrue(
                tempClosedGroundsheet <= ColdSweatThermalMapper.DEFAULT_COMFORT_TARGET_MC,
                "Passive cold insulation must pull toward comfort without overheating past the comfort target"
        );
    }

    @Test
    void coldInsulationNeverOverheatsInHotEnvironment() {
        double hotAmbient = 2.00D; // 50 °C desert heat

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

        assertEquals(0.0D, ColdSweatThermalMapper.computeDelta(hotAmbient, coldOnlyProfile), EPS);
        assertEquals(hotAmbient, ColdSweatThermalMapper.apply(hotAmbient, coldOnlyProfile), EPS);
    }

    @Test
    void desertHeatWithShadeAndVentilationCoolsTowardComfortWithoutFreezing() {
        double desertAmbient = 2.00D; // 50 °C in Cold Sweat MC units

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

        TentThermalProfile openVentilated = TentThermalRules.evaluate(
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

        double tempClosed = ColdSweatThermalMapper.apply(desertAmbient, closedShadeOnly);
        double tempOpen = ColdSweatThermalMapper.apply(desertAmbient, openVentilated);

        assertTrue(tempClosed < desertAmbient, "Closed tent canvas should still offer base shade relief");
        assertTrue(tempOpen < tempClosed, "Opening doors for cross-ventilation should cool significantly more");
        assertTrue(
                tempOpen >= ColdSweatThermalMapper.DEFAULT_COMFORT_TARGET_MC,
                "Passive shade/ventilation must not chill below the comfort target"
        );
    }

    @Test
    void heatReliefNeverChillsInColdEnvironment() {
        double coldAmbient = -0.40D;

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

        assertEquals(0.0D, ColdSweatThermalMapper.computeDelta(coldAmbient, heatReliefOnly), EPS);
        assertEquals(coldAmbient, ColdSweatThermalMapper.apply(coldAmbient, heatReliefOnly), EPS);
    }

    @Test
    void lanternWarmsAndSoulLanternCoolsSymmetrically() {
        double comfortAmbient = ColdSweatThermalMapper.DEFAULT_COMFORT_TARGET_MC;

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

        double warmDelta = ColdSweatThermalMapper.computeDelta(comfortAmbient, warmLantern);
        double soulDelta = ColdSweatThermalMapper.computeDelta(comfortAmbient, soulLantern);

        double expectedWarm = TentThermalRules.LANTERN_BASE_DELTA * ColdSweatThermalMapper.ACTIVE_DELTA_MC_SCALE;
        assertEquals(expectedWarm, warmDelta, EPS);
        assertEquals(-expectedWarm, soulDelta, EPS);
        assertTrue(warmDelta > 0.0D);
        assertTrue(soulDelta < 0.0D);
    }

    @Test
    void campfireWarmsWhenDoorOpenAndIsBlockedWhenBothDoorsClosed() {
        double comfortAmbient = ColdSweatThermalMapper.DEFAULT_COMFORT_TARGET_MC;
        double proximity = TentThermalRules.computeCampfireProximity(1.0D, TentThermalRules.DEFAULT_CAMPFIRE_SEARCH_RADIUS);

        TentThermalProfile campfireClosedDoors = TentThermalRules.evaluate(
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

        TentThermalProfile campfirePartialDoor = TentThermalRules.evaluate(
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

        TentThermalProfile campfireOpenDoor = TentThermalRules.evaluate(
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

        TentThermalProfile soulCampfireOpenDoor = TentThermalRules.evaluate(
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

        double closedDelta = ColdSweatThermalMapper.computeDelta(comfortAmbient, campfireClosedDoors);
        double partialDelta = ColdSweatThermalMapper.computeDelta(comfortAmbient, campfirePartialDoor);
        double openDelta = ColdSweatThermalMapper.computeDelta(comfortAmbient, campfireOpenDoor);
        double soulOpenDelta = ColdSweatThermalMapper.computeDelta(comfortAmbient, soulCampfireOpenDoor);

        assertEquals(0.0D, closedDelta, EPS);
        assertTrue(partialDelta > 0.0D);
        assertTrue(openDelta > partialDelta);
        assertEquals(-openDelta, soulOpenDelta, EPS);
    }

    @Test
    void highIntensityScaleCapsPassiveAttenuationAndRespectsCustomHabitableBounds() {
        TentThermalRules.ThermalConfig highScale = new TentThermalRules.ThermalConfig(true, 5, 3.0D);
        TentThermalProfile maxColdProfile = TentThermalRules.evaluate(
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

        double customMin = 0.20D;
        double customMax = 1.20D;
        double customComfort = 0.70D;
        double coldAmbient = -0.30D;

        double adjusted = ColdSweatThermalMapper.apply(coldAmbient, maxColdProfile, customMin, customMax);
        double expected = coldAmbient + (customComfort - coldAmbient) * ColdSweatThermalMapper.MAX_PASSIVE_ATTENUATION;

        assertEquals(expected, adjusted, EPS);
        assertTrue(adjusted < customComfort, "Passive attenuation must remain capped below 100%");
    }

    @Test
    void nonFiniteInputsAndInvertedBoundsAreHandledSafely() {
        TentThermalProfile active = new TentThermalProfile(true, 0.5D, 0.5D, 0.5D, 0.5D, 0.5D, 0.1D, 0.0D);

        assertEquals(0.0D, ColdSweatThermalMapper.computeDelta(Double.NaN, active), EPS);
        assertEquals(0.0D, ColdSweatThermalMapper.computeDelta(Double.POSITIVE_INFINITY, active), EPS);
        assertTrue(Double.isNaN(ColdSweatThermalMapper.apply(Double.NaN, active)));

        assertEquals(
                ColdSweatThermalMapper.DEFAULT_COMFORT_TARGET_MC,
                ColdSweatThermalMapper.resolveComfortTarget(1.8D, 0.4D),
                EPS
        );
        assertEquals(
                ColdSweatThermalMapper.DEFAULT_COMFORT_TARGET_MC,
                ColdSweatThermalMapper.resolveComfortTarget(Double.NaN, 1.5D),
                EPS
        );
    }

    @Test
    void degenerateHabitableBoundsFallBackToDefaultComfortTarget() {
        assertEquals(
                ColdSweatThermalMapper.DEFAULT_COMFORT_TARGET_MC,
                ColdSweatThermalMapper.resolveComfortTarget(0.0D, 0.0D),
                EPS
        );
        assertEquals(
                ColdSweatThermalMapper.DEFAULT_COMFORT_TARGET_MC,
                ColdSweatThermalMapper.resolveComfortTarget(0.75D, 0.75D),
                EPS
        );

        TentThermalProfile closedTent = TentThermalRules.evaluate(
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

        double temperateAmbient = 0.60D;
        assertEquals(
                ColdSweatThermalMapper.apply(temperateAmbient, closedTent),
                ColdSweatThermalMapper.apply(temperateAmbient, closedTent, 0.0D, 0.0D),
                EPS
        );
    }
}
