package com.pitchatent.tent;

import com.pitchatent.Config;
import com.pitchatent.PitchATentMod;
import com.pitchatent.blockentity.TentCoreBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.jetbrains.annotations.Nullable;

import java.util.Iterator;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Tracks temporary server-side rope attachment sessions by Player UUID so rope items
 * (minecraft:string, #forge:ropes) never get dirty NBT and stay 100% stackable.
 */
@Mod.EventBusSubscriber(modid = PitchATentMod.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class RopeSessionManager {
    public static final double MAX_DISTANCE = HammeringRules.DEFAULT_ROPE_STRETCH_DISTANCE;

    private static final Map<UUID, ActiveRopeSession> SESSIONS = new ConcurrentHashMap<>();

    private RopeSessionManager() {
    }

    public record ActiveRopeSession(
            ResourceKey<Level> dimension,
            BlockPos corePos,
            TentAnchorNode startNode
    ) {
    }

    @Nullable
    public static ActiveRopeSession getSession(Player player) {
        return SESSIONS.get(player.getUUID());
    }

    public static boolean hasSession(Player player) {
        return SESSIONS.containsKey(player.getUUID());
    }

    public static void startSession(Player player, Level level, TentCoreBlockEntity core, TentAnchorNode startNode) {
        clearSession(player, level, false);
        ActiveRopeSession session = new ActiveRopeSession(level.dimension(), core.getBlockPos().immutable(), startNode);
        SESSIONS.put(player.getUUID(), session);
        core.setActiveRopeAnchor(player.getUUID(), startNode);
    }

    public static void clearSession(Player player, @Nullable Level level, boolean notifyCancelled) {
        ActiveRopeSession removed = SESSIONS.remove(player.getUUID());
        if (removed == null) {
            return;
        }
        clearCoreAnchor(level, removed, player.getUUID());
        if (notifyCancelled) {
            player.displayClientMessage(Component.translatable("message.pitchatent.rope_cancelled"), true);
        }
    }

    public static void clearSessionsForTent(Level level, BlockPos corePos) {
        ResourceKey<Level> dim = level.dimension();
        Iterator<Map.Entry<UUID, ActiveRopeSession>> it = SESSIONS.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<UUID, ActiveRopeSession> entry = it.next();
            ActiveRopeSession session = entry.getValue();
            if (session.dimension().equals(dim) && session.corePos().equals(corePos)) {
                it.remove();
            }
        }
    }

    private static void clearCoreAnchor(@Nullable Level level, ActiveRopeSession session, UUID playerId) {
        if (level == null || level.isClientSide) {
            return;
        }
        Level targetLevel = level;
        if (!level.dimension().equals(session.dimension()) && level instanceof ServerLevel serverLevel) {
            targetLevel = serverLevel.getServer().getLevel(session.dimension());
        }
        if (targetLevel != null && targetLevel.isLoaded(session.corePos())
                && targetLevel.getBlockEntity(session.corePos()) instanceof TentCoreBlockEntity core) {
            core.clearActiveRopeAnchor(playerId);
        }
    }

    @SubscribeEvent
    public static void onPlayerTick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END) {
            return;
        }
        Player player = event.player;
        Level level = player.level();
        if (level.isClientSide || player.tickCount % 5 != 0) {
            return;
        }

        ActiveRopeSession session = SESSIONS.get(player.getUUID());
        if (session == null) {
            return;
        }

        if (!level.dimension().equals(session.dimension())) {
            clearSession(player, level, false);
            return;
        }

        if (!TentRopeHelper.isValidRope(player.getMainHandItem())) {
            clearSession(player, level, true);
            return;
        }

        if (!level.isLoaded(session.corePos())
                || !(level.getBlockEntity(session.corePos()) instanceof TentCoreBlockEntity core)
                || core.getStage() != TentStage.ROPES) {
            clearSession(player, level, false);
            return;
        }

        Vec3 anchorPos = TentGeometry.getAnchorWorldPos(
                core.getBlockPos(),
                core.getFacing(),
                core.getTentType(),
                session.startNode()
        );
        double maxDist = HammeringRules.clampRopeStretchDistance(Config.maxRopeStretchDistance);
        if (player.position().distanceToSqr(anchorPos) > maxDist * maxDist) {
            clearSession(player, level, false);
            player.displayClientMessage(Component.translatable("message.pitchatent.rope_too_far"), true);
        }
    }

    @SubscribeEvent
    public static void onPlayerLoggedOut(PlayerEvent.PlayerLoggedOutEvent event) {
        Player player = event.getEntity();
        clearSession(player, player.level(), false);
    }

    @SubscribeEvent
    public static void onServerStopped(ServerStoppedEvent event) {
        SESSIONS.clear();
    }

    @SubscribeEvent
    public static void onRightClickItem(PlayerInteractEvent.RightClickItem event) {
        Player player = event.getEntity();
        if (!player.isShiftKeyDown()) {
            return;
        }
        if (event.getLevel().isClientSide) {
            return;
        }
        if (hasSession(player)) {
            clearSession(player, event.getLevel(), true);
            event.getLevel().playSound(null, player.blockPosition(), SoundEvents.LEASH_KNOT_BREAK, SoundSource.PLAYERS, 0.5F, 1.1F);
            event.setCanceled(true);
            event.setCancellationResult(InteractionResult.SUCCESS);
        }
    }
}
