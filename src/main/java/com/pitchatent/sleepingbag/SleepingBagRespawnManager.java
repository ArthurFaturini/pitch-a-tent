package com.pitchatent.sleepingbag;

import com.pitchatent.Config;
import com.pitchatent.block.SleepingBagBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.event.entity.player.PlayerSetSpawnEvent;
import org.jetbrains.annotations.Nullable;

import java.util.Optional;

/**
 * Mixin-free manager for temporary sleeping bag respawn with automatic fallback
 * to the player's previous primary respawn point (persisted in player NBT across death/clones).
 */
public final class SleepingBagRespawnManager {
    private static final String ROOT_TAG = "pitchatent_temp_respawn";
    private static final String KEY_TEMP_DIM = "tempDim";
    private static final String KEY_TEMP_X = "tempX";
    private static final String KEY_TEMP_Y = "tempY";
    private static final String KEY_TEMP_Z = "tempZ";
    private static final String KEY_HAS_PRIMARY = "hasPrimary";
    private static final String KEY_PRIMARY_DIM = "primaryDim";
    private static final String KEY_PRIMARY_X = "primaryX";
    private static final String KEY_PRIMARY_Y = "primaryY";
    private static final String KEY_PRIMARY_Z = "primaryZ";
    private static final String KEY_PRIMARY_ANGLE = "primaryAngle";
    private static final String KEY_PRIMARY_FORCED = "primaryForced";

    private static final ThreadLocal<Boolean> RESTORING_GUARD = ThreadLocal.withInitial(() -> Boolean.FALSE);

    private SleepingBagRespawnManager() {
    }

    public static void handleSetSpawnEvent(PlayerSetSpawnEvent event) {
        if (Boolean.TRUE.equals(RESTORING_GUARD.get())) {
            return;
        }
        Player player = event.getEntity();
        if (player == null) {
            return;
        }
        Level level = player.level();
        if (level == null || level.isClientSide || !(player instanceof ServerPlayer serverPlayer)) {
            return;
        }

        BlockPos bagHeadPos = resolveSleepingBagHeadPos(level, event.getNewSpawn(), player.getSleepingPos());
        boolean isSleepingBag = bagHeadPos != null;

        if (SleepingBagRespawnRules.shouldCancelSetSpawn(Config.sleepingBagRespawnMode, isSleepingBag)) {
            event.setCanceled(true);
            return;
        }

        if (Config.sleepingBagRespawnMode != SleepingBagRules.RespawnMode.TEMPORARY_FALLBACK) {
            return;
        }

        if (isSleepingBag) {
            SleepingBagRespawnRules.StoredRespawnState existing = readState(serverPlayer.getPersistentData());
            SleepingBagRespawnRules.RespawnPoint currentPrimary = snapshotCurrentRespawn(serverPlayer);
            String bagDim = event.getSpawnLevel() != null
                    ? event.getSpawnLevel().location().toString()
                    : level.dimension().location().toString();

            SleepingBagRespawnRules.StoredRespawnState updated = SleepingBagRespawnRules.onSetSleepingBagSpawn(
                    existing,
                    currentPrimary,
                    bagDim,
                    bagHeadPos.getX(),
                    bagHeadPos.getY(),
                    bagHeadPos.getZ()
            );
            writeState(serverPlayer.getPersistentData(), updated);
        } else {
            // Setting respawn to a regular bed, respawn anchor, or /spawnpoint replaces the primary respawn
            clearState(serverPlayer.getPersistentData());
        }
    }

    public static void copyPersistedState(CompoundTag originalData, CompoundTag clonedData) {
        if (originalData == null || clonedData == null) {
            return;
        }
        if (originalData.contains(ROOT_TAG, Tag.TAG_COMPOUND)) {
            clonedData.put(ROOT_TAG, originalData.getCompound(ROOT_TAG).copy());
        }
    }

    /**
     * Immediately restores the primary respawn of any online player whose active temporary
     * respawn points to a sleeping bag that was just rolled up, picked up, or broken.
     */
    public static void onSleepingBagRemoved(Level level, BlockPos pos, BlockState state) {
        if (level == null || level.isClientSide || !(level instanceof ServerLevel serverLevel)) {
            return;
        }
        BlockPos headPos = SleepingBagBlock.resolveHeadPos(pos, state);
        String dimId = serverLevel.dimension().location().toString();
        MinecraftServer server = serverLevel.getServer();

        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            SleepingBagRespawnRules.StoredRespawnState stored = readState(player.getPersistentData());
            if (SleepingBagRespawnRules.matchesTemporaryBag(stored, dimId, headPos.getX(), headPos.getY(), headPos.getZ())) {
                resolveAndApply(player, stored, false);
            }
        }
    }

    /**
     * Validates a dying player's temporary sleeping bag respawn BEFORE {@code PlayerList.respawn}
     * runs, restoring their saved primary bed if the sleeping bag was broken/rolled while away.
     */
    public static void validateBeforeRespawn(ServerPlayer serverPlayer) {
        if (serverPlayer == null) {
            return;
        }
        SleepingBagRespawnRules.StoredRespawnState stored = readState(serverPlayer.getPersistentData());
        if (stored == null) {
            return;
        }

        boolean bagStillValid = isTemporaryBagIntact(serverPlayer.serverLevel().getServer(), stored);
        resolveAndApply(serverPlayer, stored, bagStillValid);
    }

    private static void resolveAndApply(
            ServerPlayer player,
            SleepingBagRespawnRules.StoredRespawnState stored,
            boolean bagStillValid
    ) {
        BlockPos currentPos = player.getRespawnPosition();
        String currentDim = player.getRespawnDimension().location().toString();
        SleepingBagRespawnRules.RestoreDecision decision = SleepingBagRespawnRules.resolveOnDeathOrRemoval(
                stored,
                bagStillValid,
                currentDim,
                currentPos != null,
                currentPos != null ? currentPos.getX() : 0,
                currentPos != null ? currentPos.getY() : 0,
                currentPos != null ? currentPos.getZ() : 0
        );

        switch (decision.action()) {
            case RESTORE_PRIMARY -> {
                applyRespawnRestore(player, decision.primaryToRestore());
                clearState(player.getPersistentData());
            }
            case CLEAR_TO_WORLD_SPAWN -> {
                applyRespawnRestore(player, null);
                clearState(player.getPersistentData());
            }
            case CLEAR_STALE_STATE -> clearState(player.getPersistentData());
            case KEEP_TEMPORARY_BAG, NO_ACTION -> {
            }
        }
    }

    private static void applyRespawnRestore(ServerPlayer player, @Nullable SleepingBagRespawnRules.RespawnPoint primary) {
        RESTORING_GUARD.set(Boolean.TRUE);
        try {
            if (primary != null) {
                ResourceLocation dimLoc = ResourceLocation.tryParse(primary.dimensionId());
                ResourceKey<Level> dimKey = dimLoc != null
                        ? ResourceKey.create(Registries.DIMENSION, dimLoc)
                        : Level.OVERWORLD;
                BlockPos targetPos = new BlockPos(primary.x(), primary.y(), primary.z());
                player.setRespawnPosition(dimKey, targetPos, primary.angle(), primary.forced(), false);
            } else {
                player.setRespawnPosition(Level.OVERWORLD, null, 0.0F, false, false);
            }
        } finally {
            RESTORING_GUARD.set(Boolean.FALSE);
        }
    }

    private static boolean isTemporaryBagIntact(
            @Nullable MinecraftServer server,
            SleepingBagRespawnRules.StoredRespawnState stored
    ) {
        if (server == null) {
            return false;
        }
        ResourceLocation dimLoc = ResourceLocation.tryParse(stored.tempBagDimension());
        if (dimLoc == null) {
            return false;
        }
        ServerLevel targetLevel = server.getLevel(ResourceKey.create(Registries.DIMENSION, dimLoc));
        if (targetLevel == null) {
            return false;
        }
        BlockPos bagPos = new BlockPos(stored.tempBagX(), stored.tempBagY(), stored.tempBagZ());
        BlockState state = targetLevel.getBlockState(bagPos);
        return state.getBlock() instanceof SleepingBagBlock
                && state.getValue(SleepingBagBlock.PART).isUnrolled();
    }

    @Nullable
    private static BlockPos resolveSleepingBagHeadPos(
            Level level,
            @Nullable BlockPos newSpawn,
            Optional<BlockPos> sleepingPos
    ) {
        if (newSpawn != null && level.isLoaded(newSpawn)) {
            BlockState state = level.getBlockState(newSpawn);
            if (state.getBlock() instanceof SleepingBagBlock && state.getValue(SleepingBagBlock.PART).isUnrolled()) {
                return SleepingBagBlock.resolveHeadPos(newSpawn, state);
            }
        }
        if (sleepingPos.isPresent() && level.isLoaded(sleepingPos.get())) {
            BlockState state = level.getBlockState(sleepingPos.get());
            if (state.getBlock() instanceof SleepingBagBlock && state.getValue(SleepingBagBlock.PART).isUnrolled()) {
                return SleepingBagBlock.resolveHeadPos(sleepingPos.get(), state);
            }
        }
        return null;
    }

    @Nullable
    private static SleepingBagRespawnRules.RespawnPoint snapshotCurrentRespawn(ServerPlayer player) {
        BlockPos respawnPos = player.getRespawnPosition();
        if (respawnPos == null) {
            return null;
        }
        return new SleepingBagRespawnRules.RespawnPoint(
                player.getRespawnDimension().location().toString(),
                respawnPos.getX(),
                respawnPos.getY(),
                respawnPos.getZ(),
                player.getRespawnAngle(),
                player.isRespawnForced()
        );
    }

    @Nullable
    public static SleepingBagRespawnRules.StoredRespawnState readState(CompoundTag persistentData) {
        if (persistentData == null || !persistentData.contains(ROOT_TAG, Tag.TAG_COMPOUND)) {
            return null;
        }
        CompoundTag tag = persistentData.getCompound(ROOT_TAG);
        String tempDim = tag.getString(KEY_TEMP_DIM);
        if (tempDim.isEmpty()) {
            return null;
        }
        SleepingBagRespawnRules.RespawnPoint primary = null;
        if (tag.getBoolean(KEY_HAS_PRIMARY)) {
            String primaryDim = tag.getString(KEY_PRIMARY_DIM);
            if (!primaryDim.isEmpty()) {
                primary = new SleepingBagRespawnRules.RespawnPoint(
                        primaryDim,
                        tag.getInt(KEY_PRIMARY_X),
                        tag.getInt(KEY_PRIMARY_Y),
                        tag.getInt(KEY_PRIMARY_Z),
                        tag.getFloat(KEY_PRIMARY_ANGLE),
                        tag.getBoolean(KEY_PRIMARY_FORCED)
                );
            }
        }
        return new SleepingBagRespawnRules.StoredRespawnState(
                primary,
                tempDim,
                tag.getInt(KEY_TEMP_X),
                tag.getInt(KEY_TEMP_Y),
                tag.getInt(KEY_TEMP_Z)
        );
    }

    public static void writeState(CompoundTag persistentData, SleepingBagRespawnRules.StoredRespawnState state) {
        if (persistentData == null || state == null) {
            return;
        }
        CompoundTag tag = new CompoundTag();
        tag.putString(KEY_TEMP_DIM, state.tempBagDimension());
        tag.putInt(KEY_TEMP_X, state.tempBagX());
        tag.putInt(KEY_TEMP_Y, state.tempBagY());
        tag.putInt(KEY_TEMP_Z, state.tempBagZ());

        SleepingBagRespawnRules.RespawnPoint primary = state.primaryRespawn();
        tag.putBoolean(KEY_HAS_PRIMARY, primary != null);
        if (primary != null) {
            tag.putString(KEY_PRIMARY_DIM, primary.dimensionId());
            tag.putInt(KEY_PRIMARY_X, primary.x());
            tag.putInt(KEY_PRIMARY_Y, primary.y());
            tag.putInt(KEY_PRIMARY_Z, primary.z());
            tag.putFloat(KEY_PRIMARY_ANGLE, primary.angle());
            tag.putBoolean(KEY_PRIMARY_FORCED, primary.forced());
        }
        persistentData.put(ROOT_TAG, tag);
    }

    public static void clearState(CompoundTag persistentData) {
        if (persistentData != null) {
            persistentData.remove(ROOT_TAG);
        }
    }
}
