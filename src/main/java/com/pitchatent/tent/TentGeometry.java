package com.pitchatent.tent;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Vec3i;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * Pure coordinate transformation and terrain validation helpers for tent blueprints.
 * Local space convention:
 * - +Z points along {@code facing} (from tent front entrance toward the back).
 * - +X points to {@code facing.getClockWise()} (player's right when facing into the tent).
 * - +Y points up.
 * - Origin (0, 0, 0) is the TentCoreBlock position.
 */
public final class TentGeometry {
    private TentGeometry() {
    }

    public static Direction sanitizeFacing(Direction facing) {
        return facing != null && facing.getAxis().isHorizontal() ? facing : Direction.NORTH;
    }

    public static BlockPos toWorldPos(BlockPos corePos, Direction facing, Vec3i local) {
        Direction forward = sanitizeFacing(facing);
        Direction right = forward.getClockWise();
        int wx = corePos.getX() + right.getStepX() * local.getX() + forward.getStepX() * local.getZ();
        int wy = corePos.getY() + local.getY();
        int wz = corePos.getZ() + right.getStepZ() * local.getX() + forward.getStepZ() * local.getZ();
        return new BlockPos(wx, wy, wz);
    }

    public static BlockPos toCorePos(BlockPos partPos, Direction facing, Vec3i local) {
        Direction forward = sanitizeFacing(facing);
        Direction right = forward.getClockWise();
        int cx = partPos.getX() - right.getStepX() * local.getX() - forward.getStepX() * local.getZ();
        int cy = partPos.getY() - local.getY();
        int cz = partPos.getZ() - right.getStepZ() * local.getX() - forward.getStepZ() * local.getZ();
        return new BlockPos(cx, cy, cz);
    }

    public static BlockPos getCornerPos(BlockPos corePos, Direction facing, TentType type, TentCorner corner) {
        return toWorldPos(corePos, facing, type.getCornerOffset(corner));
    }

    public static BlockPos getPoleSlotPos(BlockPos corePos, Direction facing, TentType type, TentPoleSlot slot) {
        return toWorldPos(corePos, facing, type.getPoleOffset(slot));
    }

    public static BlockPos getPoleBasePos(BlockPos corePos, Direction facing, TentType type, TentPoleEnd end) {
        return toWorldPos(corePos, facing, type.getPoleBaseOffset(end));
    }

    public static BlockPos getPoleTopPos(BlockPos corePos, Direction facing, TentType type, TentPoleEnd end) {
        return toWorldPos(corePos, facing, type.getPoleTopOffset(end));
    }

    public static BlockPos getCanvasPos(BlockPos corePos, Direction facing, TentType type, TentCanvasPart part) {
        return toWorldPos(corePos, facing, type.getCanvasOffset(part));
    }

    public static Vec3 getAnchorWorldPos(BlockPos corePos, Direction facing, TentType type, TentAnchorNode node) {
        BlockPos blockPos = toWorldPos(corePos, facing, type.getAnchorBlockOffset(node));
        return new Vec3(
                blockPos.getX() + 0.5,
                blockPos.getY() + type.getAnchorLocalY(node),
                blockPos.getZ() + 0.5
        );
    }

    public static Vec3 getAnchorCoreRelativePos(BlockPos corePos, Direction facing, TentType type, TentAnchorNode node) {
        Vec3 world = getAnchorWorldPos(corePos, facing, type, node);
        return world.subtract(corePos.getX(), corePos.getY(), corePos.getZ());
    }

    public static AABB getRenderBoundingBox(BlockPos corePos, Direction facing, TentType type) {
        BlockPos cornerA = toWorldPos(corePos, facing, new Vec3i(type.getMinX(), type.getMinY(), type.getMinZ()));
        BlockPos cornerB = toWorldPos(corePos, facing, new Vec3i(type.getMaxX(), type.getMaxY(), type.getMaxZ()));
        int minX = Math.min(cornerA.getX(), cornerB.getX());
        int minY = Math.min(cornerA.getY(), cornerB.getY());
        int minZ = Math.min(cornerA.getZ(), cornerB.getZ());
        int maxX = Math.max(cornerA.getX(), cornerB.getX()) + 1;
        int maxY = Math.max(cornerA.getY(), cornerB.getY()) + 1;
        int maxZ = Math.max(cornerA.getZ(), cornerB.getZ()) + 1;
        return new AABB(minX, minY, minZ, maxX, maxY, maxZ);
    }

    public static ValidationResult validateTerrain(LevelReader level, BlockPos corePos, Direction facing, TentType type) {
        Direction forward = sanitizeFacing(facing);

        for (Vec3i offset : type.getGroundSupportOffsets()) {
            BlockPos pos = toWorldPos(corePos, forward, offset);
            BlockPos below = pos.below();
            BlockState belowState = level.getBlockState(below);
            if (!belowState.isFaceSturdy(level, below, Direction.UP)) {
                return ValidationResult.fail(below, "message.pitchatent.invalid_terrain_uneven");
            }
        }

        for (Vec3i offset : type.getClearanceOffsets()) {
            BlockPos pos = toWorldPos(corePos, forward, offset);
            BlockState state = level.getBlockState(pos);
            if (!state.canBeReplaced() || !level.getFluidState(pos).isEmpty()) {
                return ValidationResult.fail(pos, "message.pitchatent.invalid_terrain_obstructed");
            }
        }

        return ValidationResult.ok();
    }

    /**
     * Attempts to anchor a new tent using {@code clickedStakePos} as Front-Left first;
     * if obstructed/uneven on the right, falls back to anchoring as Front-Right.
     */
    public static PlacementAttempt tryFindValidPlacement(
            LevelReader level,
            BlockPos clickedStakePos,
            Direction facing,
            TentType type
    ) {
        Direction forward = sanitizeFacing(facing);

        BlockPos coreAsFL = toCorePos(clickedStakePos, forward, type.getCornerOffset(TentCorner.FL));
        ValidationResult flResult = validateTerrain(level, coreAsFL, forward, type);
        if (flResult.valid()) {
            return PlacementAttempt.success(coreAsFL, TentCorner.FL);
        }

        BlockPos coreAsFR = toCorePos(clickedStakePos, forward, type.getCornerOffset(TentCorner.FR));
        ValidationResult frResult = validateTerrain(level, coreAsFR, forward, type);
        if (frResult.valid()) {
            return PlacementAttempt.success(coreAsFR, TentCorner.FR);
        }

        return PlacementAttempt.fail(flResult.problemPos(), flResult.messageKey());
    }

    public record ValidationResult(boolean valid, @Nullable BlockPos problemPos, @Nullable String messageKey) {
        public static ValidationResult ok() {
            return new ValidationResult(true, null, null);
        }

        public static ValidationResult fail(BlockPos problemPos, String messageKey) {
            return new ValidationResult(false, problemPos, messageKey);
        }
    }

    public record PlacementAttempt(
            boolean valid,
            @Nullable BlockPos corePos,
            @Nullable TentCorner anchorCorner,
            @Nullable BlockPos problemPos,
            @Nullable String messageKey
    ) {
        public static PlacementAttempt success(BlockPos corePos, TentCorner anchorCorner) {
            return new PlacementAttempt(true, corePos, anchorCorner, null, null);
        }

        public static PlacementAttempt fail(@Nullable BlockPos problemPos, @Nullable String messageKey) {
            return new PlacementAttempt(false, null, null, problemPos, messageKey);
        }
    }
}
