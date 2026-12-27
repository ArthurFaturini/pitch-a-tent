package com.pitchatent.tent;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class TentProtectionRulesTest {
    @Test
    void blocksExternalMobMeleeThroughSidewallsRoofCornersAndClosedDoors() {
        // Mob outside left canvas wall attacking player inside
        assertTrue(TentProtectionRules.shouldBlockExternalMeleeAttack(
                -1.9, 0.8, 1.5,
                -0.8, 0.8, 1.5,
                TentDoorState.OPEN, TentDoorState.OPEN
        ));

        // Mob outside right canvas wall attacking player inside
        assertTrue(TentProtectionRules.shouldBlockExternalMeleeAttack(
                1.9, 0.8, 1.5,
                0.8, 0.8, 1.5,
                TentDoorState.OPEN, TentDoorState.OPEN
        ));

        // Mob outside a CLOSED front door
        assertTrue(TentProtectionRules.shouldBlockExternalMeleeAttack(
                0.0, 0.8, -0.5,
                0.0, 0.8, 0.8,
                TentDoorState.CLOSED, TentDoorState.OPEN
        ));

        // Mob outside a CLOSED rear door
        assertTrue(TentProtectionRules.shouldBlockExternalMeleeAttack(
                0.0, 0.8, 3.6,
                0.0, 0.8, 2.2,
                TentDoorState.OPEN, TentDoorState.CLOSED
        ));

        // Mob reaching diagonally through front-left corner canvas (misses doorway opening)
        assertTrue(TentProtectionRules.shouldBlockExternalMeleeAttack(
                -2.0, 0.8, -0.3,
                -1.2, 0.8, 1.5,
                TentDoorState.OPEN, TentDoorState.OPEN
        ));

        // Mob standing on top of the tent roof attacking downward
        assertTrue(TentProtectionRules.shouldBlockExternalMeleeAttack(
                0.0, 2.4, 1.5,
                0.0, 0.9, 1.5,
                TentDoorState.OPEN, TentDoorState.OPEN
        ));
    }

    @Test
    void allowsMeleeWhenMobIsInsideOrReachingThroughOpenOrPartialDoor() {
        // Mob inside the tent interior
        assertFalse(TentProtectionRules.shouldBlockExternalMeleeAttack(
                0.2, 0.8, 1.0,
                -0.3, 0.8, 1.8,
                TentDoorState.CLOSED, TentDoorState.CLOSED
        ));

        // Mob reaching straight through an OPEN front door
        assertFalse(TentProtectionRules.shouldBlockExternalMeleeAttack(
                0.0, 0.8, -0.5,
                0.0, 0.8, 0.8,
                TentDoorState.OPEN, TentDoorState.CLOSED
        ));

        // Mob reaching straight through a PARTIAL rear door
        assertFalse(TentProtectionRules.shouldBlockExternalMeleeAttack(
                0.2, 0.8, 3.5,
                0.1, 0.8, 2.2,
                TentDoorState.CLOSED, TentDoorState.PARTIAL
        ));

        // Victim outside the tent is not shielded
        assertFalse(TentProtectionRules.shouldBlockExternalMeleeAttack(
                -2.0, 0.8, 1.5,
                -1.7, 0.8, 1.5,
                TentDoorState.CLOSED, TentDoorState.CLOSED
        ));
    }
}
