package com.pitchatent.block;

import com.pitchatent.Config;
import com.pitchatent.blockentity.TentCoreBlockEntity;
import com.pitchatent.item.CampingHammerItem;
import com.pitchatent.registry.ModItems;
import com.pitchatent.tent.GroundsheetState;
import com.pitchatent.tent.StakeStage;
import com.pitchatent.tent.TentCorner;
import com.pitchatent.tent.TentGeometry;
import com.pitchatent.tent.TentStage;
import com.pitchatent.tent.TentType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

public class TentStakeBlock extends Block implements ITentPartBlock {
    public static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;
    public static final EnumProperty<TentCorner> CORNER = EnumProperty.create("corner", TentCorner.class);
    public static final EnumProperty<StakeStage> STAGE = EnumProperty.create("stage", StakeStage.class);
    public static final IntegerProperty DRIVE_LEVEL = IntegerProperty.create("drive_level", 0, 3);

    private static final VoxelShape SHAPE_MARKER = Block.box(5.0, 0.0, 5.0, 11.0, 10.0, 11.0);
    private static final VoxelShape[] SHAPES_LOOSE = new VoxelShape[]{
            Block.box(5.0, 0.0, 5.0, 11.0, 10.5, 11.0),
            Block.box(5.0, 0.0, 5.0, 11.0, 9.4, 11.0),
            Block.box(5.0, 0.0, 5.0, 11.0, 8.3, 11.0),
            Block.box(5.0, 0.0, 5.0, 11.0, 7.2, 11.0)
    };
    private static final VoxelShape[] COLLISIONS_LOOSE = new VoxelShape[]{
            Block.box(6.5, 0.0, 6.5, 9.5, 10.0, 9.5),
            Block.box(6.5, 0.0, 6.5, 9.5, 8.9, 9.5),
            Block.box(6.5, 0.0, 6.5, 9.5, 7.8, 9.5),
            Block.box(6.5, 0.0, 6.5, 9.5, 6.7, 9.5)
    };
    private static final VoxelShape SHAPE_HAMMERED = Block.box(5.0, 0.0, 5.0, 11.0, 6.0, 11.0);
    private static final VoxelShape COLLISION_HAMMERED = Block.box(6.5, 0.0, 6.5, 9.5, 5.5, 9.5);

    private final TentType tentType;

    public TentStakeBlock(TentType tentType, Properties properties) {
        super(properties);
        this.tentType = tentType;
        this.registerDefaultState(this.stateDefinition.any()
                .setValue(FACING, Direction.NORTH)
                .setValue(CORNER, TentCorner.FL)
                .setValue(STAGE, StakeStage.MARKER)
                .setValue(DRIVE_LEVEL, 0));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, CORNER, STAGE, DRIVE_LEVEL);
    }

    @Override
    public TentType getTentType() {
        return this.tentType;
    }

    @Override
    public BlockPos resolveCorePos(BlockPos pos, BlockState state) {
        Direction facing = state.getValue(FACING);
        TentCorner corner = state.getValue(CORNER);
        return TentGeometry.toCorePos(pos, facing, this.tentType.getCornerOffset(corner));
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return switch (state.getValue(STAGE)) {
            case MARKER -> SHAPE_MARKER;
            case LOOSE -> SHAPES_LOOSE[state.getValue(DRIVE_LEVEL)];
            case HAMMERED, TARP_LOOSE, TARP_TIGHT -> SHAPE_HAMMERED;
        };
    }

    @Override
    public VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return switch (state.getValue(STAGE)) {
            case MARKER -> Shapes.empty();
            case LOOSE -> COLLISIONS_LOOSE[state.getValue(DRIVE_LEVEL)];
            case HAMMERED, TARP_LOOSE, TARP_TIGHT -> COLLISION_HAMMERED;
        };
    }

    @Override
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        if (hand != InteractionHand.MAIN_HAND) {
            return InteractionResult.PASS;
        }
        TentCoreBlockEntity core = getCoreBlockEntity(level, pos, state);
        if (core == null) {
            return InteractionResult.PASS;
        }

        ItemStack stack = player.getItemInHand(hand);
        if (player.isShiftKeyDown()) {
            GroundsheetState.SneakAction action = GroundsheetState.resolveSneakAction(
                    stack.getItem() instanceof CampingHammerItem,
                    stack.isEmpty(),
                    core.getStage() == TentStage.COMPLETE,
                    core.hasGroundsheet(),
                    false,
                    Config.requireHammerToDisassemble
            );
            if (action == GroundsheetState.SneakAction.DISASSEMBLE_TENT) {
                if (!level.isClientSide) {
                    core.disassemble(player);
                }
                return InteractionResult.sidedSuccess(level.isClientSide);
            }
            if (action == GroundsheetState.SneakAction.REMOVE_GROUNDSHEET) {
                return core.handleGroundsheetRemove(player);
            }
            return InteractionResult.PASS;
        }

        return core.handleStakeInteract(state.getValue(CORNER), player, hand, stack);
    }

    @Override
    public void playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
        if (!level.isClientSide && player.isCreative()) {
            TentCoreBlockEntity core = getCoreBlockEntity(level, pos, state);
            if (core != null && !core.isDisassembling()) {
                core.disassemble(player);
            }
        }
        super.playerWillDestroy(level, pos, state, player);
    }

    @Override
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston) {
        if (!state.is(newState.getBlock()) && !level.isClientSide) {
            TentCoreBlockEntity core = getCoreBlockEntity(level, pos, state);
            if (core != null && !core.isDisassembling()) {
                core.disassembleAndDrop(pos);
            }
        }
        super.onRemove(state, level, pos, newState, movedByPiston);
    }

    @Override
    public ItemStack getCloneItemStack(BlockState state, HitResult target, BlockGetter level, BlockPos pos, Player player) {
        return new ItemStack(ModItems.TENT_STAKE.get());
    }
}
