package com.pitchatent.client;

import com.pitchatent.sleepingbag.SleepingBagTier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import org.jetbrains.annotations.Nullable;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Client-only cache of players currently in Cozy Rest Mode, used by
 * {@link ClientRestRenderEvents} to align lying poses for both the local player
 * and remote multiplayer teammates.
 */
public final class ClientRestState {
    public record Entry(
            BlockPos headPos,
            Direction bedFacing,
            SleepingBagTier tier,
            boolean hasGroundsheet,
            boolean regenActive,
            int regenIntervalTicks,
            int regenElapsedTicks
    ) {
    }

    private static final Map<UUID, Entry> RESTING_PLAYERS = new ConcurrentHashMap<>();

    private ClientRestState() {
    }

    public static void setResting(UUID playerId, Entry entry) {
        RESTING_PLAYERS.put(playerId, entry);
    }

    public static void remove(UUID playerId) {
        RESTING_PLAYERS.remove(playerId);
    }

    @Nullable
    public static Entry get(UUID playerId) {
        return RESTING_PLAYERS.get(playerId);
    }

    public static void clear() {
        RESTING_PLAYERS.clear();
    }
}
