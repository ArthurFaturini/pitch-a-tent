package com.pitchatent.block;

import com.pitchatent.Config;
import com.pitchatent.blockentity.TentCoreBlockEntity;
import com.pitchatent.item.CampingHammerItem;
import com.pitchatent.registry.ModItems;
import com.pitchatent.tent.GroundsheetState;
import com.pitchatent.tent.PoleStage;
import com.pitchatent.tent.TentPoleEnd;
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
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

public class TentCoreBlock extends Block implements EntityBlock, ITentPartBlock {
    public static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;
    public static final EnumProperty<PoleStage> POLE_STAGE = EnumProperty.create("pole_stage", PoleStage.class);

    private static final VoxelShape SHAPE_MARKER = Block.box(5.0, 0.0, 5.0, 11.0, 16.0, 11.0);
    private static final VoxelShape SHAPE_POLE = Block.box(6.0, 0.0, 6.0, 10.0, 16.0, 10.0);
    private static final VoxelShape COLLISION_POLE = Block.box(7.0, 0.0, 7.0, 9.0, 16.0, 9.0);

    private final TentType tentType;

    public TentCoreBlock(TentType tentType, Properties properties) {
        super(properties);
        this.tentType = tentType;
        this.registerDefaultState(this.stateDefinition.any()
                .setValue(FACING, Direction.NORTH)
                .setValue(POLE_STAGE, PoleStage.EMPTY));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, POLE_STAGE);
    }

    @Override
    public TentType getTentType() {
        return this.tentType;
    }

    @Override
    public BlockPos resolveCorePos(BlockPos pos, BlockState state) {
        return pos;
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new TentCoreBlockEntity(pos, state);
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return switch (state.getValue(POLE_STAGE)) {
            case EMPTY -> Shapes.empty();
            case MARKER -> SHAPE_MARKER;
            case LOOSE, HAMMERED -> SHAPE_POLE;
        };
    }

    @Override
    public VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return switch (state.getValue(POLE_STAGE)) {
            case EMPTY, MARKER -> Shapes.empty();
            case LOOSE, HAMMERED -> COLLISION_POLE;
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

        return core.handlePoleInteract(TentPoleEnd.FRONT, player, hand, stack);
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
            if (level.getBlockEntity(pos) instanceof TentCoreBlockEntity core && !core.isDisassembling()) {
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
