package com.pitchatent.thermal;

import com.pitchatent.compat.coldsweat.ColdSweatThermalMapper;
import com.pitchatent.compat.lso.LsoThermalMapper;
import com.pitchatent.compat.tan.TanThermalMapper;
import com.pitchatent.sleepingbag.SleepingBagRules;
import com.pitchatent.tent.TentDoorState;
import com.pitchatent.tent.TentGeometry;
import com.pitchatent.tent.TentStage;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class TentThermalRulesTest {
    private static final double EPS = 1e-6D;

    @Test
    void incompleteTentStagesAlwaysReturnZeroProfile() {
        for (TentStage stage : TentStage.values()) {
            if (stage == TentStage.COMPLETE) {
                continue;
            }
            TentThermalRules.ThermalInput input = new TentThermalRules.ThermalInput(
                    stage,
                    TentDoorState.CLOSED,
                    TentDoorState.CLOSED,
                    true,
                    true,
                    false,
                    1.0D,
                    0.0D
            );
            TentThermalProfile profile = TentThermalRules.evaluate(input, TentThermalRules.ThermalConfig.DEFAULT);
            assertEquals(TentThermalProfile.ZERO, profile, "Expected ZERO for stage " + stage);
            assertTrue(profile.isNeutral());
            assertEquals(0.0D, profile.netThermalDelta(), EPS);
        }
    }

    @Test
    void doorStatesBalanceColdInsulationHeatRetentionAndHeatShadeRelief() {
        TentThermalProfile closed = TentThermalRules.evaluate(
                completeInput(TentDoorState.CLOSED, TentDoorState.CLOSED, false, false, false, 0.0D, 0.0D),
                TentThermalRules.ThermalConfig.DEFAULT
        );
        TentThermalProfile partial = TentThermalRules.evaluate(
                completeInput(TentDoorState.PARTIAL, TentDoorState.PARTIAL, false, false, false, 0.0D, 0.0D),
                TentThermalRules.ThermalConfig.DEFAULT
        );
        TentThermalProfile open = TentThermalRules.evaluate(
                completeInput(TentDoorState.OPEN, TentDoorState.OPEN, false, false, false, 0.0D, 0.0D),
                TentThermalRules.ThermalConfig.DEFAULT
        );

        assertTrue(closed.active());
        assertTrue(partial.active());
        assertTrue(open.active());

        // Closed doors maximize cold insulation and heat retention
        assertTrue(closed.coldInsulation() > partial.coldInsulation());
        assertTrue(partial.coldInsulation() > open.coldInsulation());
        assertTrue(closed.heatRetention() > partial.heatRetention());
        assertTrue(partial.heatRetention() > open.heatRetention());

        // Open / partial doors maximize ventilation and shade/heat relief
        assertEquals(0.0D, closed.ventilation(), EPS);
        assertEquals(0.5D, partial.ventilation(), EPS);
        assertEquals(1.0D, open.ventilation(), EPS);
        assertTrue(open.heatRelief() > partial.heatRelief());
        assertTrue(partial.heatRelief() > closed.heatRelief());
        assertTrue(closed.heatRelief() > 0.0D, "Even closed tents still provide overhead shade");
    }

    @Test
    void groundsheetAddsColdInsulationBonus() {
        TentThermalProfile withoutSheet = TentThermalRules.evaluate(
                completeInput(TentDoorState.CLOSED, TentDoorState.CLOSED, false, false, false, 0.0D, 0.0D),
                TentThermalRules.ThermalConfig.DEFAULT
        );
        TentThermalProfile withSheet = TentThermalRules.evaluate(
                completeInput(TentDoorState.CLOSED, TentDoorState.CLOSED, true, false, false, 0.0D, 0.0D),
                TentThermalRules.ThermalConfig.DEFAULT
        );

        assertEquals(
                TentThermalRules.GROUNDSHEET_COLD_BONUS,
                withSheet.coldInsulation() - withoutSheet.coldInsulation(),
                EPS
        );
        assertEquals(withoutSheet.heatRelief(), withSheet.heatRelief(), EPS);
    }

    @Test
    void ridgeLanternWarmsAndSoulLanternCoolsScaledByRetention() {
        TentThermalProfile warmClosed = TentThermalRules.evaluate(
                completeInput(TentDoorState.CLOSED, TentDoorState.CLOSED, false, true, false, 0.0D, 0.0D),
                TentThermalRules.ThermalConfig.DEFAULT
        );
        TentThermalProfile warmOpen = TentThermalRules.evaluate(
                completeInput(TentDoorState.OPEN, TentDoorState.OPEN, false, true, false, 0.0D, 0.0D),
                TentThermalRules.ThermalConfig.DEFAULT
        );
        TentThermalProfile soulClosed = TentThermalRules.evaluate(
                completeInput(TentDoorState.CLOSED, TentDoorState.CLOSED, false, false, true, 0.0D, 0.0D),
                TentThermalRules.ThermalConfig.DEFAULT
        );
        TentThermalProfile bothLanterns = TentThermalRules.evaluate(
                completeInput(TentDoorState.CLOSED, TentDoorState.CLOSED, false, true, true, 0.0D, 0.0D),
                TentThermalRules.ThermalConfig.DEFAULT
        );

        assertTrue(warmClosed.lanternDelta() > 0.0D);
        assertTrue(warmOpen.lanternDelta() > 0.0D);
        assertTrue(warmClosed.lanternDelta() > warmOpen.lanternDelta(), "Closed doors must retain more lantern warmth");
        assertEquals(-warmClosed.lanternDelta(), soulClosed.lanternDelta(), EPS);
        assertEquals(0.0D, bothLanterns.lanternDelta(), EPS);
    }

    @Test
    void campfireBlockedWhenBothDoorsClosedAndActiveWhenPartialOrOpen() {
        TentThermalProfile bothClosed = TentThermalRules.evaluate(
                completeInput(TentDoorState.CLOSED, TentDoorState.CLOSED, false, false, false, 1.0D, 0.0D),
                TentThermalRules.ThermalConfig.DEFAULT
        );
        TentThermalProfile onePartial = TentThermalRules.evaluate(
                completeInput(TentDoorState.PARTIAL, TentDoorState.CLOSED, false, false, false, 1.0D, 0.0D),
                TentThermalRules.ThermalConfig.DEFAULT
        );
        TentThermalProfile oneOpen = TentThermalRules.evaluate(
                completeInput(TentDoorState.OPEN, TentDoorState.CLOSED, false, false, false, 1.0D, 0.0D),
                TentThermalRules.ThermalConfig.DEFAULT
        );
        TentThermalProfile openAndPartial = TentThermalRules.evaluate(
                completeInput(TentDoorState.PARTIAL, TentDoorState.OPEN, false, false, false, 1.0D, 0.0D),
                TentThermalRules.ThermalConfig.DEFAULT
        );

        assertEquals(0.0D, bothClosed.campfireIntake(), EPS);
        assertEquals(0.0D, bothClosed.campfireDelta(), EPS);

        assertEquals(TentThermalRules.CAMPFIRE_PARTIAL_DOOR_INTAKE, onePartial.campfireIntake(), EPS);
        assertEquals(TentThermalRules.CAMPFIRE_BASE_DELTA * 0.60D, onePartial.campfireDelta(), EPS);

        assertEquals(TentThermalRules.CAMPFIRE_OPEN_DOOR_INTAKE, oneOpen.campfireIntake(), EPS);
        assertEquals(TentThermalRules.CAMPFIRE_BASE_DELTA, oneOpen.campfireDelta(), EPS);

        assertEquals(TentThermalRules.CAMPFIRE_OPEN_DOOR_INTAKE, openAndPartial.campfireIntake(), EPS);
        assertEquals(oneOpen.campfireDelta(), openAndPartial.campfireDelta(), EPS);
    }

    @Test
    void soulCampfireCoolsSymmetricallyWithSameDoorRules() {
        TentThermalProfile closed = TentThermalRules.evaluate(
                completeInput(TentDoorState.CLOSED, TentDoorState.CLOSED, false, false, false, 0.0D, 0.8D),
                TentThermalRules.ThermalConfig.DEFAULT
        );
        TentThermalProfile partial = TentThermalRules.evaluate(
                completeInput(TentDoorState.CLOSED, TentDoorState.PARTIAL, false, false, false, 0.0D, 0.8D),
                TentThermalRules.ThermalConfig.DEFAULT
        );
        TentThermalProfile open = TentThermalRules.evaluate(
                completeInput(TentDoorState.CLOSED, TentDoorState.OPEN, false, false, false, 0.0D, 0.8D),
                TentThermalRules.ThermalConfig.DEFAULT
        );
        TentThermalProfile warmOpen = TentThermalRules.evaluate(
                completeInput(TentDoorState.CLOSED, TentDoorState.OPEN, false, false, false, 0.8D, 0.0D),
                TentThermalRules.ThermalConfig.DEFAULT
        );

        assertEquals(0.0D, closed.campfireDelta(), EPS);
        assertTrue(partial.campfireDelta() < 0.0D);
        assertTrue(open.campfireDelta() < partial.campfireDelta());
        assertEquals(-warmOpen.campfireDelta(), open.campfireDelta(), EPS);
    }

    @Test
    void configEnabledFlagAndIntensityScaleAndClampsWorkSafely() {
        TentThermalRules.ThermalInput input = completeInput(
                TentDoorState.OPEN, TentDoorState.CLOSED, true, true, false, 0.75D, 0.0D
        );

        // Disabled -> ZERO
        TentThermalProfile disabled = TentThermalRules.evaluate(
                input,
                new TentThermalRules.ThermalConfig(false, 5, 1.0D)
        );
        assertEquals(TentThermalProfile.ZERO, disabled);

        // Scale 0.0 -> ZERO
        TentThermalProfile zeroScale = TentThermalRules.evaluate(
                input,
                new TentThermalRules.ThermalConfig(true, 5, 0.0D)
        );
        assertEquals(TentThermalProfile.ZERO, zeroScale);

        // Scale 2.0 doubles all scaled outputs cleanly
        TentThermalProfile base = TentThermalRules.evaluate(
                input,
                new TentThermalRules.ThermalConfig(true, 5, 1.0D)
        );
        TentThermalProfile doubled = TentThermalRules.evaluate(
                input,
                new TentThermalRules.ThermalConfig(true, 5, 2.0D)
        );
        assertEquals(base.coldInsulation() * 2.0D, doubled.coldInsulation(), EPS);
        assertEquals(base.heatRelief() * 2.0D, doubled.heatRelief(), EPS);
        assertEquals(base.lanternDelta() * 2.0D, doubled.lanternDelta(), EPS);
        assertEquals(base.campfireDelta() * 2.0D, doubled.campfireDelta(), EPS);
        assertEquals(base.netThermalDelta() * 2.0D, doubled.netThermalDelta(), EPS);

        // Clamping checks
        assertEquals(TentThermalRules.MIN_CAMPFIRE_SEARCH_RADIUS, TentThermalRules.clampCampfireSearchRadius(-3));
        assertEquals(TentThermalRules.MAX_CAMPFIRE_SEARCH_RADIUS, TentThermalRules.clampCampfireSearchRadius(99));
        assertEquals(TentThermalRules.MIN_INTENSITY_SCALE, TentThermalRules.clampIntensityScale(-1.5D), EPS);
        assertEquals(TentThermalRules.MAX_INTENSITY_SCALE, TentThermalRules.clampIntensityScale(12.0D), EPS);
        assertEquals(TentThermalRules.DEFAULT_INTENSITY_SCALE, TentThermalRules.clampIntensityScale(Double.NaN), EPS);
    }

    @Test
    void campfireProximityDecreasesWithDistanceAndDropsOutsideRadius() {
        double near = TentThermalRules.computeCampfireProximity(1.0D, 5);
        double mid = TentThermalRules.computeCampfireProximity(3.0D, 5);
        double edge = TentThermalRules.computeCampfireProximity(5.0D, 5);
        double outside = TentThermalRules.computeCampfireProximity(5.01D, 5);

        assertTrue(near > mid);
        assertTrue(mid > edge);
        assertTrue(edge > 0.0D);
        assertEquals(0.0D, outside, EPS);
        assertEquals(0.0D, TentThermalRules.computeCampfireProximity(-1.0D, 5), EPS);
        assertEquals(0.0D, TentThermalRules.computeCampfireProximity(Double.NaN, 5), EPS);
    }

    @Test
    void interiorContainmentAcceptsInsideAndRejectsRoofAndExteriorAcrossAllFacings() {
        BlockPos corePos = new BlockPos(100, 64, -40);
        for (Direction facing : Direction.Plane.HORIZONTAL) {
            Direction forward = TentGeometry.sanitizeFacing(facing);
            Direction right = forward.getClockWise();

            // Center of interior floor (local x=0, y=0, z=1.5) -> inside
            Vec3 insideCenter = new Vec3(
                    corePos.getX() + 0.5D + forward.getStepX() * 1.5D,
                    corePos.getY(),
                    corePos.getZ() + 0.5D + forward.getStepZ() * 1.5D
            );
            Vec3 localCenter = TentGeometry.toLocalCoords(corePos, facing, insideCenter);
            assertTrue(TentThermalRules.isLocalPointInsideInterior(localCenter.x, localCenter.y, localCenter.z));

            // Side interior on a bed (local x=1.0, y=0.5625, z=1.2) -> inside
            Vec3 insideBed = new Vec3(
                    corePos.getX() + 0.5D + right.getStepX() * 1.0D + forward.getStepX() * 1.2D,
                    corePos.getY() + 0.5625D,
                    corePos.getZ() + 0.5D + right.getStepZ() * 1.0D + forward.getStepZ() * 1.2D
            );
            Vec3 localBed = TentGeometry.toLocalCoords(corePos, facing, insideBed);
            assertTrue(TentThermalRules.isLocalPointInsideInterior(localBed.x, localBed.y, localBed.z));

            // Inside directly behind front door (localZ=0.15) and back door (localZ=2.85) -> inside
            assertTrue(TentThermalRules.isLocalPointInsideInterior(0.0D, 0.0D, 0.15D));
            assertTrue(TentThermalRules.isLocalPointInsideInterior(0.5D, 0.0D, 2.85D));

            // Standing on sunken sturdy blocks (mud / soul_sand at localY=-0.125, dirt_path at -0.0625) -> inside
            assertTrue(TentThermalRules.isLocalPointInsideInterior(0.0D, -0.125D, 1.5D));
            assertTrue(TentThermalRules.isLocalPointInsideInterior(0.0D, -0.01D, 1.5D));
            assertFalse(TentThermalRules.isLocalPointInsideInterior(0.0D, -0.20D, 1.5D));

            // Standing on top of the ridge (local x=0, y=2.0, z=1.5) -> outside
            assertFalse(TentThermalRules.isLocalPointInsideInterior(localCenter.x, 2.0D, localCenter.z));

            // Standing on top of the upper sloped roof step (local x=0.75, y=1.8125, z=1.5) -> outside
            assertFalse(TentThermalRules.isLocalPointInsideInterior(0.75D, 1.8125D, 1.5D));

            // Standing on top of the lower outer roof step (local x=1.05, y=1.4375, z=1.5) -> outside (REV-001)
            assertFalse(TentThermalRules.isLocalPointInsideInterior(1.05D, 1.4375D, 1.5D));

            // Resting on top edge of the outer sidewall (local x=1.5, y=0.625, z=1.5) -> outside (REV-001)
            assertFalse(TentThermalRules.isLocalPointInsideInterior(1.5D, 0.625D, 1.5D));

            // Outside beside the sidewall (local x=2.0, y=0, z=1.5) -> outside
            assertFalse(TentThermalRules.isLocalPointInsideInterior(2.0D, 0.0D, 1.5D));

            // On or outside the front/back door planes (localZ=0.0 and localZ=3.0) -> outside (REV-003)
            assertFalse(TentThermalRules.isLocalPointInsideInterior(0.0D, 0.0D, 0.0D));
            assertFalse(TentThermalRules.isLocalPointInsideInterior(0.0D, 0.0D, 3.0D));
        }
    }

    @Test
    void perimeterDistanceAllowsMinRadiusCampfiresRightOutsideDoors() {
        // Campfire 1 block outside front door (localX=0, localZ=-1) -> distance 1.0, reachable even at radius=1
        double frontDoorDist = TentThermalRules.computeHorizontalDistanceToBox(
                0.0D, -1.0D,
                -TentThermalRules.PERIMETER_HALF_WIDTH_X, TentThermalRules.PERIMETER_HALF_WIDTH_X,
                TentThermalRules.PERIMETER_MIN_Z, TentThermalRules.PERIMETER_MAX_Z
        );
        assertEquals(1.0D, frontDoorDist, EPS);
        assertTrue(TentThermalRules.computeCampfireProximity(frontDoorDist, 1) > 0.0D);

        // Campfire 1 block outside back door (localX=0, localZ=4) -> distance 1.0, reachable at radius=1
        double backDoorDist = TentThermalRules.computeHorizontalDistanceToBox(
                0.0D, 4.0D,
                -TentThermalRules.PERIMETER_HALF_WIDTH_X, TentThermalRules.PERIMETER_HALF_WIDTH_X,
                TentThermalRules.PERIMETER_MIN_Z, TentThermalRules.PERIMETER_MAX_Z
        );
        assertEquals(1.0D, backDoorDist, EPS);
        assertTrue(TentThermalRules.computeCampfireProximity(backDoorDist, 1) > 0.0D);
    }

    @Test
    void sleepingBagThermalRulesDistinguishBasicInsulatedAndThirdPartySynergy() {
        TentThermalRules.ThermalConfig cfg = TentThermalRules.ThermalConfig.DEFAULT;
        TentThermalProfile closedTent = TentThermalRules.evaluate(
                completeInput(TentDoorState.CLOSED, TentDoorState.CLOSED, true, false, false, 0.0D, 0.0D),
                cfg
        );

        // Basic sleeping bag grants zero thermal bonus indoors or outdoors
        TentThermalProfile basicIndoor = TentThermalRules.applySleepingBag(
                closedTent,
                TentThermalRules.SleepingBagThermalState.BASIC,
                cfg,
                SleepingBagRules.DEFAULT_INSULATED_COLD_BONUS,
                SleepingBagRules.DEFAULT_THIRD_PARTY_TENT_SYNERGY
        );
        TentThermalProfile basicOutdoor = TentThermalRules.applySleepingBag(
                TentThermalProfile.ZERO,
                TentThermalRules.SleepingBagThermalState.BASIC,
                cfg,
                SleepingBagRules.DEFAULT_INSULATED_COLD_BONUS,
                SleepingBagRules.DEFAULT_THIRD_PARTY_TENT_SYNERGY
        );
        assertEquals(closedTent.coldInsulation(), basicIndoor.coldInsulation(), EPS);
        assertEquals(TentThermalProfile.ZERO, basicOutdoor);

        // Insulated sleeping bag grants outdoor cold relief AND stronger bonus inside a complete tent
        TentThermalProfile insulatedOutdoor = TentThermalRules.applySleepingBag(
                TentThermalProfile.ZERO,
                TentThermalRules.SleepingBagThermalState.INSULATED,
                cfg,
                SleepingBagRules.DEFAULT_INSULATED_COLD_BONUS,
                SleepingBagRules.DEFAULT_THIRD_PARTY_TENT_SYNERGY
        );
        TentThermalProfile insulatedIndoor = TentThermalRules.applySleepingBag(
                closedTent,
                TentThermalRules.SleepingBagThermalState.INSULATED,
                cfg,
                SleepingBagRules.DEFAULT_INSULATED_COLD_BONUS,
                SleepingBagRules.DEFAULT_THIRD_PARTY_TENT_SYNERGY
        );
        assertTrue(insulatedOutdoor.active());
        assertEquals(
                SleepingBagRules.DEFAULT_INSULATED_COLD_BONUS * SleepingBagRules.OUTDOOR_INSULATED_COLD_RATIO,
                insulatedOutdoor.coldInsulation(),
                EPS
        );
        assertEquals(0.0D, insulatedOutdoor.heatRelief(), EPS);
        assertEquals(
                closedTent.coldInsulation() + SleepingBagRules.DEFAULT_INSULATED_COLD_BONUS,
                insulatedIndoor.coldInsulation(),
                EPS
        );
        assertTrue(insulatedIndoor.coldInsulation() > closedTent.coldInsulation());
        assertTrue(insulatedIndoor.coldInsulation() - closedTent.coldInsulation() > insulatedOutdoor.coldInsulation());

        // Third-party #pitchatent:sleeping_bags tag grants tent synergy ONLY inside a complete tent
        TentThermalProfile thirdPartyOutdoor = TentThermalRules.applySleepingBag(
                TentThermalProfile.ZERO,
                TentThermalRules.SleepingBagThermalState.THIRD_PARTY_TAG,
                cfg,
                SleepingBagRules.DEFAULT_INSULATED_COLD_BONUS,
                SleepingBagRules.DEFAULT_THIRD_PARTY_TENT_SYNERGY
        );
        TentThermalProfile thirdPartyIndoor = TentThermalRules.applySleepingBag(
                closedTent,
                TentThermalRules.SleepingBagThermalState.THIRD_PARTY_TAG,
                cfg,
                SleepingBagRules.DEFAULT_INSULATED_COLD_BONUS,
                SleepingBagRules.DEFAULT_THIRD_PARTY_TENT_SYNERGY
        );
        assertEquals(TentThermalProfile.ZERO, thirdPartyOutdoor);
        assertEquals(
                closedTent.coldInsulation() + SleepingBagRules.DEFAULT_THIRD_PARTY_TENT_SYNERGY,
                thirdPartyIndoor.coldInsulation(),
                EPS
        );

        // Verify Cold Sweat, Tough As Nails, and Legendary Survival Overhaul mappers all respond to Insulated bag
        assertTrue(ColdSweatThermalMapper.computeDelta(-0.4D, insulatedOutdoor) > 0.0D);
        assertTrue(ColdSweatThermalMapper.computeDelta(-0.4D, insulatedIndoor)
                > ColdSweatThermalMapper.computeDelta(-0.4D, closedTent));
        assertEquals(TanThermalMapper.LEVEL_COLD, TanThermalMapper.applyOrdinal(TanThermalMapper.LEVEL_ICY, insulatedOutdoor));
        assertTrue(LsoThermalMapper.computePassiveDelta(5.0F, insulatedOutdoor) > 0.0F);
        assertTrue(LsoThermalMapper.computePassiveDelta(5.0F, insulatedIndoor)
                > LsoThermalMapper.computePassiveDelta(5.0F, closedTent));
    }

    private static TentThermalRules.ThermalInput completeInput(
            TentDoorState frontDoor,
            TentDoorState backDoor,
            boolean hasGroundsheet,
            boolean hasWarmLantern,
            boolean hasSoulLantern,
            double warmCampfireProximity,
            double soulCampfireProximity
    ) {
        return new TentThermalRules.ThermalInput(
                TentStage.COMPLETE,
                frontDoor,
                backDoor,
                hasGroundsheet,
                hasWarmLantern,
                hasSoulLantern,
                warmCampfireProximity,
                soulCampfireProximity
        );
    }
}
