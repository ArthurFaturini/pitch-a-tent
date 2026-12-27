package com.pitchatent.sleepingbag;

import com.pitchatent.PitchATentMod;
import com.pitchatent.block.SleepingBagBlock;
import com.pitchatent.blockentity.TentCoreBlockEntity;
import com.pitchatent.tent.TentStage;
import com.pitchatent.thermal.TentThermalService;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.EntityEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.event.entity.player.PlayerSetSpawnEvent;
import net.minecraftforge.event.entity.player.PlayerSleepInBedEvent;
import net.minecraftforge.event.entity.player.PlayerWakeUpEvent;
import net.minecraftforge.event.server.ServerStoppingEvent;
import net.minecraftforge.eventbus.api.Event;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Forge event bus handlers for Sleeping Bags and Cozy Rest Mode:
 * - Manages temporary sleeping bag respawn with automatic fallback to the player's primary bed
 *   (or cancels respawn overwrite completely in NEVER_OVERRIDE mode).
 * - Allows empty-hand Shift + Right-Click roll-up/pickup even with an offhand item held.
 * - Keeps Cozy Rest Mode eye height consistent on the server and ticks active sessions cleanly.
 */
@Mod.EventBusSubscriber(modid = PitchATentMod.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class SleepingBagEvents {
    private record ActiveSleepBag(
            ResourceKey<Level> dimension,
            BlockPos headPos,
            Direction bedFacing,
            BlockPos tentCorePos
    ) {
    }

    private static final Map<UUID, ActiveSleepBag> ACTIVE_SLEEP_BAGS = new ConcurrentHashMap<>();
    private static final Map<UUID, ActiveSleepBag> PENDING_WAKE_RELOCATIONS = new ConcurrentHashMap<>();

    private SleepingBagEvents() {
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onPlayerSleepInBed(PlayerSleepInBedEvent event) {
        if (event.getResultStatus() != null) {
            return;
        }
        if (!(event.getEntity() instanceof ServerPlayer serverPlayer)) {
            return;
        }
        BlockPos pos = event.getPos();
        if (pos == null) {
            return;
        }
        ServerLevel level = serverPlayer.serverLevel();
        if (!level.isLoaded(pos)) {
            return;
        }
        BlockState state = level.getBlockState(pos);
        if (!(state.getBlock() instanceof SleepingBagBlock) || !state.getValue(SleepingBagBlock.PART).isUnrolled()) {
            ACTIVE_SLEEP_BAGS.remove(serverPlayer.getUUID());
            return;
        }
        BlockPos headPos = SleepingBagBlock.resolveHeadPos(pos, state);
        Direction bedFacing = state.getValue(SleepingBagBlock.FACING);
        TentCoreBlockEntity core = SleepingBagBlock.findContainingTent(level, headPos, bedFacing);
        if (core != null) {
            ACTIVE_SLEEP_BAGS.put(
                    serverPlayer.getUUID(),
                    new ActiveSleepBag(level.dimension(), headPos.immutable(), bedFacing, core.getBlockPos().immutable())
            );
        } else {
            ACTIVE_SLEEP_BAGS.remove(serverPlayer.getUUID());
        }
    }

    @SubscribeEvent
    public static void onPlayerSetSpawn(PlayerSetSpawnEvent event) {
        SleepingBagRespawnManager.handleSetSpawnEvent(event);
    }

    @SubscribeEvent
    public static void onPlayerClone(PlayerEvent.Clone event) {
        SleepingBagRespawnManager.copyPersistedState(
                event.getOriginal().getPersistentData(),
                event.getEntity().getPersistentData()
        );
    }

    @SubscribeEvent(priority = EventPriority.LOWEST, receiveCanceled = false)
    public static void onLivingDeath(LivingDeathEvent event) {
        if (event.getEntity() instanceof ServerPlayer serverPlayer) {
            ACTIVE_SLEEP_BAGS.remove(serverPlayer.getUUID());
            PENDING_WAKE_RELOCATIONS.remove(serverPlayer.getUUID());
            if (RestingSessionManager.isResting(serverPlayer)) {
                RestingSessionManager.stopResting(serverPlayer, false);
            }
            SleepingBagRespawnManager.validateBeforeRespawn(serverPlayer);
        }
    }

    @SubscribeEvent
    public static void onPlayerWakeUp(PlayerWakeUpEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer serverPlayer)) {
            return;
        }
        ServerLevel level = serverPlayer.serverLevel();
        ActiveSleepBag tracked = ACTIVE_SLEEP_BAGS.remove(serverPlayer.getUUID());
        ActiveSleepBag wakeTarget = resolveWakeBagInTent(level, serverPlayer, tracked);
        if (wakeTarget != null) {
            // Defer relocation to ServerTickEvent (Phase.END) of the same tick — NOT server.execute(),
            // which runs synchronously when already on the server thread (e.g. inside wakeUpAllPlayers()),
            // before LivingEntity#stopSleeping finishes moving the player via BedBlock#findStandUpPosition.
            PENDING_WAKE_RELOCATIONS.put(serverPlayer.getUUID(), wakeTarget);
        }
    }

    private static ActiveSleepBag resolveWakeBagInTent(
            ServerLevel level,
            ServerPlayer player,
            ActiveSleepBag tracked
    ) {
        Optional<BlockPos> sleepingPos = player.getSleepingPos();
        if (sleepingPos.isPresent() && level.isLoaded(sleepingPos.get())) {
            BlockState state = level.getBlockState(sleepingPos.get());
            if (state.getBlock() instanceof SleepingBagBlock && state.getValue(SleepingBagBlock.PART).isUnrolled()) {
                BlockPos headPos = SleepingBagBlock.resolveHeadPos(sleepingPos.get(), state);
                Direction bedFacing = state.getValue(SleepingBagBlock.FACING);
                TentCoreBlockEntity core = SleepingBagBlock.findContainingTent(level, headPos, bedFacing);
                if (core != null) {
                    return new ActiveSleepBag(level.dimension(), headPos.immutable(), bedFacing, core.getBlockPos().immutable());
                }
            }
        }
        if (tracked != null && level.dimension().equals(tracked.dimension())) {
            return tracked;
        }
        TentCoreBlockEntity nearbyCore = TentThermalService.findContainingCompleteTent(level, player.position());
        if (nearbyCore != null) {
            BlockPos pos = player.blockPosition();
            BlockState state = level.isLoaded(pos) ? level.getBlockState(pos) : null;
            if (state != null && state.getBlock() instanceof SleepingBagBlock && state.getValue(SleepingBagBlock.PART).isUnrolled()) {
                BlockPos headPos = SleepingBagBlock.resolveHeadPos(pos, state);
                return new ActiveSleepBag(
                        level.dimension(),
                        headPos.immutable(),
                        state.getValue(SleepingBagBlock.FACING),
                        nearbyCore.getBlockPos().immutable()
                );
            }
        }
        return null;
    }

    @SubscribeEvent
    public static void onServerTick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || PENDING_WAKE_RELOCATIONS.isEmpty()) {
            return;
        }
        MinecraftServer server = event.getServer();
        if (server == null) {
            PENDING_WAKE_RELOCATIONS.clear();
            return;
        }

        List<Map.Entry<UUID, ActiveSleepBag>> pending = new ArrayList<>(PENDING_WAKE_RELOCATIONS.entrySet());
        PENDING_WAKE_RELOCATIONS.clear();
        Set<BlockPos> claimedStandUpCells = new HashSet<>();

        for (Map.Entry<UUID, ActiveSleepBag> entry : pending) {
            ServerPlayer serverPlayer = server.getPlayerList().getPlayer(entry.getKey());
            ActiveSleepBag bag = entry.getValue();
            if (serverPlayer == null
                    || !serverPlayer.isAlive()
                    || serverPlayer.isRemoved()
                    || serverPlayer.isSleeping()
                    || !serverPlayer.serverLevel().dimension().equals(bag.dimension())) {
                continue;
            }
            ServerLevel level = serverPlayer.serverLevel();
            if (!level.isLoaded(bag.tentCorePos())) {
                continue;
            }
            if (!(level.getBlockEntity(bag.tentCorePos()) instanceof TentCoreBlockEntity core)
                    || core.getStage() != TentStage.COMPLETE) {
                continue;
            }

            // Prefer an unclaimed interior aisle cell when 2+ players wake up in the same tent on the same tick;
            // fall back to any standable interior cell if only one aisle cell is unobstructed.
            Optional<Vec3> safePos = SleepingBagBlock.findSafeTentStandUpPosition(
                    level, core, bag.headPos(), bag.bedFacing(), serverPlayer, claimedStandUpCells
            );
            if (safePos.isEmpty()) {
                safePos = SleepingBagBlock.findSafeTentStandUpPosition(
                        level, core, bag.headPos(), bag.bedFacing(), serverPlayer
                );
            }
            if (safePos.isPresent()) {
                Vec3 target = safePos.get();
                claimedStandUpCells.add(BlockPos.containing(target));
                serverPlayer.setDeltaMovement(Vec3.ZERO);
                serverPlayer.teleportTo(
                        level,
                        target.x,
                        target.y,
                        target.z,
                        serverPlayer.getYRot(),
                        serverPlayer.getXRot()
                );
                serverPlayer.setPose(Pose.STANDING);
            }
        }
    }

    @SubscribeEvent
    public static void onEntitySize(EntityEvent.Size event) {
        if (!(event.getEntity() instanceof Player player) || event.getPose() != Pose.SLEEPING) {
            return;
        }
        if (player.level() == null || player.level().isClientSide) {
            return;
        }
        RestingSessionManager.RestingSession session = RestingSessionManager.getSession(player);
        if (session != null && player.getSleepingPos().isEmpty()) {
            event.setNewEyeHeight(session.tier().getRestEyeHeight());
            return;
        }
        Optional<BlockPos> sleepingPos = player.getSleepingPos();
        if (sleepingPos.isPresent() && player.level().isLoaded(sleepingPos.get())) {
            BlockState state = player.level().getBlockState(sleepingPos.get());
            if (state.getBlock() instanceof SleepingBagBlock bagBlock) {
                event.setNewEyeHeight(bagBlock.getTier().getVanillaSleepEyeHeight());
                return;
            }
        }
        BlockPos blockPos = player.blockPosition();
        if (player.level().isLoaded(blockPos)) {
            BlockState state = player.level().getBlockState(blockPos);
            if (state.getBlock() instanceof SleepingBagBlock bagBlock && state.getValue(SleepingBagBlock.PART).isUnrolled()) {
                event.setNewEyeHeight(bagBlock.getTier().getVanillaSleepEyeHeight());
            }
        }
    }

    @SubscribeEvent
    public static void onRightClickBlock(PlayerInteractEvent.RightClickBlock event) {
        if (event.getHand() != InteractionHand.MAIN_HAND) {
            return;
        }
        Player player = event.getEntity();
        if (!player.isShiftKeyDown() || !player.getMainHandItem().isEmpty()) {
            return;
        }
        BlockState state = event.getLevel().getBlockState(event.getPos());
        if (state.getBlock() instanceof SleepingBagBlock) {
            event.setUseBlock(Event.Result.ALLOW);
            event.setUseItem(Event.Result.DENY);
        }
    }

    @SubscribeEvent
    public static void onPlayerTick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END) {
            return;
        }
        if (event.player instanceof ServerPlayer serverPlayer) {
            RestingSessionManager.tickPlayer(serverPlayer);
        }
    }

    @SubscribeEvent
    public static void onLivingHurt(LivingHurtEvent event) {
        if (event.getAmount() > 0.0F && event.getEntity() instanceof ServerPlayer serverPlayer) {
            if (RestingSessionManager.isResting(serverPlayer)) {
                RestingSessionManager.stopResting(serverPlayer);
            }
        }
    }

    @SubscribeEvent
    public static void onPlayerLoggedOut(PlayerEvent.PlayerLoggedOutEvent event) {
        if (event.getEntity() instanceof ServerPlayer serverPlayer) {
            ACTIVE_SLEEP_BAGS.remove(serverPlayer.getUUID());
            PENDING_WAKE_RELOCATIONS.remove(serverPlayer.getUUID());
            RestingSessionManager.onPlayerLoggedOut(serverPlayer);
        }
    }

    @SubscribeEvent
    public static void onPlayerChangedDimension(PlayerEvent.PlayerChangedDimensionEvent event) {
        if (event.getEntity() instanceof ServerPlayer serverPlayer) {
            ACTIVE_SLEEP_BAGS.remove(serverPlayer.getUUID());
            PENDING_WAKE_RELOCATIONS.remove(serverPlayer.getUUID());
            RestingSessionManager.stopResting(serverPlayer, false);
        }
    }

    @SubscribeEvent
    public static void onStartTracking(PlayerEvent.StartTracking event) {
        if (event.getEntity() instanceof ServerPlayer tracker && event.getTarget() instanceof ServerPlayer target) {
            RestingSessionManager.onStartTracking(tracker, target);
        }
    }

    @SubscribeEvent
    public static void onStopTracking(PlayerEvent.StopTracking event) {
        if (event.getEntity() instanceof ServerPlayer tracker && event.getTarget() instanceof ServerPlayer target) {
            RestingSessionManager.onStopTracking(tracker, target);
        }
    }

    @SubscribeEvent
    public static void onServerStopping(ServerStoppingEvent event) {
        ACTIVE_SLEEP_BAGS.clear();
        PENDING_WAKE_RELOCATIONS.clear();
        RestingSessionManager.clearAll(event.getServer());
    }
}
