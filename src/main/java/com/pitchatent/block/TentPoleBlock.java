package com.pitchatent.block;

import com.pitchatent.Config;
import com.pitchatent.blockentity.TentCoreBlockEntity;
import com.pitchatent.item.CampingHammerItem;
import com.pitchatent.registry.ModItems;
import com.pitchatent.tent.GroundsheetState;
import com.pitchatent.tent.PoleStage;
import com.pitchatent.tent.TentGeometry;
import com.pitchatent.tent.TentPoleSlot;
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

public class TentPoleBlock extends Block implements ITentPartBlock {
    public static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;
    public static final EnumProperty<TentPoleSlot> SLOT = EnumProperty.create("slot", TentPoleSlot.class);
    public static final EnumProperty<PoleStage> STAGE = EnumProperty.create("stage", PoleStage.class);
    public static final IntegerProperty DRIVE_LEVEL = IntegerProperty.create("drive_level", 0, 3);

    private static final VoxelShape SHAPE_MARKER = Block.box(5.5, 0.0, 5.5, 10.5, 16.0, 10.5);
    private static final VoxelShape SHAPE_POLE_FULL = Block.box(6.0, 0.0, 6.0, 10.0, 16.0, 10.0);
    private static final VoxelShape SHAPE_POLE_TOP_HAMMERED = Block.box(6.0, 0.0, 6.0, 10.0, 16.0, 10.0);
    private static final VoxelShape COLLISION_POLE_FULL = Block.box(7.0, 0.0, 7.0, 9.0, 16.0, 9.0);
    private static final VoxelShape COLLISION_POLE_TOP_HAMMERED = Block.box(7.0, 0.0, 7.0, 9.0, 16.0, 9.0);

    private final TentType tentType;

    public TentPoleBlock(TentType tentType, Properties properties) {
        super(properties);
        this.tentType = tentType;
        this.registerDefaultState(this.stateDefinition.any()
                .setValue(FACING, Direction.NORTH)
                .setValue(SLOT, TentPoleSlot.BACK_BASE)
                .setValue(STAGE, PoleStage.MARKER)
                .setValue(DRIVE_LEVEL, 0));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, SLOT, STAGE, DRIVE_LEVEL);
    }

    @Override
    public TentType getTentType() {
        return this.tentType;
    }

    @Override
    public BlockPos resolveCorePos(BlockPos pos, BlockState state) {
        Direction facing = state.getValue(FACING);
        TentPoleSlot slot = state.getValue(SLOT);
        return TentGeometry.toCorePos(pos, facing, this.tentType.getPoleOffset(slot));
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        PoleStage stage = state.getValue(STAGE);
        return switch (stage) {
            case EMPTY -> Shapes.empty();
            case MARKER -> SHAPE_MARKER;
            case LOOSE -> SHAPE_POLE_FULL;
            case HAMMERED -> state.getValue(SLOT).isTop() ? SHAPE_POLE_TOP_HAMMERED : SHAPE_POLE_FULL;
        };
    }

    @Override
    public VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        PoleStage stage = state.getValue(STAGE);
        return switch (stage) {
            case EMPTY, MARKER -> Shapes.empty();
            case LOOSE -> COLLISION_POLE_FULL;
            case HAMMERED -> state.getValue(SLOT).isTop() ? COLLISION_POLE_TOP_HAMMERED : COLLISION_POLE_FULL;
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
                    true,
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

        return core.handlePoleInteract(state.getValue(SLOT).getEnd(), player, hand, stack);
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
        return new ItemStack(ModItems.TENT_POLE.get());
    }
}
