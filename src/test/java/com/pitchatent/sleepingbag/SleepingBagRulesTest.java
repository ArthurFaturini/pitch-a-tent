package com.pitchatent.sleepingbag;

import com.pitchatent.tent.GroundsheetState;
import net.minecraft.core.Direction;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class SleepingBagRulesTest {
    @Test
    void unrollValidationChecksReplaceabilityFluidsAndGroundSupport() {
        assertEquals(
                SleepingBagRules.PlacementValidation.VALID,
                SleepingBagRules.validateUnroll(true, true, true)
        );
        assertEquals(
                SleepingBagRules.PlacementValidation.FOOT_OBSTRUCTED,
                SleepingBagRules.validateUnroll(false, true, true)
        );
        assertEquals(
                SleepingBagRules.PlacementValidation.FOOT_OBSTRUCTED,
                SleepingBagRules.validateUnroll(true, false, true)
        );
        assertEquals(
                SleepingBagRules.PlacementValidation.FOOT_NO_SUPPORT,
                SleepingBagRules.validateUnroll(true, true, false)
        );
    }

    @Test
    void instantPlacementValidatesHeadBeforeFoot() {
        assertEquals(
                SleepingBagRules.PlacementValidation.VALID,
                SleepingBagRules.validateInstantPlacement(true, true, true, true, true, true)
        );
        assertEquals(
                SleepingBagRules.PlacementValidation.HEAD_OBSTRUCTED,
                SleepingBagRules.validateInstantPlacement(false, true, true, false, true, true)
        );
        assertEquals(
                SleepingBagRules.PlacementValidation.HEAD_NO_SUPPORT,
                SleepingBagRules.validateInstantPlacement(true, true, false, true, true, true)
        );
        assertEquals(
                SleepingBagRules.PlacementValidation.FOOT_OBSTRUCTED,
                SleepingBagRules.validateInstantPlacement(true, true, true, true, false, true)
        );
        assertEquals(
                SleepingBagRules.PlacementValidation.FOOT_NO_SUPPORT,
                SleepingBagRules.validateInstantPlacement(true, true, true, true, true, false)
        );
    }

    @Test
    void sneakActionHonorsPlacementModeEmptyHandAndOccupiedGuards() {
        // TACTILE mode: unrolled -> ROLL_UP, rolled -> PICK_UP
        assertEquals(
                SleepingBagRules.SneakPickupAction.ROLL_UP,
                SleepingBagRules.resolveSneakAction(SleepingBagRules.PlacementMode.TACTILE, SleepingBagPart.HEAD, true, false)
        );
        assertEquals(
                SleepingBagRules.SneakPickupAction.ROLL_UP,
                SleepingBagRules.resolveSneakAction(SleepingBagRules.PlacementMode.TACTILE, SleepingBagPart.FOOT, true, false)
        );
        assertEquals(
                SleepingBagRules.SneakPickupAction.PICK_UP,
                SleepingBagRules.resolveSneakAction(SleepingBagRules.PlacementMode.TACTILE, SleepingBagPart.ROLLED, true, false)
        );

        // INSTANT mode: unrolled -> PICK_UP directly
        assertEquals(
                SleepingBagRules.SneakPickupAction.PICK_UP,
                SleepingBagRules.resolveSneakAction(SleepingBagRules.PlacementMode.INSTANT, SleepingBagPart.HEAD, true, false)
        );
        assertEquals(
                SleepingBagRules.SneakPickupAction.PICK_UP,
                SleepingBagRules.resolveSneakAction(SleepingBagRules.PlacementMode.INSTANT, SleepingBagPart.FOOT, true, false)
        );

        // Guards: non-empty hand or occupied always returns NONE
        assertEquals(
                SleepingBagRules.SneakPickupAction.NONE,
                SleepingBagRules.resolveSneakAction(SleepingBagRules.PlacementMode.TACTILE, SleepingBagPart.HEAD, false, false)
        );
        assertEquals(
                SleepingBagRules.SneakPickupAction.NONE,
                SleepingBagRules.resolveSneakAction(SleepingBagRules.PlacementMode.TACTILE, SleepingBagPart.HEAD, true, true)
        );
        assertEquals(
                SleepingBagRules.SneakPickupAction.NONE,
                SleepingBagRules.resolveSneakAction(SleepingBagRules.PlacementMode.INSTANT, SleepingBagPart.FOOT, true, true)
        );
    }

    @Test
    void bedFacingFootDirectionAndDisplacementGuardAreConsistent() {
        for (Direction lookDir : new Direction[]{Direction.NORTH, Direction.SOUTH, Direction.EAST, Direction.WEST}) {
            Direction bedFacing = SleepingBagRules.computeBedFacingForUnroll(lookDir);
            assertEquals(lookDir.getOpposite(), bedFacing);
            assertEquals(lookDir, SleepingBagRules.computeFootDirection(bedFacing));
        }

        // Exact anchor is never displaced; pushed far away or NaN is displaced
        assertFalse(SleepingBagRules.isDisplacedFromAnchor(10.5, 64.14, -3.5, 10.5, 64.14, -3.5));
        assertFalse(SleepingBagRules.isDisplacedFromAnchor(10.7, 64.14, -3.5, 10.5, 64.14, -3.5));
        assertTrue(SleepingBagRules.isDisplacedFromAnchor(11.4, 64.14, -3.5, 10.5, 64.14, -3.5));
        assertTrue(SleepingBagRules.isDisplacedFromAnchor(Double.NaN, 64.14, -3.5, 10.5, 64.14, -3.5));

        // Vanilla sleepDirectionToRotation parity for Cozy Rest Mode alignment
        assertEquals(90.0F, SleepingBagRules.sleepDirectionToBodyYaw(Direction.SOUTH));
        assertEquals(0.0F, SleepingBagRules.sleepDirectionToBodyYaw(Direction.WEST));
        assertEquals(270.0F, SleepingBagRules.sleepDirectionToBodyYaw(Direction.NORTH));
        assertEquals(180.0F, SleepingBagRules.sleepDirectionToBodyYaw(Direction.EAST));
    }

    @Test
    void vanillaSleepCameraClearsLyingHeadAndHatLayerOnBothTiers() {
        // Player head+hat top while lying sits at lyingRenderY + 0.28125; vanilla Camera#setup adds +0.30 above eyeHeight.
        for (SleepingBagTier tier : SleepingBagTier.values()) {
            double headHatTop = tier.getLyingRenderY() + 0.28125D;
            double cameraY = tier.getVanillaSleepEyeHeight() + 0.30D;
            assertTrue(cameraY - headHatTop >= 0.20D,
                    "Vanilla sleep first-person camera must clear head+hat layer cleanly for tier " + tier);
        }
    }

    @Test
    void sleepingBagColorRoundTripsNaturalAndAllSixteenDyeColors() {
        assertEquals(17, SleepingBagColor.values().length);
        assertEquals(SleepingBagColor.NATURAL, SleepingBagColor.fromDyeColor(null));
        assertNull(SleepingBagColor.NATURAL.toDyeColor());
        assertEquals(SleepingBagColor.NATURAL, SleepingBagColor.fromName("unknown"));
        assertEquals(SleepingBagColor.NATURAL, SleepingBagColor.fromName(null));

        for (String colorName : GroundsheetState.VALID_COLOR_NAMES) {
            SleepingBagColor mapped = SleepingBagColor.fromName(colorName);
            assertNotEquals(SleepingBagColor.NATURAL, mapped, "Expected dyed enum for " + colorName);
            assertEquals(colorName, mapped.getSerializedName());
        }
    }
}
