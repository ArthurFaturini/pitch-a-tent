package com.pitchatent.block;

import com.pitchatent.Config;
import com.pitchatent.advancement.TentActionTrigger;
import com.pitchatent.blockentity.TentCoreBlockEntity;
import com.pitchatent.item.CanvasTarpItem;
import com.pitchatent.registry.ModCriteriaTriggers;
import com.pitchatent.sleepingbag.RestingSessionManager;
import com.pitchatent.sleepingbag.SleepingBagColor;
import com.pitchatent.sleepingbag.SleepingBagPart;
import com.pitchatent.sleepingbag.SleepingBagRespawnManager;
import com.pitchatent.sleepingbag.SleepingBagRules;
import com.pitchatent.sleepingbag.SleepingBagTier;
import com.pitchatent.sleepingbag.TentStandUpRules;
import com.pitchatent.tent.TentGeometry;
import com.pitchatent.tent.TentType;
import com.pitchatent.thermal.TentThermalService;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * Low-profile physical sleeping bag block supporting rolled (1x1) and unrolled (2x1) states,
 * 16 DyeColors + natural olive via BlockState (zero BlockEntity overhead, full Embeddium/Oculus
 * compatibility), Groundsheet clearance, Cozy Rest Mode inside complete tents, and outdoor
 * vanilla sleep without overwriting player respawn.
 */
public class SleepingBagBlock extends HorizontalDirectionalBlock {
    public static final EnumProperty<SleepingBagPart> PART =
            EnumProperty.create("part", SleepingBagPart.class);
    public static final EnumProperty<SleepingBagColor> COLOR =
            EnumProperty.create("color", SleepingBagColor.class);
    public static final BooleanProperty OCCUPIED = BlockStateProperties.OCCUPIED;

    // Low-profile VoxelShapes: sit flush at y=0 outside and rise cleanly above Groundsheet (GS_Y = 0.014)
    private static final VoxelShape BASIC_NS_SHAPE = Block.box(1.0D, 0.0D, 0.0D, 15.0D, 2.25D, 16.0D);
    private static final VoxelShape BASIC_EW_SHAPE = Block.box(0.0D, 0.0D, 1.0D, 16.0D, 2.25D, 15.0D);
    private static final VoxelShape BASIC_ROLLED_NS_SHAPE = Block.box(2.0D, 0.0D, 4.0D, 14.0D, 4.5D, 12.0D);
    private static final VoxelShape BASIC_ROLLED_EW_SHAPE = Block.box(4.0D, 0.0D, 2.0D, 12.0D, 4.5D, 14.0D);

    private static final VoxelShape INSULATED_NS_SHAPE = Block.box(0.5D, 0.0D, 0.0D, 15.5D, 3.25D, 16.0D);
    private static final VoxelShape INSULATED_EW_SHAPE = Block.box(0.0D, 0.0D, 0.5D, 16.0D, 3.25D, 15.5D);
    private static final VoxelShape INSULATED_ROLLED_NS_SHAPE = Block.box(1.5D, 0.0D, 3.5D, 14.5D, 5.5D, 12.5D);
    private static final VoxelShape INSULATED_ROLLED_EW_SHAPE = Block.box(3.5D, 0.0D, 1.5D, 12.5D, 5.5D, 14.5D);

    private final SleepingBagTier tier;

    public SleepingBagBlock(SleepingBagTier tier, Properties properties) {
        super(properties);
        this.tier = tier;
        this.registerDefaultState(this.stateDefinition.any()
                .setValue(FACING, Direction.NORTH)
                .setValue(PART, SleepingBagPart.ROLLED)
                .setValue(COLOR, SleepingBagColor.NATURAL)
                .setValue(OCCUPIED, false));
    }

    public SleepingBagTier getTier() {
        return this.tier;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, PART, COLOR, OCCUPIED);
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        Direction facing = state.getValue(FACING);
        boolean eastWest = facing.getAxis() == Direction.Axis.X;
        boolean insulated = this.tier.isInsulated();

        if (state.getValue(PART) == SleepingBagPart.ROLLED) {
            if (insulated) {
                return eastWest ? INSULATED_ROLLED_EW_SHAPE : INSULATED_ROLLED_NS_SHAPE;
            }
            return eastWest ? BASIC_ROLLED_EW_SHAPE : BASIC_ROLLED_NS_SHAPE;
        }
        if (insulated) {
            return eastWest ? INSULATED_EW_SHAPE : INSULATED_NS_SHAPE;
        }
        return eastWest ? BASIC_EW_SHAPE : BASIC_NS_SHAPE;
    }

    @Override
    public VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        if (state.getValue(PART).isUnrolled()) {
            return Shapes.empty();
        }
        return getShape(state, level, pos, context);
    }

    @Override
    public boolean isBed(BlockState state, BlockGetter level, BlockPos pos, @Nullable Entity player) {
        return state.getValue(PART).isUnrolled();
    }

    @Override
    public Direction getBedDirection(BlockState state, LevelReader level, BlockPos pos) {
        return state.getValue(FACING);
    }

    @Override
    public Optional<Vec3> getRespawnPosition(
            BlockState state,
            EntityType<?> type,
            LevelReader levelReader,
            BlockPos pos,
            float orientation,
            @Nullable LivingEntity entity
    ) {
        if (state.getValue(PART).isUnrolled() && levelReader instanceof Level level) {
            BlockPos headPos = resolveHeadPos(pos, state);
            Direction bedFacing = state.getValue(FACING);
            TentCoreBlockEntity core = findContainingTent(level, headPos, bedFacing);
            if (core != null) {
                Optional<Vec3> safeTentPos = findSafeTentStandUpPosition(level, core, headPos, bedFacing, entity);
                if (safeTentPos.isPresent()) {
                    return safeTentPos;
                }
            }
        }
        return super.getRespawnPosition(state, type, levelReader, pos, orientation, entity);
    }

    public static Optional<Vec3> findSafeTentStandUpPosition(
            Level level,
            TentCoreBlockEntity core,
            BlockPos headPos,
            Direction bedFacing,
            @Nullable Entity entity
    ) {
        return findSafeTentStandUpPosition(level, core, headPos, bedFacing, entity, Collections.emptySet());
    }

    /**
     * Finds a safe standing position strictly inside {@code core}'s interior floor ({@code localY == 0}),
     * prioritizing the full-headroom central ridge aisle closest to {@code headPos} so players never
     * wake up on top of the tent roof or remain trapped crawling under a sloped side wall.
     * Any cells in {@code excludedWorldCells} are skipped (used when multiple players wake up in the
     * same tent on the same tick so they spread across available interior aisle tiles).
     */
    public static Optional<Vec3> findSafeTentStandUpPosition(
            Level level,
            TentCoreBlockEntity core,
            BlockPos headPos,
            Direction bedFacing,
            @Nullable Entity entity,
            Set<BlockPos> excludedWorldCells
    ) {
        TentType type = core.getTentType();
        BlockPos corePos = core.getBlockPos();
        Direction tentFacing = core.getFacing();

        BlockPos footPos = resolveFootPos(headPos, bedFacing);
        Vec3 headLocal = TentGeometry.toLocalCoords(corePos, tentFacing, Vec3.atCenterOf(headPos));
        Vec3 footLocal = TentGeometry.toLocalCoords(corePos, tentFacing, Vec3.atCenterOf(footPos));

        int headLocalX = (int) Math.round(headLocal.x);
        int headLocalZ = (int) Math.round(headLocal.z);
        int footLocalX = (int) Math.round(footLocal.x);
        int footLocalZ = (int) Math.round(footLocal.z);

        EntityDimensions standingDims = entity != null
                ? entity.getDimensions(Pose.STANDING)
                : EntityType.PLAYER.getDimensions();

        Optional<TentStandUpRules.LocalCell> selected = TentStandUpRules.selectSafeStandUpCell(
                type.getMinX(),
                type.getMaxX(),
                type.getMinZ(),
                type.getMaxZ(),
                headLocalX,
                headLocalZ,
                footLocalX,
                footLocalZ,
                cell -> {
                    BlockPos worldPos = TentGeometry.toWorldPos(corePos, tentFacing, cell.toVec3i());
                    if (excludedWorldCells != null && excludedWorldCells.contains(worldPos)) {
                        return false;
                    }
                    return isStandableTentCell(level, worldPos, standingDims, entity);
                }
        );

        return selected.map(cell -> {
            BlockPos worldPos = TentGeometry.toWorldPos(corePos, tentFacing, cell.toVec3i());
            return new Vec3(worldPos.getX() + 0.5D, worldPos.getY(), worldPos.getZ() + 0.5D);
        });
    }

    private static boolean isStandableTentCell(
            Level level,
            BlockPos cellPos,
            EntityDimensions standingDims,
            @Nullable Entity entity
    ) {
        if (!level.isLoaded(cellPos) || !level.isLoaded(cellPos.above())) {
            return false;
        }
        BlockPos below = cellPos.below();
        if (!level.getBlockState(below).isFaceSturdy(level, below, Direction.UP)) {
            return false;
        }
        if (!level.getFluidState(cellPos).isEmpty() || !level.getFluidState(cellPos.above()).isEmpty()) {
            return false;
        }
        AABB standingBox = standingDims.makeBoundingBox(cellPos.getX() + 0.5D, cellPos.getY(), cellPos.getZ() + 0.5D);
        return level.noCollision(entity, standingBox);
    }

    @Override
    public void setBedOccupied(BlockState state, Level level, BlockPos pos, LivingEntity sleeper, boolean occupied) {
        if (!state.getValue(PART).isUnrolled()) {
            return;
        }
        BlockPos headPos = resolveHeadPos(pos, state);
        Direction bedFacing = state.getValue(FACING);
        BlockPos footPos = resolveFootPos(headPos, bedFacing);

        updateOccupiedFlag(level, headPos, occupied);
        updateOccupiedFlag(level, footPos, occupied);
    }

    private void updateOccupiedFlag(Level level, BlockPos targetPos, boolean occupied) {
        if (!level.isLoaded(targetPos)) {
            return;
        }
        BlockState current = level.getBlockState(targetPos);
        if (current.is(this) && current.getValue(PART).isUnrolled() && current.getValue(OCCUPIED) != occupied) {
            level.setBlock(targetPos, current.setValue(OCCUPIED, occupied), Block.UPDATE_ALL);
        }
    }

    public static BlockPos resolveHeadPos(BlockPos pos, BlockState state) {
        if (state.getValue(PART) == SleepingBagPart.FOOT) {
            return pos.relative(state.getValue(FACING));
        }
        return pos;
    }

    public static BlockPos resolveFootPos(BlockPos headPos, Direction bedFacing) {
        return headPos.relative(SleepingBagRules.computeFootDirection(bedFacing));
    }

    public ItemStack createItemStack(BlockState state) {
        ItemStack stack = new ItemStack(this.asItem());
        return CanvasTarpItem.setColor(stack, state.getValue(COLOR).toDyeColor());
    }

    @Override
    public ItemStack getCloneItemStack(BlockState state, HitResult target, BlockGetter level, BlockPos pos, Player player) {
        return createItemStack(state);
    }

    @Override
    public InteractionResult use(
            BlockState state,
            Level level,
            BlockPos pos,
            Player player,
            InteractionHand hand,
            BlockHitResult hit
    ) {
        if (hand != InteractionHand.MAIN_HAND) {
            return InteractionResult.PASS;
        }

        // 1. Shift + Right-Click: roll up (TACTILE) or pick up (ROLLED / INSTANT)
        if (player.isShiftKeyDown()) {
            return handleSneakInteraction(state, level, pos, player);
        }

        // 2. Rolled state -> tactile unroll in the direction the player is looking
        if (state.getValue(PART) == SleepingBagPart.ROLLED) {
            return handleUnrollInteraction(state, level, pos, player);
        }

        // 3. Unrolled state -> Cozy Rest Mode inside complete tent OR direct outdoor sleep
        return handleSleepOrRestInteraction(state, level, pos, player);
    }

    private InteractionResult handleSneakInteraction(BlockState state, Level level, BlockPos pos, Player player) {
        boolean emptyMainHand = player.getMainHandItem().isEmpty();
        boolean occupied = isOccupiedPair(level, pos, state);

        SleepingBagRules.SneakPickupAction action = SleepingBagRules.resolveSneakAction(
                Config.sleepingBagPlacementMode,
                state.getValue(PART),
                emptyMainHand,
                occupied
        );

        if (action == SleepingBagRules.SneakPickupAction.NONE) {
            if (occupied && emptyMainHand && !level.isClientSide) {
                player.displayClientMessage(Component.translatable("block.minecraft.bed.occupied"), true);
                return InteractionResult.CONSUME;
            }
            return InteractionResult.PASS;
        }

        if (!level.isClientSide) {
            BlockPos headPos = resolveHeadPos(pos, state);
            BlockState headState = level.getBlockState(headPos);
            if (!headState.is(this)) {
                headState = state;
                headPos = pos;
            }
            Direction bedFacing = headState.getValue(FACING);
            BlockPos footPos = resolveFootPos(headPos, bedFacing);

            if (action == SleepingBagRules.SneakPickupAction.ROLL_UP) {
                SleepingBagRespawnManager.onSleepingBagRemoved(level, headPos, headState);
                // Update HEAD to ROLLED first so FOOT#onRemove sees PART != HEAD and never triggers destroyBlock
                BlockState rolledState = headState
                        .setValue(PART, SleepingBagPart.ROLLED)
                        .setValue(OCCUPIED, false);
                level.setBlock(headPos, rolledState, Block.UPDATE_ALL);
                if (level.getBlockState(footPos).is(this)) {
                    level.setBlock(footPos, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL | Block.UPDATE_SUPPRESS_DROPS);
                }
                level.playSound(null, headPos, SoundEvents.WOOL_PLACE, SoundSource.BLOCKS, 0.75F, 1.15F);
            } else {
                SleepingBagRespawnManager.onSleepingBagRemoved(level, headPos, headState);
                // Remove HEAD first so HEAD#onRemove cleans FOOT without drops and FOOT#onRemove sees AIR at headPos
                ItemStack pickedUp = createItemStack(headState);
                level.setBlock(headPos, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL | Block.UPDATE_SUPPRESS_DROPS);
                if (headState.getValue(PART).isUnrolled() && level.getBlockState(footPos).is(this)) {
                    level.setBlock(footPos, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL | Block.UPDATE_SUPPRESS_DROPS);
                }
                if (!player.getInventory().add(pickedUp) && !pickedUp.isEmpty()) {
                    player.drop(pickedUp, false);
                }
                level.playSound(null, headPos, SoundEvents.WOOL_BREAK, SoundSource.BLOCKS, 0.75F, 1.1F);
            }
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    private InteractionResult handleUnrollInteraction(BlockState state, Level level, BlockPos headPos, Player player) {
        Direction unrollDir = player.getDirection();
        BlockPos footPos = headPos.relative(unrollDir);

        BlockState footExisting = level.getBlockState(footPos);
        boolean footReplaceable = footExisting.canBeReplaced();
        boolean footFluidFree = level.getFluidState(footPos).isEmpty();
        BlockPos belowFoot = footPos.below();
        boolean footSupportSturdy = level.getBlockState(belowFoot).isFaceSturdy(level, belowFoot, Direction.UP);

        SleepingBagRules.PlacementValidation validation = SleepingBagRules.validateUnroll(
                footReplaceable,
                footFluidFree,
                footSupportSturdy
        );

        if (validation != SleepingBagRules.PlacementValidation.VALID) {
            if (!level.isClientSide) {
                String msgKey = validation == SleepingBagRules.PlacementValidation.FOOT_OBSTRUCTED
                        ? "message.pitchatent.sleeping_bag_unroll_obstructed"
                        : "message.pitchatent.sleeping_bag_unroll_no_support";
                player.displayClientMessage(Component.translatable(msgKey), true);
            }
            return InteractionResult.sidedSuccess(level.isClientSide);
        }

        if (!level.isClientSide) {
            Direction bedFacing = SleepingBagRules.computeBedFacingForUnroll(unrollDir);
            SleepingBagColor color = state.getValue(COLOR);
            BlockState headState = this.defaultBlockState()
                    .setValue(FACING, bedFacing)
                    .setValue(PART, SleepingBagPart.HEAD)
                    .setValue(COLOR, color)
                    .setValue(OCCUPIED, false);
            BlockState footState = headState.setValue(PART, SleepingBagPart.FOOT);

            level.setBlock(headPos, headState, Block.UPDATE_ALL);
            level.setBlock(footPos, footState, Block.UPDATE_ALL);
            level.playSound(null, headPos, SoundEvents.WOOL_PLACE, SoundSource.BLOCKS, 0.85F, 0.9F);

            if (player instanceof ServerPlayer serverPlayer) {
                ModCriteriaTriggers.TENT_ACTION.trigger(serverPlayer, TentActionTrigger.Action.UNROLL_SLEEPING_BAG);
                if (color != SleepingBagColor.NATURAL) {
                    ModCriteriaTriggers.TENT_ACTION.trigger(serverPlayer, TentActionTrigger.Action.USE_DYED_FABRIC);
                }
            }
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    private InteractionResult handleSleepOrRestInteraction(BlockState state, Level level, BlockPos pos, Player player) {
        BlockPos headPos = resolveHeadPos(pos, state);
        BlockState headState = level.getBlockState(headPos);
        if (!headState.is(this) || headState.getValue(PART) != SleepingBagPart.HEAD) {
            return InteractionResult.PASS;
        }

        if (isOccupiedPair(level, headPos, headState)) {
            if (!level.isClientSide) {
                player.displayClientMessage(Component.translatable("block.minecraft.bed.occupied"), true);
            }
            return InteractionResult.sidedSuccess(level.isClientSide);
        }

        if (level.isClientSide) {
            return InteractionResult.SUCCESS;
        }

        if (!(player instanceof ServerPlayer serverPlayer)) {
            return InteractionResult.CONSUME;
        }

        if (RestingSessionManager.isResting(serverPlayer)) {
            return InteractionResult.CONSUME;
        }

        // Check if this sleeping bag lies inside a complete Pitch A Tent shelter
        TentCoreBlockEntity core = findContainingTent(level, headPos, headState.getValue(FACING));
        if (core != null) {
            if (!serverPlayer.isCreative()
                    && RestingSessionManager.hasMonstersNearby(serverPlayer.serverLevel(), serverPlayer, headPos)) {
                serverPlayer.displayClientMessage(Player.BedSleepingProblem.NOT_SAFE.getMessage(), true);
                return InteractionResult.CONSUME;
            }
            RestingSessionManager.startResting(serverPlayer, headPos, headState.getValue(FACING), this.tier, core);
            ModCriteriaTriggers.TENT_ACTION.trigger(serverPlayer, TentActionTrigger.Action.REST_IN_TENT);
            return InteractionResult.CONSUME;
        }

        // Outside a tent: safe dimension check (never explode) + direct vanilla sleep without overwriting respawn
        if (!level.dimensionType().bedWorks()) {
            serverPlayer.displayClientMessage(Component.translatable("message.pitchatent.sleeping_bag_dimension_blocked"), true);
            return InteractionResult.CONSUME;
        }

        tryStartVanillaSleep(serverPlayer, headPos);
        return InteractionResult.CONSUME;
    }

    /**
     * Triggers vanilla sleep on {@code headPos} (respawn overwrite is cleanly cancelled in
     * {@link com.pitchatent.sleepingbag.SleepingBagEvents}) and displays any vanilla failure
     * message (monsters nearby, daytime, obstructed, etc.) in the action bar.
     */
    public static boolean tryStartVanillaSleep(ServerPlayer serverPlayer, BlockPos headPos) {
        final boolean[] succeeded = {true};
        serverPlayer.startSleepInBed(headPos).ifLeft(problem -> {
            succeeded[0] = false;
            if (problem != null && problem.getMessage() != null) {
                serverPlayer.displayClientMessage(problem.getMessage(), true);
            }
        });
        return succeeded[0];
    }

    @Nullable
    public static TentCoreBlockEntity findContainingTent(Level level, BlockPos headPos, Direction bedFacing) {
        TentCoreBlockEntity core = TentThermalService.findContainingCompleteTent(level, Vec3.atCenterOf(headPos));
        if (core != null) {
            return core;
        }
        BlockPos footPos = resolveFootPos(headPos, bedFacing);
        return TentThermalService.findContainingCompleteTent(level, Vec3.atCenterOf(footPos));
    }

    private boolean isOccupiedPair(Level level, BlockPos pos, BlockState state) {
        if (state.getValue(OCCUPIED)) {
            return true;
        }
        if (!state.getValue(PART).isUnrolled()) {
            return false;
        }
        BlockPos headPos = resolveHeadPos(pos, state);
        BlockPos footPos = resolveFootPos(headPos, state.getValue(FACING));
        BlockState headState = level.getBlockState(headPos);
        BlockState footState = level.getBlockState(footPos);
        return (headState.is(this) && headState.getValue(OCCUPIED))
                || (footState.is(this) && footState.getValue(OCCUPIED));
    }

    @Override
    public BlockState updateShape(
            BlockState state,
            Direction direction,
            BlockState neighborState,
            LevelAccessor level,
            BlockPos pos,
            BlockPos neighborPos
    ) {
        if (direction == Direction.DOWN && !neighborState.isFaceSturdy(level, neighborPos, Direction.UP)) {
            return Blocks.AIR.defaultBlockState();
        }
        SleepingBagPart part = state.getValue(PART);
        if (part == SleepingBagPart.HEAD) {
            Direction toFoot = SleepingBagRules.computeFootDirection(state.getValue(FACING));
            if (direction == toFoot && (!neighborState.is(this) || neighborState.getValue(PART) != SleepingBagPart.FOOT)) {
                return Blocks.AIR.defaultBlockState();
            }
        } else if (part == SleepingBagPart.FOOT) {
            Direction toHead = state.getValue(FACING);
            if (direction == toHead && (!neighborState.is(this) || neighborState.getValue(PART) != SleepingBagPart.HEAD)) {
                return Blocks.AIR.defaultBlockState();
            }
        }
        return super.updateShape(state, direction, neighborState, level, pos, neighborPos);
    }

    @Override
    public void playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
        if (!level.isClientSide && state.getValue(PART) == SleepingBagPart.FOOT) {
            BlockPos headPos = resolveHeadPos(pos, state);
            BlockState headState = level.getBlockState(headPos);
            if (headState.is(this) && headState.getValue(PART) == SleepingBagPart.HEAD) {
                RestingSessionManager.onSleepingBagRemoved(level, headPos, headState);
                SleepingBagRespawnManager.onSleepingBagRemoved(level, headPos, headState);
                level.setBlock(headPos, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL | Block.UPDATE_SUPPRESS_DROPS);
                level.levelEvent(player, 2001, headPos, Block.getId(headState));
                if (!player.isCreative()) {
                    Block.popResource(level, headPos, createItemStack(headState));
                }
            }
        }
        super.playerWillDestroy(level, pos, state, player);
    }

    @Override
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean isMoving) {
        if (!state.is(newState.getBlock()) && !level.isClientSide) {
            RestingSessionManager.onSleepingBagRemoved(level, pos, state);
            SleepingBagRespawnManager.onSleepingBagRemoved(level, pos, state);

            SleepingBagPart part = state.getValue(PART);
            if (part == SleepingBagPart.HEAD) {
                BlockPos footPos = resolveFootPos(pos, state.getValue(FACING));
                BlockState footState = level.getBlockState(footPos);
                if (footState.is(this) && footState.getValue(PART) == SleepingBagPart.FOOT) {
                    level.setBlock(footPos, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL | Block.UPDATE_SUPPRESS_DROPS);
                }
            } else if (part == SleepingBagPart.FOOT) {
                // Non-player removal of FOOT (e.g. explosion / fluid / support lost): destroy HEAD with drop
                BlockPos headPos = resolveHeadPos(pos, state);
                BlockState headState = level.getBlockState(headPos);
                if (headState.is(this) && headState.getValue(PART) == SleepingBagPart.HEAD) {
                    level.destroyBlock(headPos, true);
                }
            }
        }
        super.onRemove(state, level, pos, newState, isMoving);
    }

    @Override
    public List<ItemStack> getDrops(BlockState state, LootParams.Builder builder) {
        // Only ROLLED and HEAD drop the item; FOOT drops nothing to prevent any duplication
        if (state.getValue(PART) == SleepingBagPart.FOOT) {
            return Collections.emptyList();
        }
        return List.of(createItemStack(state));
    }
}
