package com.pitchatent.block;

import com.pitchatent.blockentity.TentCoreBlockEntity;
import com.pitchatent.item.CampingHammerItem;
import com.pitchatent.registry.ModItems;
import com.pitchatent.tent.TentCanvasPart;
import com.pitchatent.tent.TentGeometry;
import com.pitchatent.tent.TentStage;
import com.pitchatent.tent.TentType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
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
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.EnumMap;
import java.util.Map;

public class TentCanvasBlock extends Block implements ITentPartBlock {
    public static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;
    public static final EnumProperty<TentCanvasPart> PART = EnumProperty.create("part", TentCanvasPart.class);
    public static final BooleanProperty TENSIONED = BooleanProperty.create("tensioned");

    private static final VoxelShape BASE_WALL = Shapes.or(
            Block.box(8.0, 0.0, 0.0, 14.0, 8.0, 16.0),
            Block.box(12.0, 8.0, 0.0, 16.0, 16.0, 16.0)
    );
    private static final VoxelShape BASE_BACK = Block.box(0.0, 0.0, 0.0, 16.0, 16.0, 2.0);
    private static final VoxelShape BASE_ROOF_SHAPE = Shapes.or(
            Block.box(0.0, 0.0, 0.0, 6.0, 8.0, 16.0),
            Block.box(4.0, 8.0, 0.0, 12.0, 13.0, 16.0),
            Block.box(10.0, 13.0, 0.0, 16.0, 16.0, 16.0)
    );
    // Inner half stays above y=1.8125m (1 + 13/16) so players (1.8m) walk through comfortably while blocking rain.
    private static final VoxelShape BASE_ROOF_COLLISION = Shapes.or(
            Block.box(0.0, 8.0, 0.0, 8.0, 16.0, 16.0),
            Block.box(8.0, 13.0, 0.0, 16.0, 16.0, 16.0)
    );
    private static final VoxelShape BASE_RIDGE = Block.box(0.0, 2.0, 0.0, 16.0, 7.0, 16.0);
    // Support shape reaches y=0.0 at center (6..10) so vanilla Lantern / Soul Lantern can hang beneath the ridge
    // via Block.canSupportCenter(DOWN) without lowering player collision headroom.
    private static final VoxelShape RIDGE_SUPPORT_SHAPE = Shapes.or(
            BASE_RIDGE,
            Block.box(6.0, 0.0, 6.0, 10.0, 7.0, 10.0)
    );

    private static final Map<Direction, VoxelShape> WALL_SHAPES = buildRotatedShapes(BASE_WALL);
    private static final Map<Direction, VoxelShape> BACK_SHAPES = buildRotatedShapes(BASE_BACK);
    private static final Map<Direction, VoxelShape> ROOF_SHAPES = buildRotatedShapes(BASE_ROOF_SHAPE);
    private static final Map<Direction, VoxelShape> ROOF_COLLISIONS = buildRotatedShapes(BASE_ROOF_COLLISION);
    private static final Map<Direction, VoxelShape> RIDGE_SHAPES = buildRotatedShapes(BASE_RIDGE);

    private final TentType tentType;

    public TentCanvasBlock(TentType tentType, Properties properties) {
        super(properties);
        this.tentType = tentType;
        this.registerDefaultState(this.stateDefinition.any()
                .setValue(FACING, Direction.NORTH)
                .setValue(PART, TentCanvasPart.RIDGE_0)
                .setValue(TENSIONED, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, PART, TENSIONED);
    }

    @Override
    public TentType getTentType() {
        return this.tentType;
    }

    @Override
    public BlockPos resolveCorePos(BlockPos pos, BlockState state) {
        Direction facing = state.getValue(FACING);
        TentCanvasPart part = state.getValue(PART);
        return TentGeometry.toCorePos(pos, facing, this.tentType.getCanvasOffset(part));
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        TentCanvasPart part = state.getValue(PART);
        Direction rotDir = effectiveDirection(state.getValue(FACING), part);
        return switch (part.getCategory()) {
            case WALL -> WALL_SHAPES.get(rotDir);
            case BACK -> BACK_SHAPES.get(rotDir);
            case ROOF -> ROOF_SHAPES.get(rotDir);
            case RIDGE -> RIDGE_SHAPES.get(rotDir);
        };
    }

    @Override
    public VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        TentCanvasPart part = state.getValue(PART);
        Direction rotDir = effectiveDirection(state.getValue(FACING), part);
        return switch (part.getCategory()) {
            case WALL -> WALL_SHAPES.get(rotDir);
            case BACK -> BACK_SHAPES.get(rotDir);
            case ROOF -> ROOF_COLLISIONS.get(rotDir);
            case RIDGE -> RIDGE_SHAPES.get(rotDir);
        };
    }

    @Override
    public VoxelShape getBlockSupportShape(BlockState state, BlockGetter level, BlockPos pos) {
        if (state.getValue(PART).getCategory() == TentCanvasPart.ShapeCategory.RIDGE) {
            return RIDGE_SUPPORT_SHAPE;
        }
        return super.getBlockSupportShape(state, level, pos);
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
        if (player.isShiftKeyDown() && (stack.isEmpty() || stack.getItem() instanceof CampingHammerItem)) {
            if (!level.isClientSide) {
                core.disassemble(player);
            }
            return InteractionResult.sidedSuccess(level.isClientSide);
        }

        if (core.getStage() == TentStage.TARP_TENSION && stack.isEmpty()) {
            if (!level.isClientSide) {
                player.displayClientMessage(
                        Component.translatable("message.pitchatent.tarp_need_tension", core.countTightenedCorners(), 4),
                        true
                );
            }
            return InteractionResult.sidedSuccess(level.isClientSide);
        }

        return InteractionResult.PASS;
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
        return new ItemStack(ModItems.CANVAS_TARP.get());
    }

    private static Direction effectiveDirection(Direction facing, TentCanvasPart part) {
        Direction sanitized = TentGeometry.sanitizeFacing(facing);
        return part.isMirroredRight() ? sanitized.getOpposite() : sanitized;
    }

    private static Map<Direction, VoxelShape> buildRotatedShapes(VoxelShape northShape) {
        EnumMap<Direction, VoxelShape> map = new EnumMap<>(Direction.class);
        VoxelShape current = northShape;
        map.put(Direction.NORTH, current);
        current = rotateClockwise90(current);
        map.put(Direction.EAST, current);
        current = rotateClockwise90(current);
        map.put(Direction.SOUTH, current);
        current = rotateClockwise90(current);
        map.put(Direction.WEST, current);
        return map;
    }

    private static VoxelShape rotateClockwise90(VoxelShape shape) {
        VoxelShape[] result = new VoxelShape[]{Shapes.empty()};
        shape.forAllBoxes((minX, minY, minZ, maxX, maxY, maxZ) -> {
            VoxelShape rotated = Shapes.box(1.0 - maxZ, minY, minX, 1.0 - minZ, maxY, maxX);
            result[0] = Shapes.or(result[0], rotated);
        });
        return result[0];
    }
}
