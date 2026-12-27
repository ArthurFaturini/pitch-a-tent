package com.pitchatent.sleepingbag;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class SleepingBagRespawnRulesTest {
    private static final SleepingBagRespawnRules.RespawnPoint HOME_BED =
            new SleepingBagRespawnRules.RespawnPoint("minecraft:overworld", 100, 64, -50, 90.0F, false);

    @Test
    void respawnModeControlsSetSpawnCancellation() {
        assertTrue(SleepingBagRespawnRules.shouldCancelSetSpawn(SleepingBagRules.RespawnMode.NEVER_OVERRIDE, true));
        assertFalse(SleepingBagRespawnRules.shouldCancelSetSpawn(SleepingBagRules.RespawnMode.NEVER_OVERRIDE, false));
        assertFalse(SleepingBagRespawnRules.shouldCancelSetSpawn(SleepingBagRules.RespawnMode.TEMPORARY_FALLBACK, true));
        assertFalse(SleepingBagRespawnRules.shouldCancelSetSpawn(SleepingBagRules.RespawnMode.TEMPORARY_FALLBACK, false));
    }

    @Test
    void preservesOriginalHomeBedAcrossMultipleSleepingBags() {
        SleepingBagRespawnRules.StoredRespawnState firstBag = SleepingBagRespawnRules.onSetSleepingBagSpawn(
                null, HOME_BED, "minecraft:overworld", 200, 70, 300
        );
        assertEquals(HOME_BED, firstBag.primaryRespawn());
        assertTrue(SleepingBagRespawnRules.matchesTemporaryBag(firstBag, "minecraft:overworld", 200, 70, 300));

        // Moving to a second sleeping bag must NOT overwrite HOME_BED with the first sleeping bag
        SleepingBagRespawnRules.RespawnPoint firstBagAsCurrent =
                new SleepingBagRespawnRules.RespawnPoint("minecraft:overworld", 200, 70, 300, 0.0F, false);
        SleepingBagRespawnRules.StoredRespawnState secondBag = SleepingBagRespawnRules.onSetSleepingBagSpawn(
                firstBag, firstBagAsCurrent, "minecraft:overworld", 500, 68, -120
        );
        assertEquals(HOME_BED, secondBag.primaryRespawn());
        assertTrue(SleepingBagRespawnRules.matchesTemporaryBag(secondBag, "minecraft:overworld", 500, 68, -120));
    }

    @Test
    void keepsTemporaryBagWhenIntactAndRestoresPrimaryWhenRemoved() {
        SleepingBagRespawnRules.StoredRespawnState state = SleepingBagRespawnRules.onSetSleepingBagSpawn(
                null, HOME_BED, "minecraft:overworld", 200, 70, 300
        );

        SleepingBagRespawnRules.RestoreDecision intact = SleepingBagRespawnRules.resolveOnDeathOrRemoval(
                state, true, "minecraft:overworld", true, 200, 70, 300
        );
        assertEquals(SleepingBagRespawnRules.RestoreAction.KEEP_TEMPORARY_BAG, intact.action());

        SleepingBagRespawnRules.RestoreDecision broken = SleepingBagRespawnRules.resolveOnDeathOrRemoval(
                state, false, "minecraft:overworld", true, 200, 70, 300
        );
        assertEquals(SleepingBagRespawnRules.RestoreAction.RESTORE_PRIMARY, broken.action());
        assertEquals(HOME_BED, broken.primaryToRestore());
    }

    @Test
    void clearsToWorldSpawnWhenNoPriorBedAndDropsStaleStateWhenPlayerChangedRespawn() {
        SleepingBagRespawnRules.StoredRespawnState noPriorBed = SleepingBagRespawnRules.onSetSleepingBagSpawn(
                null, null, "minecraft:overworld", 10, 64, 10
        );
        SleepingBagRespawnRules.RestoreDecision removed = SleepingBagRespawnRules.resolveOnDeathOrRemoval(
                noPriorBed, false, "minecraft:overworld", true, 10, 64, 10
        );
        assertEquals(SleepingBagRespawnRules.RestoreAction.CLEAR_TO_WORLD_SPAWN, removed.action());
        assertNull(removed.primaryToRestore());

        // Player manually set spawn elsewhere
        SleepingBagRespawnRules.RestoreDecision stale = SleepingBagRespawnRules.resolveOnDeathOrRemoval(
                noPriorBed, false, "minecraft:overworld", true, 999, 64, 999
        );
        assertEquals(SleepingBagRespawnRules.RestoreAction.CLEAR_STALE_STATE, stale.action());
    }
}
