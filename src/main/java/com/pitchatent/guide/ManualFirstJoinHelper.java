package com.pitchatent.guide;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;

/**
 * Pure persistence helper for optional first-join Camping Manual delivery.
 * Stores the one-time flag inside Forge's {@code PlayerPersisted} NBT sub-compound so
 * players never receive duplicate manuals across reconnects, deaths, or End returns.
 */
public final class ManualFirstJoinHelper {
    // Matches net.minecraft.world.entity.player.Player.PERSISTED_NBT_TAG ("PlayerPersisted")
    public static final String PLAYER_PERSISTED_TAG = "PlayerPersisted";
    public static final String TAG_RECEIVED_MANUAL = "pitchatent:received_manual";

    private ManualFirstJoinHelper() {
    }

    /**
     * Evaluates whether a player should receive the first-join Camping Manual and, if so,
     * atomically marks the persisted flag before item delivery.
     */
    public static boolean shouldGrantAndMark(CompoundTag playerPersistentData, boolean giveManualOnFirstJoin) {
        if (!giveManualOnFirstJoin || playerPersistentData == null) {
            return false;
        }
        CompoundTag persisted = playerPersistentData.getCompound(PLAYER_PERSISTED_TAG);
        if (persisted.getBoolean(TAG_RECEIVED_MANUAL)) {
            return false;
        }
        persisted.putBoolean(TAG_RECEIVED_MANUAL, true);
        playerPersistentData.put(PLAYER_PERSISTED_TAG, persisted);
        return true;
    }

    public static boolean hasReceivedManual(CompoundTag playerPersistentData) {
        if (playerPersistentData == null || !playerPersistentData.contains(PLAYER_PERSISTED_TAG, Tag.TAG_COMPOUND)) {
            return false;
        }
        return playerPersistentData.getCompound(PLAYER_PERSISTED_TAG).getBoolean(TAG_RECEIVED_MANUAL);
    }

    /**
     * Explicit clone guard invoked during PlayerEvent.Clone (respawn after death or End exit).
     */
    public static void copyPersistedFlag(CompoundTag originalPersistentData, CompoundTag clonedPersistentData) {
        if (originalPersistentData == null || clonedPersistentData == null) {
            return;
        }
        if (hasReceivedManual(originalPersistentData)) {
            CompoundTag clonedPersisted = clonedPersistentData.getCompound(PLAYER_PERSISTED_TAG);
            clonedPersisted.putBoolean(TAG_RECEIVED_MANUAL, true);
            clonedPersistentData.put(PLAYER_PERSISTED_TAG, clonedPersisted);
        }
    }
}
