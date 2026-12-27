package com.pitchatent.sleepingbag;

import com.pitchatent.Config;
import com.pitchatent.block.SleepingBagBlock;
import com.pitchatent.blockentity.TentCoreBlockEntity;
import com.pitchatent.network.ModNetwork;
import com.pitchatent.network.S2CRestStatePacket;
import com.pitchatent.tent.TentStage;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Authoritative server-side manager for Cozy Rest Mode sessions on sleeping bags
 * inside complete Pitch A Tent shelters.
 *
 * <p>Uses {@code Pose.SLEEPING} via {@link Player#setForcedPose(Pose)} without invoking
 * vanilla {@code startSleeping}, avoiding premature night skipping, screen darkening,
 * and respawn side effects while keeping multiplayer lying poses synchronized.
 */
public final class RestingSessionManager {
    private static final double MONSTER_HORIZONTAL_RANGE = 8.0D;
    private static final double MONSTER_VERTICAL_RANGE = 5.0D;

    private static final Map<UUID, RestingSession> SESSIONS = new ConcurrentHashMap<>();

    public static final class RestingSession {
        private final ResourceKey<Level> dimension;
        private final BlockPos headPos;
        private final Direction bedFacing;
        private final SleepingBagTier tier;
        private final BlockPos tentCorePos;
        private final boolean hasGroundsheet;
        private int healTickAccumulator;
        private boolean lastSyncedRegenActive;
        private int lastSyncedRegenInterval;

        public RestingSession(
                ResourceKey<Level> dimension,
                BlockPos headPos,
                Direction bedFacing,
                SleepingBagTier tier,
                BlockPos tentCorePos,
                boolean hasGroundsheet
        ) {
            this.dimension = dimension;
            this.headPos = headPos.immutable();
            this.bedFacing = bedFacing;
            this.tier = tier;
            this.tentCorePos = tentCorePos.immutable();
            this.hasGroundsheet = hasGroundsheet;
            this.healTickAccumulator = 0;
            this.lastSyncedRegenActive = false;
            this.lastSyncedRegenInterval = 0;
        }

        public ResourceKey<Level> dimension() {
            return this.dimension;
        }

        public BlockPos headPos() {
            return this.headPos;
        }

        public Direction bedFacing() {
            return this.bedFacing;
        }

        public SleepingBagTier tier() {
            return this.tier;
        }

        public BlockPos tentCorePos() {
            return this.tentCorePos;
        }

        public boolean hasGroundsheet() {
            return this.hasGroundsheet;
        }

        public double anchorX() {
            return this.headPos.getX() + 0.5D;
        }

        public double anchorY() {
            return this.headPos.getY();
        }

        public double anchorZ() {
            return this.headPos.getZ() + 0.5D;
        }
    }

    private RestingSessionManager() {
    }

    public static boolean isResting(@Nullable Player player) {
        return player != null && SESSIONS.containsKey(player.getUUID());
    }

    @Nullable
    public static RestingSession getSession(@Nullable Player player) {
        return player == null ? null : SESSIONS.get(player.getUUID());
    }

    public static void startResting(
            ServerPlayer player,
            BlockPos headPos,
            Direction bedFacing,
            SleepingBagTier tier,
            TentCoreBlockEntity core
    ) {
        if (player == null || headPos == null || core == null) {
            return;
        }
        stopResting(player, false);

        ServerLevel level = player.serverLevel();
        BlockState headState = level.getBlockState(headPos);
        if (!(headState.getBlock() instanceof SleepingBagBlock bagBlock)
                || headState.getValue(SleepingBagBlock.PART) != SleepingBagPart.HEAD) {
            return;
        }

        bagBlock.setBedOccupied(headState, level, headPos, player, true);

        RestingSession session = new RestingSession(
                level.dimension(),
                headPos,
                bedFacing,
                tier,
                core.getBlockPos(),
                core.hasGroundsheet()
        );
        SESSIONS.put(player.getUUID(), session);

        // Relaxed view facing toward the foot of the bag / tent interior
        Direction lookOut = SleepingBagRules.computeFootDirection(bedFacing);
        float lookYaw = lookOut.toYRot();
        player.stopRiding();
        player.setDeltaMovement(Vec3.ZERO);
        player.teleportTo(level, session.anchorX(), session.anchorY(), session.anchorZ(), lookYaw, -12.0F);
        player.setForcedPose(Pose.SLEEPING);
        player.refreshDimensions();

        RestRegenerationRules.RegenConfig regenConfig = currentRegenConfig();
        boolean regenActive = isCurrentlyEligibleForRegen(level, player, headPos, regenConfig);
        session.lastSyncedRegenActive = regenActive;
        session.lastSyncedRegenInterval = regenConfig.intervalTicks();

        S2CRestStatePacket packet = createStatePacket(player.getUUID(), session, regenActive, regenConfig.intervalTicks(), 0);
        ModNetwork.sendToTrackingAndSelf(player, packet);
    }

    public static void stopResting(@Nullable ServerPlayer player) {
        stopResting(player, true);
    }

    public static void stopResting(@Nullable ServerPlayer player, boolean repositionToSafeSpot) {
        if (player == null) {
            return;
        }
        RestingSession removed = SESSIONS.remove(player.getUUID());
        if (removed == null) {
            return;
        }
        player.setForcedPose(null);
        player.refreshDimensions();
        clearBagOccupiedIfMatching(player.serverLevel().getServer(), removed);
        ModNetwork.sendToTrackingAndSelf(player, S2CRestStatePacket.stop(player.getUUID()));

        if (repositionToSafeSpot
                && player.isAlive()
                && !player.isRemoved()
                && player.serverLevel().dimension().equals(removed.dimension())) {
            repositionSafelyInsideTent(player, removed);
        }
    }

    private static void repositionSafelyInsideTent(ServerPlayer player, RestingSession session) {
        ServerLevel level = player.serverLevel();
        BlockPos corePos = session.tentCorePos();
        if (!level.isLoaded(corePos)) {
            return;
        }
        if (!(level.getBlockEntity(corePos) instanceof TentCoreBlockEntity core)
                || core.getStage() != TentStage.COMPLETE) {
            return;
        }
        SleepingBagBlock.findSafeTentStandUpPosition(level, core, session.headPos(), session.bedFacing(), player)
                .ifPresent(safePos -> {
                    player.setDeltaMovement(Vec3.ZERO);
                    player.teleportTo(level, safePos.x, safePos.y, safePos.z, player.getYRot(), player.getXRot());
                    player.setPose(Pose.STANDING);
                });
    }

    /**
     * Cleanly exits Cozy Rest Mode and transitions the player into real vanilla sleep
     * on the same sleeping bag (never overwriting respawn). If vanilla sleep fails
     * (e.g. monsters nearby or daytime), displays the vanilla failure message to the player.
     */
    public static void transitionToVanillaSleep(@Nullable ServerPlayer player) {
        if (player == null) {
            return;
        }
        RestingSession session = SESSIONS.get(player.getUUID());
        if (session == null) {
            return;
        }
        ServerLevel level = player.serverLevel();
        if (!level.dimension().equals(session.dimension())) {
            stopResting(player, false);
            return;
        }

        BlockPos headPos = session.headPos();
        stopResting(player, false);

        if (!level.isLoaded(headPos)) {
            return;
        }
        BlockState headState = level.getBlockState(headPos);
        if (!(headState.getBlock() instanceof SleepingBagBlock)
                || headState.getValue(SleepingBagBlock.PART) != SleepingBagPart.HEAD) {
            return;
        }
        if (!level.dimensionType().bedWorks()) {
            player.displayClientMessage(Component.translatable("message.pitchatent.sleeping_bag_dimension_blocked"), true);
            return;
        }

        SleepingBagBlock.tryStartVanillaSleep(player, headPos);
    }

    public static void tickPlayer(ServerPlayer player) {
        RestingSession session = SESSIONS.get(player.getUUID());
        if (session == null) {
            return;
        }

        ServerLevel level = player.serverLevel();
        if (!player.isAlive()
                || player.isRemoved()
                || player.isSleeping()
                || player.isPassenger()
                || player.isInWater()
                || !level.dimension().equals(session.dimension())) {
            stopResting(player, false);
            return;
        }

        // Guard against mobs, fluids, pistons, or teleports pushing the player off the sleeping bag
        if (SleepingBagRules.isDisplacedFromAnchor(
                player.getX(), player.getY(), player.getZ(),
                session.anchorX(), session.anchorY(), session.anchorZ()
        )) {
            stopResting(player, false);
            return;
        }

        BlockPos headPos = session.headPos();
        if (!level.isLoaded(headPos) || !level.getFluidState(headPos).isEmpty()) {
            stopResting(player);
            return;
        }
        BlockState headState = level.getBlockState(headPos);
        if (!(headState.getBlock() instanceof SleepingBagBlock)
                || headState.getValue(SleepingBagBlock.PART) != SleepingBagPart.HEAD) {
            stopResting(player);
            return;
        }

        BlockPos corePos = session.tentCorePos();
        if (!level.isLoaded(corePos)
                || !(level.getBlockEntity(corePos) instanceof TentCoreBlockEntity core)
                || core.getStage() != TentStage.COMPLETE) {
            stopResting(player);
            return;
        }

        // Keep resting player gently anchored on the sleeping bag
        player.setDeltaMovement(Vec3.ZERO);
        if (player.getPose() != Pose.SLEEPING) {
            player.setForcedPose(Pose.SLEEPING);
        }

        // Gentle rest regeneration (no Regeneration potion icon/particles)
        RestRegenerationRules.RegenConfig regenConfig = currentRegenConfig();

        boolean preEligible = regenConfig.enabled()
                && player.getHealth() > 0.0F
                && player.getHealth() < player.getMaxHealth()
                && player.getFoodData().getFoodLevel() >= regenConfig.minFoodLevel();

        boolean monstersNearby = preEligible && hasMonstersNearby(level, player, headPos);

        RestRegenerationRules.RegenState regenState = new RestRegenerationRules.RegenState(
                true,
                player.getHealth(),
                player.getMaxHealth(),
                player.getFoodData().getFoodLevel(),
                monstersNearby
        );
        boolean eligible = RestRegenerationRules.isEligible(regenState, regenConfig);
        RestRegenerationRules.TickResult result = RestRegenerationRules.step(
                session.healTickAccumulator,
                regenState,
                regenConfig
        );
        session.healTickAccumulator = result.nextAccumulator();
        if (result.shouldHeal()) {
            player.heal(result.healAmount());
            player.causeFoodExhaustion(result.exhaustionCost());
            boolean stillEligible = RestRegenerationRules.isEligible(
                    new RestRegenerationRules.RegenState(
                            true,
                            player.getHealth(),
                            player.getMaxHealth(),
                            player.getFoodData().getFoodLevel(),
                            monstersNearby
                    ),
                    regenConfig
            );
            session.lastSyncedRegenActive = stillEligible;
            session.lastSyncedRegenInterval = regenConfig.intervalTicks();
            ModNetwork.sendToPlayer(
                    player,
                    createStatePacket(player.getUUID(), session, stillEligible, regenConfig.intervalTicks(), 0)
            );
        } else if (eligible != session.lastSyncedRegenActive
                || regenConfig.intervalTicks() != session.lastSyncedRegenInterval) {
            session.lastSyncedRegenActive = eligible;
            session.lastSyncedRegenInterval = regenConfig.intervalTicks();
            ModNetwork.sendToPlayer(
                    player,
                    createStatePacket(
                            player.getUUID(),
                            session,
                            eligible,
                            regenConfig.intervalTicks(),
                            session.healTickAccumulator
                    )
            );
        }
    }

    private static RestRegenerationRules.RegenConfig currentRegenConfig() {
        return new RestRegenerationRules.RegenConfig(
                Config.restRegenerationEnabled,
                Config.restRegenerationIntervalTicks,
                Config.restRegenerationMinFoodLevel,
                SleepingBagRules.REST_REGEN_HEAL_AMOUNT,
                SleepingBagRules.REST_REGEN_EXHAUSTION_COST
        );
    }

    private static boolean isCurrentlyEligibleForRegen(
            ServerLevel level,
            ServerPlayer player,
            BlockPos headPos,
            RestRegenerationRules.RegenConfig regenConfig
    ) {
        boolean preEligible = regenConfig.enabled()
                && player.getHealth() > 0.0F
                && player.getHealth() < player.getMaxHealth()
                && player.getFoodData().getFoodLevel() >= regenConfig.minFoodLevel();
        if (!preEligible) {
            return false;
        }
        boolean monstersNearby = hasMonstersNearby(level, player, headPos);
        return RestRegenerationRules.isEligible(
                new RestRegenerationRules.RegenState(
                        true,
                        player.getHealth(),
                        player.getMaxHealth(),
                        player.getFoodData().getFoodLevel(),
                        monstersNearby
                ),
                regenConfig
        );
    }

    private static S2CRestStatePacket createStatePacket(
            UUID playerId,
            RestingSession session,
            boolean regenActive,
            int regenIntervalTicks,
            int regenElapsedTicks
    ) {
        return new S2CRestStatePacket(
                playerId,
                true,
                session.headPos(),
                session.bedFacing(),
                session.tier(),
                session.hasGroundsheet(),
                regenActive,
                regenIntervalTicks,
                regenElapsedTicks
        );
    }

    public static void onSleepingBagRemoved(Level level, BlockPos pos, BlockState state) {
        if (level == null || level.isClientSide || !(level instanceof ServerLevel serverLevel)) {
            return;
        }
        BlockPos headPos = SleepingBagBlock.resolveHeadPos(pos, state);
        ResourceKey<Level> dimension = serverLevel.dimension();

        List<UUID> toStop = new ArrayList<>();
        for (Map.Entry<UUID, RestingSession> entry : SESSIONS.entrySet()) {
            RestingSession session = entry.getValue();
            if (session.dimension().equals(dimension)
                    && (session.headPos().equals(headPos) || session.headPos().equals(pos))) {
                toStop.add(entry.getKey());
            }
        }
        stopMatchingPlayers(serverLevel, toStop);
    }

    public static void onTentInvalidated(Level level, BlockPos corePos) {
        if (level == null || level.isClientSide || !(level instanceof ServerLevel serverLevel)) {
            return;
        }
        ResourceKey<Level> dimension = serverLevel.dimension();
        List<UUID> toStop = new ArrayList<>();
        for (Map.Entry<UUID, RestingSession> entry : SESSIONS.entrySet()) {
            RestingSession session = entry.getValue();
            if (session.dimension().equals(dimension) && session.tentCorePos().equals(corePos)) {
                toStop.add(entry.getKey());
            }
        }
        stopMatchingPlayers(serverLevel, toStop);
    }

    public static void onStartTracking(ServerPlayer tracker, ServerPlayer target) {
        RestingSession session = SESSIONS.get(target.getUUID());
        if (session == null) {
            return;
        }
        ModNetwork.sendToPlayer(tracker, createStatePacket(target.getUUID(), session, false, 0, 0));
    }

    public static void onStopTracking(ServerPlayer tracker, ServerPlayer target) {
        if (isResting(target)) {
            ModNetwork.sendToPlayer(tracker, S2CRestStatePacket.stop(target.getUUID()));
        }
    }

    public static void onPlayerLoggedOut(ServerPlayer player) {
        stopResting(player, false);
    }

    public static void clearAll(@Nullable MinecraftServer server) {
        if (server != null) {
            for (RestingSession session : new ArrayList<>(SESSIONS.values())) {
                clearBagOccupiedIfMatching(server, session);
            }
        }
        SESSIONS.clear();
    }

    private static void stopMatchingPlayers(ServerLevel serverLevel, List<UUID> playerIds) {
        if (playerIds.isEmpty()) {
            return;
        }
        for (UUID id : playerIds) {
            ServerPlayer player = serverLevel.getServer().getPlayerList().getPlayer(id);
            if (player != null) {
                stopResting(player);
            } else {
                RestingSession removed = SESSIONS.remove(id);
                if (removed != null) {
                    clearBagOccupiedIfMatching(serverLevel.getServer(), removed);
                }
            }
        }
    }

    private static void clearBagOccupiedIfMatching(@Nullable MinecraftServer server, RestingSession session) {
        if (server == null) {
            return;
        }
        ServerLevel originLevel = server.getLevel(session.dimension());
        if (originLevel == null || !originLevel.isLoaded(session.headPos())) {
            return;
        }
        BlockState state = originLevel.getBlockState(session.headPos());
        if (state.getBlock() instanceof SleepingBagBlock bagBlock && state.getValue(SleepingBagBlock.PART).isUnrolled()) {
            bagBlock.setBedOccupied(state, originLevel, session.headPos(), null, false);
        }
    }

    public static boolean hasMonstersNearby(ServerLevel level, ServerPlayer player, BlockPos headPos) {
        Vec3 center = Vec3.atBottomCenterOf(headPos);
        AABB box = new AABB(
                center.x - MONSTER_HORIZONTAL_RANGE,
                center.y - MONSTER_VERTICAL_RANGE,
                center.z - MONSTER_HORIZONTAL_RANGE,
                center.x + MONSTER_HORIZONTAL_RANGE,
                center.y + MONSTER_VERTICAL_RANGE,
                center.z + MONSTER_HORIZONTAL_RANGE
        );
        return !level.getEntitiesOfClass(Monster.class, box, monster -> monster.isPreventingPlayerRest(player)).isEmpty();
    }
}
