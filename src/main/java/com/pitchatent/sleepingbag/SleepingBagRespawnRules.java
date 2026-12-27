package com.pitchatent.sleepingbag;

import org.jetbrains.annotations.Nullable;

/**
 * Pure-Java state machine for Pitch A Tent sleeping bag temporary respawn with
 * automatic fallback to the player's previous primary respawn point (100% JUnit 5 testable).
 */
public final class SleepingBagRespawnRules {
    public record RespawnPoint(
            String dimensionId,
            int x,
            int y,
            int z,
            float angle,
            boolean forced
    ) {
    }

    public record StoredRespawnState(
            @Nullable RespawnPoint primaryRespawn,
            String tempBagDimension,
            int tempBagX,
            int tempBagY,
            int tempBagZ
    ) {
    }

    public enum RestoreAction {
        /** No temporary sleeping bag state exists. */
        NO_ACTION,
        /** The sleeping bag is still placed and unrolled; respawn at the sleeping bag and keep fallback saved. */
        KEEP_TEMPORARY_BAG,
        /** The sleeping bag is gone; restore the saved primary respawn point (e.g. home bed). */
        RESTORE_PRIMARY,
        /** The sleeping bag is gone and the player had no prior primary respawn; clear to world spawn. */
        CLEAR_TO_WORLD_SPAWN,
        /** The player's current respawn no longer points at this sleeping bag; drop stale metadata. */
        CLEAR_STALE_STATE
    }

    public record RestoreDecision(
            RestoreAction action,
            @Nullable RespawnPoint primaryToRestore
    ) {
        public static final RestoreDecision NO_ACTION = new RestoreDecision(RestoreAction.NO_ACTION, null);
        public static final RestoreDecision KEEP_TEMPORARY_BAG = new RestoreDecision(RestoreAction.KEEP_TEMPORARY_BAG, null);
        public static final RestoreDecision CLEAR_TO_WORLD_SPAWN = new RestoreDecision(RestoreAction.CLEAR_TO_WORLD_SPAWN, null);
        public static final RestoreDecision CLEAR_STALE_STATE = new RestoreDecision(RestoreAction.CLEAR_STALE_STATE, null);

        public static RestoreDecision restorePrimary(RespawnPoint primary) {
            return new RestoreDecision(RestoreAction.RESTORE_PRIMARY, primary);
        }
    }

    private SleepingBagRespawnRules() {
    }

    public static boolean shouldCancelSetSpawn(
            @Nullable SleepingBagRules.RespawnMode mode,
            boolean isSleepingBagTarget
    ) {
        if (!isSleepingBagTarget) {
            return false;
        }
        return mode == SleepingBagRules.RespawnMode.NEVER_OVERRIDE;
    }

    /**
     * Records a temporary sleeping bag respawn. If the player was already using another
     * temporary sleeping bag, preserves the original primary respawn (home bed) instead
     * of overwriting it with the previous sleeping bag.
     */
    public static StoredRespawnState onSetSleepingBagSpawn(
            @Nullable StoredRespawnState existingState,
            @Nullable RespawnPoint currentPlayerRespawn,
            String bagDimension,
            int bagX,
            int bagY,
            int bagZ
    ) {
        RespawnPoint primary = existingState != null
                ? existingState.primaryRespawn()
                : currentPlayerRespawn;
        return new StoredRespawnState(primary, bagDimension, bagX, bagY, bagZ);
    }

    public static boolean matchesTemporaryBag(
            @Nullable StoredRespawnState state,
            @Nullable String dimensionId,
            int headX,
            int headY,
            int headZ
    ) {
        if (state == null || dimensionId == null) {
            return false;
        }
        return state.tempBagDimension().equals(dimensionId)
                && state.tempBagX() == headX
                && state.tempBagY() == headY
                && state.tempBagZ() == headZ;
    }

    /**
     * Decides whether to keep the temporary sleeping bag respawn, restore the saved primary
     * respawn, clear to world spawn, or discard stale metadata.
     */
    public static RestoreDecision resolveOnDeathOrRemoval(
            @Nullable StoredRespawnState state,
            boolean bagStillValid,
            @Nullable String currentRespawnDimension,
            boolean hasCurrentRespawnPos,
            int currentRespawnX,
            int currentRespawnY,
            int currentRespawnZ
    ) {
        if (state == null) {
            return RestoreDecision.NO_ACTION;
        }
        if (!hasCurrentRespawnPos
                || !matchesTemporaryBag(state, currentRespawnDimension, currentRespawnX, currentRespawnY, currentRespawnZ)) {
            return RestoreDecision.CLEAR_STALE_STATE;
        }
        if (bagStillValid) {
            return RestoreDecision.KEEP_TEMPORARY_BAG;
        }
        if (state.primaryRespawn() != null) {
            return RestoreDecision.restorePrimary(state.primaryRespawn());
        }
        return RestoreDecision.CLEAR_TO_WORLD_SPAWN;
    }
}
