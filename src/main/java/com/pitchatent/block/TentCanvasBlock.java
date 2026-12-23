package com.pitchatent.block;

import com.pitchatent.Config;
import com.pitchatent.blockentity.TentCoreBlockEntity;
import com.pitchatent.item.CampingHammerItem;
import com.pitchatent.item.CanvasTarpItem;
import com.pitchatent.item.GroundsheetItem;
import com.pitchatent.registry.ModItems;
import com.pitchatent.tent.GroundsheetState;
import com.pitchatent.tent.TentCanvasPart;
import com.pitchatent.tent.TentDoorState;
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
import net.minecraft.world.level.block.RenderShape;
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
    public static final EnumProperty<TentDoorState> DOOR_STATE = EnumProperty.create("door_state", TentDoorState.class);

    // Canonical side orientation (x=0 = inner face toward dx=0 center axis, x=16 = outer face toward stakes).
    // Matches RIGHT side (dx=+1 / dx=+2) when facing=NORTH (+dz = -Z):
    // - Middle (dz=1,2): z=0..16
    // - Front end (dz=0): 7..16 along +dz -> z=0..9 (leaves z=9..16 front exterior empty)
    // - Back end (dz=3):  0..9  along +dz -> z=7..16 (leaves z=0..7 back exterior empty)
    private static final VoxelShape BASE_ROOF_MID = makeRoofShape(0.0, 16.0);
    private static final VoxelShape BASE_ROOF_FRONT = makeRoofShape(0.0, 9.0);
    private static final VoxelShape BASE_ROOF_BACK = makeRoofShape(7.0, 16.0);
    private static final VoxelShape BASE_WALL = Block.box(0.0, 0.0, 0.0, 8.0, 10.0, 16.0);

    // Door shapes aligned along the pole line (z=7..9, symmetric around z=8):
    // - CLOSED: full 2px solid barrier blocking players & mobs
    // - PARTIAL: discreet outer half-flap selection hitbox (collision is empty)
    // - OPEN: discreet 4px rolled-back outer strip selection hitbox (collision is empty, never blocks interior clicks)
    private static final VoxelShape BASE_DOOR_CLOSED = Block.box(0.0, 0.0, 7.0, 16.0, 16.0, 9.0);
    private static final VoxelShape BASE_DOOR_PARTIAL_SHAPE = Block.box(7.0, 0.0, 7.0, 16.0, 15.0, 9.0);
    private static final VoxelShape BASE_DOOR_OPEN_SHAPE = Block.box(12.0, 0.0, 7.0, 16.0, 14.0, 9.0);

    // Center ridge at y=0..3 covering center [4..12]: blocks rain and natively supports hanging Lantern / Soul Lantern.
    private static final VoxelShape BASE_RIDGE_MID = Block.box(4.0, 0.0, 0.0, 12.0, 3.0, 16.0);
    private static final VoxelShape BASE_RIDGE_FRONT = Block.box(4.0, 0.0, 0.0, 12.0, 3.0, 9.0);
    private static final VoxelShape BASE_RIDGE_BACK = Block.box(4.0, 0.0, 7.0, 12.0, 3.0, 16.0);

    private static final Map<Direction, VoxelShape> ROOF_MID_SHAPES = buildRotatedShapes(BASE_ROOF_MID);
    private static final Map<Direction, VoxelShape> ROOF_FRONT_SHAPES = buildRotatedShapes(BASE_ROOF_FRONT);
    private static final Map<Direction, VoxelShape> ROOF_BACK_SHAPES = buildRotatedShapes(BASE_ROOF_BACK);
    private static final Map<Direction, VoxelShape> WALL_SHAPES = buildRotatedShapes(BASE_WALL);
    private static final Map<Direction, VoxelShape> DOOR_CLOSED_SHAPES = buildRotatedShapes(BASE_DOOR_CLOSED);
    private static final Map<Direction, VoxelShape> DOOR_PARTIAL_SHAPES = buildRotatedShapes(BASE_DOOR_PARTIAL_SHAPE);
    private static final Map<Direction, VoxelShape> DOOR_OPEN_SHAPES = buildRotatedShapes(BASE_DOOR_OPEN_SHAPE);
    private static final Map<Direction, VoxelShape> RIDGE_MID_SHAPES = buildRotatedShapes(BASE_RIDGE_MID);
    private static final Map<Direction, VoxelShape> RIDGE_FRONT_SHAPES = buildRotatedShapes(BASE_RIDGE_FRONT);
    private static final Map<Direction, VoxelShape> RIDGE_BACK_SHAPES = buildRotatedShapes(BASE_RIDGE_BACK);

    private static VoxelShape makeRoofShape(double minZ, double maxZ) {
        return Shapes.or(
                Block.box(0.0, 9.0, minZ, 8.0, 13.0, maxZ),
                Block.box(8.0, 0.0, minZ, 13.0, 7.0, maxZ)
        );
    }

    private final TentType tentType;

    public TentCanvasBlock(TentType tentType, Properties properties) {
        super(properties);
        this.tentType = tentType;
        this.registerDefaultState(this.stateDefinition.any()
                .setValue(FACING, Direction.NORTH)
                .setValue(PART, TentCanvasPart.RIDGE_0)
                .setValue(TENSIONED, false)
                .setValue(DOOR_STATE, TentDoorState.CLOSED));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, PART, TENSIONED, DOOR_STATE);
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
    public RenderShape getRenderShape(BlockState state) {
        // Rendered seamlessly by TentCoreRenderer (BER) to avoid block-rotation lighting artifacts and seams.
        return RenderShape.INVISIBLE;
    }

    private static VoxelShape resolveNonDoorShape(BlockState state) {
        TentCanvasPart part = state.getValue(PART);
        Direction facing = TentGeometry.sanitizeFacing(state.getValue(FACING));
        // Note: rotating a front/back roof shape by 180 deg (facing.getOpposite) flips both X (R->L) and Z (front<->back),
        // so ROOF_L0 uses ROOF_BACK rotated 180 deg and ROOF_L3 uses ROOF_FRONT rotated 180 deg.
        return switch (part) {
            case ROOF_R0 -> ROOF_FRONT_SHAPES.get(facing);
            case ROOF_R3 -> ROOF_BACK_SHAPES.get(facing);
            case ROOF_R1, ROOF_R2 -> ROOF_MID_SHAPES.get(facing);
            case ROOF_L0 -> ROOF_BACK_SHAPES.get(facing.getOpposite());
            case ROOF_L3 -> ROOF_FRONT_SHAPES.get(facing.getOpposite());
            case ROOF_L1, ROOF_L2 -> ROOF_MID_SHAPES.get(facing.getOpposite());
            case WALL_R1, WALL_R2 -> WALL_SHAPES.get(facing);
            case WALL_L1, WALL_L2 -> WALL_SHAPES.get(facing.getOpposite());
            case RIDGE_0 -> RIDGE_FRONT_SHAPES.get(facing);
            case RIDGE_3 -> RIDGE_BACK_SHAPES.get(facing);
            case RIDGE_1, RIDGE_2 -> RIDGE_MID_SHAPES.get(facing);
            case FRONT_L, FRONT_R, BACK_L, BACK_R -> DOOR_CLOSED_SHAPES.get(facing);
        };
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        TentCanvasPart part = state.getValue(PART);
        if (part.isDoor()) {
            Direction facing = TentGeometry.sanitizeFacing(state.getValue(FACING));
            Direction sideDir = part.isMirroredRight() ? facing : facing.getOpposite();
            return switch (state.getValue(DOOR_STATE)) {
                case OPEN -> DOOR_OPEN_SHAPES.get(sideDir);
                case PARTIAL -> DOOR_PARTIAL_SHAPES.get(sideDir);
                case CLOSED -> DOOR_CLOSED_SHAPES.get(facing);
            };
        }
        return resolveNonDoorShape(state);
    }

    @Override
    public VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        TentCanvasPart part = state.getValue(PART);
        if (part.isDoor()) {
            if (state.getValue(DOOR_STATE) != TentDoorState.CLOSED) {
                return Shapes.empty();
            }
            Direction facing = TentGeometry.sanitizeFacing(state.getValue(FACING));
            return DOOR_CLOSED_SHAPES.get(facing);
        }
        return resolveNonDoorShape(state);
    }

    @Override
    public VoxelShape getBlockSupportShape(BlockState state, BlockGetter level, BlockPos pos) {
        return getCollisionShape(state, level, pos, CollisionContext.empty());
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
        TentCanvasPart part = state.getValue(PART);
        if (player.isShiftKeyDown()) {
            GroundsheetState.SneakAction action = GroundsheetState.resolveSneakAction(
                    stack.getItem() instanceof CampingHammerItem,
                    stack.isEmpty(),
                    core.getStage() == TentStage.COMPLETE,
                    core.hasGroundsheet(),
                    part.getCategory() == TentCanvasPart.ShapeCategory.WALL,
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

        if (!player.isShiftKeyDown() && core.getStage() == TentStage.COMPLETE) {
            if (stack.getItem() instanceof GroundsheetItem) {
                return core.handleGroundsheetApply(player, stack);
            }
            if (part.isDoor()) {
                return core.handleDoorInteract(part.isFrontDoor(), player);
            }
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
        ItemStack stack = new ItemStack(ModItems.CANVAS_TARP.get());
        if (level instanceof Level lvl) {
            TentCoreBlockEntity core = getCoreBlockEntity(lvl, pos, state);
            if (core != null && core.getTarpColor() != null) {
                CanvasTarpItem.setColor(stack, core.getTarpColor());
            }
        }
        return stack;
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
