package com.pitchatent.tent;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Vec3i;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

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

    /**
     * Converts a continuous world position into tent-local coordinates relative to the core block's
     * XZ center and Y base (where local +X is {@code facing.getClockWise()} and local +Z is {@code facing}).
     */
    public static Vec3 toLocalCoords(BlockPos corePos, Direction facing, Vec3 worldPos) {
        Direction forward = sanitizeFacing(facing);
        Direction right = forward.getClockWise();
        double dx = worldPos.x - (corePos.getX() + 0.5D);
        double dy = worldPos.y - corePos.getY();
        double dz = worldPos.z - (corePos.getZ() + 0.5D);
        double localX = dx * right.getStepX() + dz * right.getStepZ();
        double localZ = dx * forward.getStepX() + dz * forward.getStepZ();
        return new Vec3(localX, dy, localZ);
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
        Direction forward = sanitizeFacing(facing);
        Direction right = forward.getClockWise();
        BlockPos blockPos = toWorldPos(corePos, forward, type.getAnchorBlockOffset(node));
        double outward = type.getAnchorOutwardX(node);
        return new Vec3(
                blockPos.getX() + 0.5 + right.getStepX() * outward,
                blockPos.getY() + type.getAnchorLocalY(node),
                blockPos.getZ() + 0.5 + right.getStepZ() * outward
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

    /**
     * Collects ALL uneven ground cells and ALL obstructed volume cells so visual error
     * particles can highlight every problem block at once.
     */
    public static ValidationResult validateTerrain(LevelReader level, BlockPos corePos, Direction facing, TentType type) {
        Direction forward = sanitizeFacing(facing);
        List<BlockPos> uneven = new ArrayList<>();
        List<BlockPos> obstructed = new ArrayList<>();

        for (Vec3i offset : type.getGroundSupportOffsets()) {
            BlockPos pos = toWorldPos(corePos, forward, offset);
            BlockPos below = pos.below();
            BlockState belowState = level.getBlockState(below);
            if (!belowState.isFaceSturdy(level, below, Direction.UP)) {
                uneven.add(below);
            }
        }

        for (Vec3i offset : type.getClearanceOffsets()) {
            BlockPos pos = toWorldPos(corePos, forward, offset);
            BlockState state = level.getBlockState(pos);
            if (!state.canBeReplaced() || !level.getFluidState(pos).isEmpty()) {
                obstructed.add(pos);
            }
        }

        if (uneven.isEmpty() && obstructed.isEmpty()) {
            return ValidationResult.ok();
        }

        String msgKey = !obstructed.isEmpty()
                ? "message.pitchatent.invalid_terrain_obstructed"
                : "message.pitchatent.invalid_terrain_uneven";
        return ValidationResult.fail(uneven, obstructed, msgKey);
    }

    /**
     * Attempts to anchor a new tent using {@code clickedStakePos} as Front-Left first;
     * if obstructed/uneven on the right, falls back to anchoring as Front-Right.
     * When both fail, reports the candidate with fewer total problem cells.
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

        ValidationResult bestFailure = frResult.totalProblems() < flResult.totalProblems() ? frResult : flResult;
        return PlacementAttempt.fail(bestFailure);
    }

    public record ValidationResult(
            boolean valid,
            List<BlockPos> unevenPositions,
            List<BlockPos> obstructedPositions,
            @Nullable String messageKey
    ) {
        public static ValidationResult ok() {
            return new ValidationResult(true, Collections.emptyList(), Collections.emptyList(), null);
        }

        public static ValidationResult fail(List<BlockPos> uneven, List<BlockPos> obstructed, String messageKey) {
            return new ValidationResult(
                    false,
                    Collections.unmodifiableList(uneven),
                    Collections.unmodifiableList(obstructed),
                    messageKey
            );
        }

        public int totalProblems() {
            return this.unevenPositions.size() + this.obstructedPositions.size();
        }
    }

    public record PlacementAttempt(
            boolean valid,
            @Nullable BlockPos corePos,
            @Nullable TentCorner anchorCorner,
            ValidationResult validation
    ) {
        public static PlacementAttempt success(BlockPos corePos, TentCorner anchorCorner) {
            return new PlacementAttempt(true, corePos, anchorCorner, ValidationResult.ok());
        }

        public static PlacementAttempt fail(ValidationResult validation) {
            return new PlacementAttempt(false, null, null, validation);
        }
    }
}
