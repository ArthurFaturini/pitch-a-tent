package com.pitchatent.compat.lso;

import com.pitchatent.tent.TentDoorState;
import com.pitchatent.tent.TentStage;
import com.pitchatent.thermal.TentThermalProfile;
import com.pitchatent.thermal.TentThermalRules;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class LsoThermalMapperTest {
    private static final float EPS = 1.0E-4F;

    @Test
    void zeroProfileAndNullProfileReturnZeroDeltaAndUnchangedTemp() {
        assertEquals(0.0F, LsoThermalMapper.computeDelta(4.0F, TentThermalProfile.ZERO), EPS);
        assertEquals(0.0F, LsoThermalMapper.computeDelta(36.0F, TentThermalProfile.ZERO), EPS);
        assertEquals(0.0F, LsoThermalMapper.computeDelta(10.0F, null), EPS);

        assertEquals(4.0F, LsoThermalMapper.apply(4.0F, TentThermalProfile.ZERO), EPS);
        assertEquals(36.0F, LsoThermalMapper.apply(36.0F, null), EPS);
    }

    @Test
    void extremeColdWithClosedDoorsAndGroundsheetAttenuatesTowardComfortWithoutOvershooting() {
        float frostbiteAmbient = 2.0F; // severe FROSTBITE (< 7.5 in LSO)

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

        float tempOpen = LsoThermalMapper.apply(frostbiteAmbient, openNoGroundsheet);
        float tempClosed = LsoThermalMapper.apply(frostbiteAmbient, closedNoGroundsheet);
        float tempClosedGroundsheet = LsoThermalMapper.apply(frostbiteAmbient, closedWithGroundsheet);

        assertTrue(tempOpen > frostbiteAmbient, "Even an open tent provides base shelter against frostbite");
        assertTrue(tempClosed > tempOpen, "Closing doors should markedly increase cold insulation");
        assertTrue(tempClosedGroundsheet > tempClosed, "Groundsheet should add extra ground insulation");
        assertTrue(
                tempClosedGroundsheet <= LsoThermalMapper.COMFORT_TARGET,
                "Passive cold insulation must pull toward NORMAL (20.0) without overshooting"
        );
    }

    @Test
    void coldInsulationNeverOverheatsInHotEnvironment() {
        float desertAmbient = 36.0F;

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

        assertEquals(0.0F, LsoThermalMapper.computeDelta(desertAmbient, coldOnlyProfile), EPS);
        assertEquals(desertAmbient, LsoThermalMapper.apply(desertAmbient, coldOnlyProfile), EPS);
    }

    @Test
    void desertHeatWithShadeAndVentilationCoolsTowardComfortWithoutFreezing() {
        float desertAmbient = 38.0F; // severe HEAT_STROKE (>= 32.5 in LSO)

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

        float tempClosed = LsoThermalMapper.apply(desertAmbient, closedShadeOnly);
        float tempOpen = LsoThermalMapper.apply(desertAmbient, openVentilated);

        assertTrue(tempClosed < desertAmbient, "Closed canvas should still provide base shade relief");
        assertTrue(tempOpen < tempClosed, "Opening doors for ventilation should cool significantly more");
        assertTrue(
                tempOpen >= LsoThermalMapper.COMFORT_TARGET,
                "Passive shade/ventilation must not chill below NORMAL (20.0)"
        );
    }

    @Test
    void heatReliefNeverChillsInColdEnvironment() {
        float coldAmbient = 6.0F;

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

        assertEquals(0.0F, LsoThermalMapper.computeDelta(coldAmbient, heatReliefOnly), EPS);
        assertEquals(coldAmbient, LsoThermalMapper.apply(coldAmbient, heatReliefOnly), EPS);
    }

    @Test
    void lanternWarmsAndSoulLanternCoolsSymmetrically() {
        float comfortAmbient = LsoThermalMapper.COMFORT_TARGET;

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

        float warmActive = LsoThermalMapper.computeActiveDelta(warmLantern);
        float soulActive = LsoThermalMapper.computeActiveDelta(soulLantern);
        float warmDelta = LsoThermalMapper.computeDelta(comfortAmbient, warmLantern);
        float soulDelta = LsoThermalMapper.computeDelta(comfortAmbient, soulLantern);

        float expectedWarmActive = (float) (TentThermalRules.LANTERN_BASE_DELTA * LsoThermalMapper.ACTIVE_DELTA_SCALE);
        assertEquals(expectedWarmActive, warmActive, EPS);
        assertEquals(-expectedWarmActive, soulActive, EPS);
        assertTrue(warmDelta > 0.0F, "Two-pass warm lantern delta at NORMAL must remain positive");
        assertTrue(soulDelta < 0.0F, "Two-pass soul lantern delta at NORMAL must remain negative");
    }

    @Test
    void campfireBlockedWhenDoorsClosedAndScalesWithPartialAndOpenDoor() {
        float comfortAmbient = LsoThermalMapper.COMFORT_TARGET;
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

        float closedActive = LsoThermalMapper.computeActiveDelta(campfireClosed);
        float partialActive = LsoThermalMapper.computeActiveDelta(campfirePartial);
        float openActive = LsoThermalMapper.computeActiveDelta(campfireOpen);
        float soulOpenActive = LsoThermalMapper.computeActiveDelta(soulCampfireOpen);

        assertEquals(0.0F, closedActive, EPS);
        assertTrue(partialActive > 0.0F);
        assertTrue(openActive > partialActive);
        assertEquals(-openActive, soulOpenActive, EPS);

        // Two-pass safety check with LSO's native +10.0 campfire BlockModifier in a temperate biome (20.0 -> 30.0):
        // tent active + passive shelter must remain below HEAT_STROKE (32.5)
        float temperateWithLsoCampfire = LsoThermalMapper.apply(comfortAmbient + 10.0F, campfireOpen);
        assertTrue(
                temperateWithLsoCampfire < 32.5F,
                "Combined LSO BlockModifier (+10.0) and tent campfire delta must stay below HEAT_STROKE (32.5)"
        );
    }

    @Test
    void passiveDeltaRespectsResistanceInvariantAndNeverInvertsSignPastComfortTarget() {
        TentThermalRules.ThermalConfig highScale = new TentThermalRules.ThermalConfig(true, 5, 3.0D);

        TentThermalProfile highHeatShelter = TentThermalRules.evaluate(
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

        // Passive pass alone must ignore active lantern/campfire delta so LSO's currentResistance invariant holds
        TentThermalProfile closedWithCampfire = TentThermalRules.evaluate(
                new TentThermalRules.ThermalInput(
                        TentStage.COMPLETE,
                        TentDoorState.OPEN,
                        TentDoorState.CLOSED,
                        false,
                        true,
                        false,
                        1.0D,
                        0.0D
                ),
                TentThermalRules.ThermalConfig.DEFAULT
        );
        float passiveOnlyAt16 = LsoThermalMapper.computePassiveDelta(16.0F, 0.0F, closedWithCampfire);
        assertTrue(passiveOnlyAt16 > 0.0F && (16.0F + passiveOnlyAt16) <= LsoThermalMapper.COMFORT_TARGET,
                "DynamicModifierBase passive pass must strictly move toward 20.0 without injecting active delta");

        // Desert ambient 35.0 with prior armor resistance -12.0 -> effective 23.0 (only 3.0 above NORMAL)
        float resultWithPriorResistance = LsoThermalMapper.apply(35.0F, -12.0F, highHeatShelter);
        assertTrue(resultWithPriorResistance < 23.0F, "Tent shade should still cool remaining heat excess");
        assertTrue(
                resultWithPriorResistance >= LsoThermalMapper.COMFORT_TARGET,
                "Combined prior resistance and passive tent relief must never invert sign below NORMAL (20.0)"
        );

        // If prior resistance already neutralized ambient temperature to NORMAL, passive delta is zero
        assertEquals(0.0F, LsoThermalMapper.computePassiveDelta(35.0F, -15.0F, highHeatShelter), EPS);

        // Non-finite inputs must safely produce zero delta
        assertEquals(0.0F, LsoThermalMapper.computeDelta(Float.NaN, 0.0F, highHeatShelter), EPS);
        assertEquals(0.0F, LsoThermalMapper.computeDelta(10.0F, Float.POSITIVE_INFINITY, highHeatShelter), EPS);
    }
}
