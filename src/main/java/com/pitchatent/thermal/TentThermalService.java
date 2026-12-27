package com.pitchatent.thermal;

import com.pitchatent.Config;
import com.pitchatent.block.ITentPartBlock;
import com.pitchatent.block.SleepingBagBlock;
import com.pitchatent.blockentity.TentCoreBlockEntity;
import com.pitchatent.registry.ModTags;
import com.pitchatent.sleepingbag.RestingSessionManager;
import com.pitchatent.tent.TentGeometry;
import com.pitchatent.tent.TentStage;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Vec3i;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.Optional;

/**
 * Lightweight, purely on-demand server-side thermal query service.
 * Registers zero tick listeners and performs zero work unless explicitly invoked
 * by a thermal mod compatibility adapter.
 */
public final class TentThermalService {
    private static final int CAMPFIRE_MIN_DY = -2;
    private static final int CAMPFIRE_MAX_DY = 3;

    private TentThermalService() {
    }

    public static TentThermalRules.ThermalConfig currentConfig() {
        return new TentThermalRules.ThermalConfig(
                Config.thermalEnabled,
                Config.thermalCampfireSearchRadius,
                Config.thermalIntensityScale
        );
    }

    /**
     * Queries the thermal profile for a player, combining complete tent shelter microclimate
     * with any active sleeping bag state (Pitch A Tent Cozy Rest Mode, vanilla sleep on a
     * Pitch A Tent sleeping bag, or vanilla sleep on a third-party {@code #pitchatent:sleeping_bags} block).
     */
    public static TentThermalProfile queryPlayerThermalProfile(@Nullable Player player) {
        if (player == null || !Config.thermalEnabled) {
            return TentThermalProfile.ZERO;
        }
        Level level = player.level();
        if (level == null) {
            return TentThermalProfile.ZERO;
        }

        TentThermalRules.ThermalConfig config = currentConfig();
        RestingSessionManager.RestingSession restSession = RestingSessionManager.getSession(player);
        TentThermalRules.SleepingBagThermalState bagState = resolvePlayerSleepingBagState(player, level, restSession);

        TentCoreBlockEntity core = findContainingCompleteTent(level, player);
        if (core == null && restSession != null && level.dimension().equals(restSession.dimension())
                && level.isLoaded(restSession.tentCorePos())
                && level.getBlockEntity(restSession.tentCorePos()) instanceof TentCoreBlockEntity sessionCore
                && sessionCore.getStage() == TentStage.COMPLETE) {
            core = sessionCore;
        }
        if (core == null && player.isSleeping()) {
            Optional<BlockPos> sleepingPos = player.getSleepingPos();
            if (sleepingPos.isPresent()) {
                core = findContainingCompleteTent(level, Vec3.atCenterOf(sleepingPos.get()));
            }
        }

        TentThermalProfile baseProfile = core != null
                ? queryTentThermalProfile(core, config)
                : TentThermalProfile.ZERO;

        return TentThermalRules.applySleepingBag(
                baseProfile,
                bagState,
                config,
                Config.insulatedSleepingBagColdBonus,
                Config.thirdPartySleepingBagTentSynergy
        );
    }

    private static TentThermalRules.SleepingBagThermalState resolvePlayerSleepingBagState(
            Player player,
            Level level,
            @Nullable RestingSessionManager.RestingSession restSession
    ) {
        if (restSession != null && level.dimension().equals(restSession.dimension())) {
            return restSession.tier().isInsulated()
                    ? TentThermalRules.SleepingBagThermalState.INSULATED
                    : TentThermalRules.SleepingBagThermalState.BASIC;
        }

        if (player.isSleeping()) {
            Optional<BlockPos> sleepingPosOpt = player.getSleepingPos();
            if (sleepingPosOpt.isPresent()) {
                BlockPos sleepingPos = sleepingPosOpt.get();
                if (level.isLoaded(sleepingPos)) {
                    BlockState bedState = level.getBlockState(sleepingPos);
                    if (bedState.getBlock() instanceof SleepingBagBlock bagBlock) {
                        return bagBlock.getTier().isInsulated()
                                ? TentThermalRules.SleepingBagThermalState.INSULATED
                                : TentThermalRules.SleepingBagThermalState.BASIC;
                    }
                    if (bedState.is(ModTags.Blocks.SLEEPING_BAGS)) {
                        return TentThermalRules.SleepingBagThermalState.THIRD_PARTY_TAG;
                    }
                }
            }
        }

        return TentThermalRules.SleepingBagThermalState.NONE;
    }

    /**
     * Locates the COMPLETE tent whose interior contains {@code player} in O(1) block lookups
     * (no chunk scanning, never forces chunk loading).
     */
    @Nullable
    public static TentCoreBlockEntity findContainingCompleteTent(@Nullable Level level, @Nullable Player player) {
        if (level == null || player == null) {
            return null;
        }
        Vec3 worldPos = player.position();
        BlockPos feetPos = player.blockPosition();
        BlockPos headPos = BlockPos.containing(player.getX(), player.getEyeY(), player.getZ());
        return findContainingCompleteTent(level, worldPos, feetPos, headPos);
    }

    /**
     * Locates the COMPLETE tent whose interior contains {@code worldPos} in O(1) block lookups.
     */
    @Nullable
    public static TentCoreBlockEntity findContainingCompleteTent(@Nullable Level level, @Nullable Vec3 worldPos) {
        if (level == null || worldPos == null) {
            return null;
        }
        BlockPos feetPos = BlockPos.containing(worldPos);
        return findContainingCompleteTent(level, worldPos, feetPos, feetPos.above());
    }

    @Nullable
    private static TentCoreBlockEntity findContainingCompleteTent(
            Level level,
            Vec3 worldPos,
            BlockPos feetPos,
            BlockPos headPos
    ) {
        TentCoreBlockEntity core = tryResolveContainingTent(level, feetPos, worldPos);
        if (core != null) {
            return core;
        }

        BlockPos aboveFeet = feetPos.above();
        core = tryResolveContainingTent(level, aboveFeet, worldPos);
        if (core != null) {
            return core;
        }

        BlockPos twoAboveFeet = feetPos.above(2);
        core = tryResolveContainingTent(level, twoAboveFeet, worldPos);
        if (core != null) {
            return core;
        }

        // Needed when standing on sunken blocks (mud/soul_sand at localY=-0.125) under the center ridge
        BlockPos threeAboveFeet = feetPos.above(3);
        core = tryResolveContainingTent(level, threeAboveFeet, worldPos);
        if (core != null) {
            return core;
        }

        if (!headPos.equals(feetPos)
                && !headPos.equals(aboveFeet)
                && !headPos.equals(twoAboveFeet)
                && !headPos.equals(threeAboveFeet)) {
            core = tryResolveContainingTent(level, headPos, worldPos);
            if (core != null) {
                return core;
            }
        }

        BlockPos aboveHead = headPos.above();
        if (!aboveHead.equals(aboveFeet)
                && !aboveHead.equals(twoAboveFeet)
                && !aboveHead.equals(threeAboveFeet)) {
            core = tryResolveContainingTent(level, aboveHead, worldPos);
            if (core != null) {
                return core;
            }
        }

        return null;
    }

    @Nullable
    private static TentCoreBlockEntity tryResolveContainingTent(Level level, BlockPos checkPos, Vec3 worldPos) {
        if (!level.isLoaded(checkPos)) {
            return null;
        }
        BlockState state = level.getBlockState(checkPos);
        if (!(state.getBlock() instanceof ITentPartBlock partBlock)) {
            return null;
        }
        BlockPos corePos = partBlock.resolveCorePos(checkPos, state);
        if (!level.isLoaded(corePos)) {
            return null;
        }
        if (!(level.getBlockEntity(corePos) instanceof TentCoreBlockEntity core)) {
            return null;
        }
        if (core.getStage() != TentStage.COMPLETE) {
            return null;
        }
        Vec3 local = TentGeometry.toLocalCoords(core.getBlockPos(), core.getFacing(), worldPos);
        return TentThermalRules.isLocalPointInsideInterior(local.x, local.y, local.z) ? core : null;
    }

    /**
     * Evaluates the thermal profile for a specific tent block entity using the active server config.
     */
    public static TentThermalProfile queryTentThermalProfile(@Nullable TentCoreBlockEntity core) {
        return queryTentThermalProfile(core, currentConfig());
    }

    /**
     * Evaluates the thermal profile for a specific tent block entity using an explicit config snapshot.
     */
    public static TentThermalProfile queryTentThermalProfile(
            @Nullable TentCoreBlockEntity core,
            @Nullable TentThermalRules.ThermalConfig config
    ) {
        if (core == null || config == null || !config.enabled() || core.getStage() != TentStage.COMPLETE) {
            return TentThermalProfile.ZERO;
        }
        if (config.thermalIntensityScale() <= 0.0D) {
            return TentThermalProfile.ZERO;
        }
        Level level = core.getLevel();
        if (level == null) {
            return TentThermalProfile.ZERO;
        }

        BlockPos corePos = core.getBlockPos();
        Direction facing = TentGeometry.sanitizeFacing(core.getFacing());

        boolean hasWarmLantern = false;
        boolean hasSoulLantern = false;

        // 1. Hanging lanterns along the ridge (local (0, 1, 0..3))
        for (int dz = 0; dz <= 3; dz++) {
            BlockPos belowRidge = TentGeometry.toWorldPos(corePos, facing, new Vec3i(0, 1, dz));
            if (!level.isLoaded(belowRidge)) {
                continue;
            }
            BlockState state = level.getBlockState(belowRidge);
            if (isLantern(state, true)) {
                if (state.is(Blocks.SOUL_LANTERN)) {
                    hasSoulLantern = true;
                } else {
                    hasWarmLantern = true;
                }
                if (hasWarmLantern && hasSoulLantern) {
                    break;
                }
            }
        }

        // 2. Floor-standing lanterns inside the interior footprint (local (-1..1, 0, 1..2))
        if (!(hasWarmLantern && hasSoulLantern)) {
            floorScan:
            for (int dz = 1; dz <= 2; dz++) {
                for (int dx = -1; dx <= 1; dx++) {
                    BlockPos floorPos = TentGeometry.toWorldPos(corePos, facing, new Vec3i(dx, 0, dz));
                    if (!level.isLoaded(floorPos)) {
                        continue;
                    }
                    BlockState state = level.getBlockState(floorPos);
                    if (isLantern(state, false)) {
                        if (state.is(Blocks.SOUL_LANTERN)) {
                            hasSoulLantern = true;
                        } else {
                            hasWarmLantern = true;
                        }
                        if (hasWarmLantern && hasSoulLantern) {
                            break floorScan;
                        }
                    }
                }
            }
        }

        double warmCampfireProximity = 0.0D;
        double soulCampfireProximity = 0.0D;

        // Skip campfire search completely when both doors are CLOSED (intake == 0.0)
        double campfireIntake = TentThermalRules.computeCampfireIntake(
                core.getFrontDoorState(),
                core.getBackDoorState()
        );
        if (campfireIntake > 0.0D) {
            int radius = config.campfireSearchRadius();
            double radiusSq = (double) radius * (double) radius;
            Direction right = facing.getClockWise();

            double originX = corePos.getX() + 0.5D;
            double originZ = corePos.getZ() + 0.5D;
            double corner1X = originX - right.getStepX() * TentThermalRules.PERIMETER_HALF_WIDTH_X
                    + facing.getStepX() * TentThermalRules.PERIMETER_MIN_Z;
            double corner1Z = originZ - right.getStepZ() * TentThermalRules.PERIMETER_HALF_WIDTH_X
                    + facing.getStepZ() * TentThermalRules.PERIMETER_MIN_Z;
            double corner2X = originX + right.getStepX() * TentThermalRules.PERIMETER_HALF_WIDTH_X
                    + facing.getStepX() * TentThermalRules.PERIMETER_MAX_Z;
            double corner2Z = originZ + right.getStepZ() * TentThermalRules.PERIMETER_HALF_WIDTH_X
                    + facing.getStepZ() * TentThermalRules.PERIMETER_MAX_Z;

            double minPerimX = Math.min(corner1X, corner2X);
            double maxPerimX = Math.max(corner1X, corner2X);
            double minPerimZ = Math.min(corner1Z, corner2Z);
            double maxPerimZ = Math.max(corner1Z, corner2Z);

            int minX = (int) Math.floor(minPerimX - radius);
            int maxX = (int) Math.floor(maxPerimX + radius);
            int minZ = (int) Math.floor(minPerimZ - radius);
            int maxZ = (int) Math.floor(maxPerimZ + radius);
            int baseY = corePos.getY();
            int minY = Math.max(level.getMinBuildHeight(), baseY + CAMPFIRE_MIN_DY);
            int maxY = Math.min(level.getMaxBuildHeight() - 1, baseY + CAMPFIRE_MAX_DY);

            BlockPos.MutableBlockPos mutablePos = new BlockPos.MutableBlockPos();
            for (int x = minX; x <= maxX; x++) {
                double blockCenterX = x + 0.5D;
                double dx = blockCenterX < minPerimX
                        ? minPerimX - blockCenterX
                        : (blockCenterX > maxPerimX ? blockCenterX - maxPerimX : 0.0D);
                double dxSq = dx * dx;
                if (dxSq > radiusSq) {
                    continue;
                }
                for (int z = minZ; z <= maxZ; z++) {
                    double blockCenterZ = z + 0.5D;
                    double dz = blockCenterZ < minPerimZ
                            ? minPerimZ - blockCenterZ
                            : (blockCenterZ > maxPerimZ ? blockCenterZ - maxPerimZ : 0.0D);
                    double horizDistSq = dxSq + dz * dz;
                    if (horizDistSq > radiusSq) {
                        continue;
                    }
                    double proximity = TentThermalRules.computeCampfireProximity(Math.sqrt(horizDistSq), radius);
                    if (proximity <= 0.0D
                            || (proximity <= warmCampfireProximity && proximity <= soulCampfireProximity)) {
                        continue;
                    }
                    mutablePos.set(x, baseY, z);
                    if (!level.isLoaded(mutablePos)) {
                        continue;
                    }
                    for (int y = minY; y <= maxY; y++) {
                        mutablePos.setY(y);
                        BlockState state = level.getBlockState(mutablePos);
                        if (!isLitCampfire(state)) {
                            continue;
                        }
                        if (state.is(Blocks.SOUL_CAMPFIRE)) {
                            if (proximity > soulCampfireProximity) {
                                soulCampfireProximity = proximity;
                            }
                        } else if (proximity > warmCampfireProximity) {
                            warmCampfireProximity = proximity;
                        }
                    }
                }
            }
        }

        TentThermalRules.ThermalInput input = new TentThermalRules.ThermalInput(
                core.getStage(),
                core.getFrontDoorState(),
                core.getBackDoorState(),
                core.hasGroundsheet(),
                hasWarmLantern,
                hasSoulLantern,
                warmCampfireProximity,
                soulCampfireProximity
        );
        return TentThermalRules.evaluate(input, config);
    }

    private static boolean isLantern(BlockState state, boolean hanging) {
        if (!(state.getBlock() instanceof LanternBlock) || !state.hasProperty(LanternBlock.HANGING)) {
            return false;
        }
        return state.getValue(LanternBlock.HANGING) == hanging;
    }

    private static boolean isLitCampfire(BlockState state) {
        if (!(state.getBlock() instanceof CampfireBlock) && !state.is(BlockTags.CAMPFIRES)) {
            return false;
        }
        return state.hasProperty(CampfireBlock.LIT) && state.getValue(CampfireBlock.LIT);
    }
}
