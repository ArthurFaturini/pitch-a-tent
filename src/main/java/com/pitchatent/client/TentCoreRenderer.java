package com.pitchatent.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.pitchatent.PitchATentMod;
import com.pitchatent.blockentity.TentCoreBlockEntity;
import com.pitchatent.tent.StakeStage;
import com.pitchatent.tent.TentAnchorNode;
import com.pitchatent.tent.TentCorner;
import com.pitchatent.tent.TentGeometry;
import com.pitchatent.tent.TentRopeEdge;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Vec3i;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix3f;
import org.joml.Matrix4f;

import java.util.Map;
import java.util.UUID;

/**
 * Renders the 3D taut ropes (1 ridgeline + 4 guy-lines), live in-hand guide ropes,
 * and the continuous A-Frame canvas canopy (roof slopes, side skirts, closed triangular back wall,
 * front doorway trim, and per-corner tie-down tensioning) with clean world lighting and vertex color tinting.
 */
public class TentCoreRenderer implements BlockEntityRenderer<TentCoreBlockEntity> {
    private static final ResourceLocation ROPE_TEXTURE =
            ResourceLocation.fromNamespaceAndPath(PitchATentMod.MOD_ID, "textures/block/rope.png");
    private static final ResourceLocation CANVAS_TEXTURE =
            ResourceLocation.fromNamespaceAndPath(PitchATentMod.MOD_ID, "textures/block/canvas_base.png");

    private static final double TAUT_ROPE_RADIUS = 0.020;
    private static final double GUIDE_ROPE_RADIUS = 0.017;
    private static final int GUIDE_SEGMENTS = 6;

    // Neutral base texture tinted via vertex color (expedition olive green by default — Phase 4 ready for 16 dye colors).
    private static final float DEFAULT_TENT_R = 128.0F / 255.0F;
    private static final float DEFAULT_TENT_G = 148.0F / 255.0F;
    private static final float DEFAULT_TENT_B = 96.0F / 255.0F;

    private static final float TRIM_R = 82.0F / 255.0F;
    private static final float TRIM_G = 94.0F / 255.0F;
    private static final float TRIM_B = 62.0F / 255.0F;

    // Tent A-Frame dimensions in local space (lx=0 centerline, lz=0 front pole, lz=3 back pole, ly=0 ground).
    // Pole hammered top ends cleanly at ly=2.00; canvas apex sits right on top at ly=2.06 (no poke-through).
    private static final double Z_FRONT = -0.08;
    private static final double Z_BACK = 3.08;
    private static final double Z_BACK_WALL = 3.04;
    private static final double RIDGE_Y_TIGHT = 2.06;
    private static final double RIDGE_Y_LOOSE = 2.02;

    private static final double EAVE_X_TIGHT = 1.92;
    private static final double EAVE_Y_TIGHT = 0.48;
    private static final double SKIRT_X_TIGHT = 2.00;
    private static final double SKIRT_Y_TIGHT = 0.05;

    private static final double EAVE_X_LOOSE = 1.38;
    private static final double EAVE_Y_LOOSE = 0.60;
    private static final double SKIRT_X_LOOSE = 1.30;
    private static final double SKIRT_Y_LOOSE = 0.14;

    private static final double INNER_OFFSET = 0.016;
    private static final int SLOPE_STEPS = 4;

    public TentCoreRenderer(BlockEntityRendererProvider.Context context) {
    }

    @Override
    public void render(
            TentCoreBlockEntity blockEntity,
            float partialTick,
            PoseStack poseStack,
            MultiBufferSource bufferSource,
            int packedLight,
            int packedOverlay
    ) {
        Level level = blockEntity.getLevel();
        if (level == null) {
            return;
        }

        boolean hasAnyTied = blockEntity.getRopesMask() != 0;
        boolean hasAnyActive = blockEntity.hasActiveRopeAnchors();
        boolean hasTarp = blockEntity.hasTarp();
        if (!hasAnyTied && !hasAnyActive && !hasTarp) {
            return;
        }

        BlockPos corePos = blockEntity.getBlockPos();
        Direction facing = TentGeometry.sanitizeFacing(blockEntity.getFacing());

        // 1. Render tied 3D ropes & live guide ropes
        if (hasAnyTied || hasAnyActive) {
            VertexConsumer ropeConsumer = bufferSource.getBuffer(RenderType.entityCutoutNoCull(ROPE_TEXTURE));

            if (hasAnyTied) {
                for (TentRopeEdge edge : TentRopeEdge.values()) {
                    if (!blockEntity.hasRope(edge)) {
                        continue;
                    }
                    Vec3 startRel = TentGeometry.getAnchorCoreRelativePos(
                            corePos, facing, blockEntity.getTentType(), edge.getStart()
                    );
                    Vec3 endRel = TentGeometry.getAnchorCoreRelativePos(
                            corePos, facing, blockEntity.getTentType(), edge.getEnd()
                    );
                    int segmentLight = getMidpointLight(level, corePos, startRel, endRel);
                    renderRopeSegment(poseStack, ropeConsumer, startRel, endRel, TAUT_ROPE_RADIUS, segmentLight, 255, 255, 255, 255);
                }
            }

            if (hasAnyActive) {
                for (Map.Entry<UUID, TentAnchorNode> entry : blockEntity.getActiveRopeAnchors().entrySet()) {
                    Player player = level.getPlayerByUUID(entry.getKey());
                    if (player == null) {
                        continue;
                    }
                    Vec3 startRel = TentGeometry.getAnchorCoreRelativePos(
                            corePos, facing, blockEntity.getTentType(), entry.getValue()
                    );
                    Vec3 handWorld = player.getRopeHoldPosition(partialTick);
                    Vec3 endRel = handWorld.subtract(corePos.getX(), corePos.getY(), corePos.getZ());

                    renderSaggedRope(poseStack, ropeConsumer, level, corePos, startRel, endRel, GUIDE_ROPE_RADIUS, 255, 236, 170, 255);
                }
            }
        }

        // 2. Render continuous A-Frame canvas canopy & corner tie-down straps
        if (hasTarp) {
            renderCanvasCanopy(blockEntity, level, corePos, facing, poseStack, bufferSource);
        }
    }

    @Override
    public boolean shouldRenderOffScreen(TentCoreBlockEntity blockEntity) {
        return blockEntity.hasActiveRopeAnchors();
    }

    private void renderCanvasCanopy(
            TentCoreBlockEntity blockEntity,
            Level level,
            BlockPos corePos,
            Direction facing,
            PoseStack poseStack,
            MultiBufferSource bufferSource
    ) {
        double tFL = blockEntity.getStakeStage(TentCorner.FL) == StakeStage.TARP_TIGHT ? 1.0 : 0.0;
        double tFR = blockEntity.getStakeStage(TentCorner.FR) == StakeStage.TARP_TIGHT ? 1.0 : 0.0;
        double tBL = blockEntity.getStakeStage(TentCorner.BL) == StakeStage.TARP_TIGHT ? 1.0 : 0.0;
        double tBR = blockEntity.getStakeStage(TentCorner.BR) == StakeStage.TARP_TIGHT ? 1.0 : 0.0;
        boolean allTight = tFL > 0.5 && tFR > 0.5 && tBL > 0.5 && tBR > 0.5;

        // Sample reliable open-air lighting around and inside the tent (never inside solid ground/blocks)
        int exteriorLight = sampleSafeExteriorLight(level, corePos, facing);
        int interiorLight = sampleInteriorLight(level, corePos, facing);

        // Base canvas color (slightly warmer/softer when loose, crisp expedition olive when tight)
        float baseR = allTight ? DEFAULT_TENT_R : Math.min(1.0F, DEFAULT_TENT_R * 1.12F);
        float baseG = allTight ? DEFAULT_TENT_G : Math.min(1.0F, DEFAULT_TENT_G * 1.03F);
        float baseB = allTight ? DEFAULT_TENT_B : Math.min(1.0F, DEFAULT_TENT_B * 1.05F);

        double ridgeY = allTight ? RIDGE_Y_TIGHT : RIDGE_Y_LOOSE;

        VertexConsumer canvas = bufferSource.getBuffer(RenderType.entityCutoutNoCull(CANVAS_TEXTURE));
        PoseStack.Pose pose = poseStack.last();
        Matrix4f mat = pose.pose();
        Matrix3f normMat = pose.normal();

        // Left slope (-X) & right slope (+X): smooth 4-strip curved drape when loose, razor-straight 45° plane when tight
        renderRoofSlope(mat, normMat, canvas, facing, -1.0, ridgeY, tFL, tBL, baseR, baseG, baseB, exteriorLight, interiorLight);
        renderRoofSlope(mat, normMat, canvas, facing, +1.0, ridgeY, tFR, tBR, baseR, baseG, baseB, exteriorLight, interiorLight);

        // Crisp dark-olive reinforced ridge seam cap along the apex
        renderRidgeCap(mat, normMat, canvas, facing, ridgeY, exteriorLight);

        // Closed triangular back wall (dz=3, sealed cleanly behind the back pole with zero gaps)
        renderBackWall(mat, normMat, canvas, facing, ridgeY, tBL, tBR, baseR, baseG, baseB, exteriorLight, interiorLight);

        // Subtle rolled-back expedition trim along the open front entrance eaves
        renderFrontEntranceTrim(mat, normMat, canvas, facing, ridgeY, tFL, tFR, exteriorLight);
    }

    private void renderRoofSlope(
            Matrix4f mat,
            Matrix3f normMat,
            VertexConsumer consumer,
            Direction facing,
            double sideSign,
            double ridgeY,
            double tFront,
            double tBack,
            float baseR, float baseG, float baseB,
            int exteriorLight,
            int interiorLight
    ) {
        double eaveXFront = sideSign * lerp(EAVE_X_LOOSE, EAVE_X_TIGHT, tFront);
        double eaveYFront = lerp(EAVE_Y_LOOSE, EAVE_Y_TIGHT, tFront);
        double eaveXBack = sideSign * lerp(EAVE_X_LOOSE, EAVE_X_TIGHT, tBack);
        double eaveYBack = lerp(EAVE_Y_LOOSE, EAVE_Y_TIGHT, tBack);

        double sagFront = (1.0 - tFront) * 0.16;
        double sagBack = (1.0 - tBack) * 0.16;

        // Slight directional shade difference between left/right slopes for clean Vanilla-style 3D readability
        float outerShade = sideSign < 0 ? 0.96F : 0.91F;
        float innerShade = 0.76F;

        for (int i = 0; i < SLOPE_STEPS; i++) {
            double u0 = (double) i / SLOPE_STEPS;
            double u1 = (double) (i + 1) / SLOPE_STEPS;

            double xF0 = lerp(0.0, eaveXFront, u0);
            double yF0 = lerp(ridgeY, eaveYFront, u0) - sagFront * Math.sin(Math.PI * u0);
            double xF1 = lerp(0.0, eaveXFront, u1);
            double yF1 = lerp(ridgeY, eaveYFront, u1) - sagFront * Math.sin(Math.PI * u1);

            double xB0 = lerp(0.0, eaveXBack, u0);
            double yB0 = lerp(ridgeY, eaveYBack, u0) - sagBack * Math.sin(Math.PI * u0);
            double xB1 = lerp(0.0, eaveXBack, u1);
            double yB1 = lerp(ridgeY, eaveYBack, u1) - sagBack * Math.sin(Math.PI * u1);

            Vec3 pF0 = localToRel(facing, xF0, yF0, Z_FRONT);
            Vec3 pF1 = localToRel(facing, xF1, yF1, Z_FRONT);
            Vec3 pB1 = localToRel(facing, xB1, yB1, Z_BACK);
            Vec3 pB0 = localToRel(facing, xB0, yB0, Z_BACK);

            // Outer roof surface (explicit outward-upward normal so left & right slopes shade identically)
            Vec3 outerNormal = localDir(facing, sideSign * 0.707, 0.707, 0.0);
            float v0 = (float) (u0 * 2.0);
            float v1 = (float) (u1 * 2.0);
            addQuadWithNormal(mat, normMat, consumer, pF0, pF1, pB1, pB0, outerNormal,
                    0.0F, 3.0F, v0, v1,
                    baseR * outerShade, baseG * outerShade, baseB * outerShade, exteriorLight);

            // Cozy inner roof surface offset slightly inward to avoid Z-fighting and receive interior lantern light
            Vec3 inShift = localDir(facing, -sideSign * INNER_OFFSET * 0.7, -INNER_OFFSET * 0.7, 0.0);
            Vec3 innerNormal = new Vec3(0.0, 1.0, 0.0);
            addQuadWithNormal(mat, normMat, consumer,
                    pF0.add(inShift), pB0.add(inShift), pB1.add(inShift), pF1.add(inShift), innerNormal,
                    0.0F, 3.0F, v0, v1,
                    baseR * innerShade, baseG * innerShade, baseB * innerShade, interiorLight);
        }

        // Short side mud-skirt dropping from eave down near the ground
        double skirtXFront = sideSign * lerp(SKIRT_X_LOOSE, SKIRT_X_TIGHT, tFront);
        double skirtYFront = lerp(SKIRT_Y_LOOSE, SKIRT_Y_TIGHT, tFront);
        double skirtXBack = sideSign * lerp(SKIRT_X_LOOSE, SKIRT_X_TIGHT, tBack);
        double skirtYBack = lerp(SKIRT_Y_LOOSE, SKIRT_Y_TIGHT, tBack);

        Vec3 sF0 = localToRel(facing, eaveXFront, eaveYFront, Z_FRONT);
        Vec3 sF1 = localToRel(facing, skirtXFront, skirtYFront, Z_FRONT);
        Vec3 sB1 = localToRel(facing, skirtXBack, skirtYBack, Z_BACK);
        Vec3 sB0 = localToRel(facing, eaveXBack, eaveYBack, Z_BACK);

        float skirtShade = 0.88F;
        Vec3 skirtOutNormal = localDir(facing, sideSign * 0.92, 0.39, 0.0);
        addQuadWithNormal(mat, normMat, consumer, sF0, sF1, sB1, sB0, skirtOutNormal,
                0.0F, 3.0F, 0.0F, 0.5F,
                baseR * skirtShade, baseG * skirtShade, baseB * skirtShade, exteriorLight);

        Vec3 skirtIn = localDir(facing, -sideSign * INNER_OFFSET, 0.0, 0.0);
        addQuadWithNormal(mat, normMat, consumer,
                sF0.add(skirtIn), sB0.add(skirtIn), sB1.add(skirtIn), sF1.add(skirtIn), new Vec3(0.0, 1.0, 0.0),
                0.0F, 3.0F, 0.0F, 0.5F,
                baseR * 0.76F, baseG * 0.76F, baseB * 0.76F, interiorLight);
    }

    private void renderRidgeCap(
            Matrix4f mat,
            Matrix3f normMat,
            VertexConsumer consumer,
            Direction facing,
            double ridgeY,
            int exteriorLight
    ) {
        double halfW = 0.055;
        double topY = ridgeY + 0.025;
        double sideY = ridgeY - 0.03;

        Vec3 fL = localToRel(facing, -halfW, sideY, Z_FRONT - 0.005);
        Vec3 fT = localToRel(facing, 0.0, topY, Z_FRONT - 0.005);
        Vec3 fR = localToRel(facing, halfW, sideY, Z_FRONT - 0.005);
        Vec3 bL = localToRel(facing, -halfW, sideY, Z_BACK + 0.005);
        Vec3 bT = localToRel(facing, 0.0, topY, Z_BACK + 0.005);
        Vec3 bR = localToRel(facing, halfW, sideY, Z_BACK + 0.005);

        Vec3 upNormal = new Vec3(0.0, 1.0, 0.0);
        addQuadWithNormal(mat, normMat, consumer, fT, fL, bL, bT, upNormal,
                0.0F, 3.0F, 0.0F, 0.25F, TRIM_R, TRIM_G, TRIM_B, exteriorLight);
        addQuadWithNormal(mat, normMat, consumer, fR, fT, bT, bR, upNormal,
                0.0F, 3.0F, 0.0F, 0.25F, TRIM_R * 0.94F, TRIM_G * 0.94F, TRIM_B * 0.94F, exteriorLight);
    }

    /**
     * Renders a completely sealed triangular/pentagonal A-Frame back wall at Z_BACK_WALL,
     * following the exact left & right eave positions so there are never any gaps or artifacts.
     */
    private void renderBackWall(
            Matrix4f mat,
            Matrix3f normMat,
            VertexConsumer consumer,
            Direction facing,
            double ridgeY,
            double tBL,
            double tBR,
            float baseR, float baseG, float baseB,
            int exteriorLight,
            int interiorLight
    ) {
        double eaveXL = -lerp(EAVE_X_LOOSE, EAVE_X_TIGHT, tBL);
        double eaveYL = lerp(EAVE_Y_LOOSE, EAVE_Y_TIGHT, tBL);
        double skirtXL = -lerp(SKIRT_X_LOOSE, SKIRT_X_TIGHT, tBL);
        double skirtYL = lerp(SKIRT_Y_LOOSE, SKIRT_Y_TIGHT, tBL);

        double eaveXR = lerp(EAVE_X_LOOSE, EAVE_X_TIGHT, tBR);
        double eaveYR = lerp(EAVE_Y_LOOSE, EAVE_Y_TIGHT, tBR);
        double skirtXR = lerp(SKIRT_X_LOOSE, SKIRT_X_TIGHT, tBR);
        double skirtYR = lerp(SKIRT_Y_LOOSE, SKIRT_Y_TIGHT, tBR);

        double bottomCenterY = Math.min(skirtYL, skirtYR);

        Vec3 top = localToRel(facing, 0.0, ridgeY - 0.01, Z_BACK_WALL);
        Vec3 botC = localToRel(facing, 0.0, bottomCenterY, Z_BACK_WALL);
        Vec3 eL = localToRel(facing, eaveXL, eaveYL, Z_BACK_WALL);
        Vec3 sL = localToRel(facing, skirtXL, skirtYL, Z_BACK_WALL);
        Vec3 eR = localToRel(facing, eaveXR, eaveYR, Z_BACK_WALL);
        Vec3 sR = localToRel(facing, skirtXR, skirtYR, Z_BACK_WALL);

        float backOuterShade = 0.90F;
        float backInnerShade = 0.78F;
        Vec3 backOutNormal = localDir(facing, 0.0, 0.35, 0.93);
        Vec3 backInNormal = new Vec3(0.0, 1.0, 0.0);

        // Left half of closed back wall (quad: top -> eaveL -> skirtL -> botCenter)
        addQuadWithNormal(mat, normMat, consumer, top, eL, sL, botC, backOutNormal,
                0.0F, 2.0F, 0.0F, 2.0F,
                baseR * backOuterShade, baseG * backOuterShade, baseB * backOuterShade, exteriorLight);
        // Right half of closed back wall (quad: top -> botCenter -> skirtR -> eaveR)
        addQuadWithNormal(mat, normMat, consumer, top, botC, sR, eR, backOutNormal,
                0.0F, 2.0F, 0.0F, 2.0F,
                baseR * backOuterShade, baseG * backOuterShade, baseB * backOuterShade, exteriorLight);

        // Interior face of back wall (lit by interior lantern light)
        Vec3 inShift = localDir(facing, 0.0, 0.0, -INNER_OFFSET);
        addQuadWithNormal(mat, normMat, consumer,
                top.add(inShift), botC.add(inShift), sL.add(inShift), eL.add(inShift), backInNormal,
                0.0F, 2.0F, 0.0F, 2.0F,
                baseR * backInnerShade, baseG * backInnerShade, baseB * backInnerShade, interiorLight);
        addQuadWithNormal(mat, normMat, consumer,
                top.add(inShift), eR.add(inShift), sR.add(inShift), botC.add(inShift), backInNormal,
                0.0F, 2.0F, 0.0F, 2.0F,
                baseR * backInnerShade, baseG * backInnerShade, baseB * backInnerShade, interiorLight);
    }

    private void renderFrontEntranceTrim(
            Matrix4f mat,
            Matrix3f normMat,
            VertexConsumer consumer,
            Direction facing,
            double ridgeY,
            double tFL,
            double tFR,
            int exteriorLight
    ) {
        double eaveXL = -lerp(EAVE_X_LOOSE, EAVE_X_TIGHT, tFL);
        double eaveYL = lerp(EAVE_Y_LOOSE, EAVE_Y_TIGHT, tFL);
        double eaveXR = lerp(EAVE_X_LOOSE, EAVE_X_TIGHT, tFR);
        double eaveYR = lerp(EAVE_Y_LOOSE, EAVE_Y_TIGHT, tFR);

        double zTrim = Z_FRONT + 0.02;
        double trimDrop = 0.14;
        Vec3 frontNormal = localDir(facing, 0.0, 0.35, -0.93);

        // Subtle dark-trim rolled flaps framing the upper-outer front edges without blocking the wide doorway
        Vec3 top = localToRel(facing, 0.0, ridgeY - 0.01, zTrim);
        Vec3 topIn = localToRel(facing, 0.0, ridgeY - trimDrop, zTrim);

        Vec3 eL = localToRel(facing, eaveXL, eaveYL, zTrim);
        Vec3 eLIn = localToRel(facing, eaveXL * 0.84, eaveYL - 0.04, zTrim);
        addQuadWithNormal(mat, normMat, consumer, top, eL, eLIn, topIn, frontNormal,
                0.0F, 2.0F, 0.0F, 0.35F, TRIM_R, TRIM_G, TRIM_B, exteriorLight);

        Vec3 eR = localToRel(facing, eaveXR, eaveYR, zTrim);
        Vec3 eRIn = localToRel(facing, eaveXR * 0.84, eaveYR - 0.04, zTrim);
        addQuadWithNormal(mat, normMat, consumer, top, topIn, eRIn, eR, frontNormal,
                0.0F, 2.0F, 0.0F, 0.35F, TRIM_R, TRIM_G, TRIM_B, exteriorLight);
    }

    private static int sampleSafeExteriorLight(Level level, BlockPos corePos, Direction facing) {
        BlockPos aboveFront = TentGeometry.toWorldPos(corePos, facing, new Vec3i(0, 3, 1));
        BlockPos aboveBack = TentGeometry.toWorldPos(corePos, facing, new Vec3i(0, 3, 2));
        BlockPos leftAir = TentGeometry.toWorldPos(corePos, facing, new Vec3i(-2, 1, 1));
        BlockPos rightAir = TentGeometry.toWorldPos(corePos, facing, new Vec3i(2, 1, 2));

        int l1 = LevelRenderer.getLightColor(level, aboveFront);
        int l2 = LevelRenderer.getLightColor(level, aboveBack);
        int l3 = LevelRenderer.getLightColor(level, leftAir);
        int l4 = LevelRenderer.getLightColor(level, rightAir);
        return maxPackedLight(maxPackedLight(l1, l2), maxPackedLight(l3, l4));
    }

    private static int sampleInteriorLight(Level level, BlockPos corePos, Direction facing) {
        BlockPos mid1 = TentGeometry.toWorldPos(corePos, facing, new Vec3i(0, 1, 1));
        BlockPos mid2 = TentGeometry.toWorldPos(corePos, facing, new Vec3i(0, 1, 2));
        return maxPackedLight(LevelRenderer.getLightColor(level, mid1), LevelRenderer.getLightColor(level, mid2));
    }

    private static int maxPackedLight(int a, int b) {
        int blockA = a & 0xFFFF;
        int skyA = (a >>> 16) & 0xFFFF;
        int blockB = b & 0xFFFF;
        int skyB = (b >>> 16) & 0xFFFF;
        return Math.max(blockA, blockB) | (Math.max(skyA, skyB) << 16);
    }

    private static Vec3 localToRel(Direction facing, double lx, double ly, double lz) {
        Direction right = facing.getClockWise();
        double rx = 0.5 + right.getStepX() * lx + facing.getStepX() * lz;
        double rz = 0.5 + right.getStepZ() * lx + facing.getStepZ() * lz;
        return new Vec3(rx, ly, rz);
    }

    private static Vec3 localDir(Direction facing, double dx, double dy, double dz) {
        Direction right = facing.getClockWise();
        double rx = right.getStepX() * dx + facing.getStepX() * dz;
        double rz = right.getStepZ() * dx + facing.getStepZ() * dz;
        return new Vec3(rx, dy, rz);
    }

    private static double lerp(double a, double b, double t) {
        return a + (b - a) * t;
    }

    private static void addQuadWithNormal(
            Matrix4f mat,
            Matrix3f normMat,
            VertexConsumer consumer,
            Vec3 p0, Vec3 p1, Vec3 p2, Vec3 p3,
            Vec3 normal,
            float u0, float u1, float v0, float v1,
            float rf, float gf, float bf,
            int packedLight
    ) {
        int r = clampByte(rf);
        int g = clampByte(gf);
        int b = clampByte(bf);

        double nLen = normal.length();
        float nx = 0.0F;
        float ny = 1.0F;
        float nz = 0.0F;
        if (nLen > 1.0E-5) {
            nx = (float) (normal.x / nLen);
            ny = (float) (normal.y / nLen);
            nz = (float) (normal.z / nLen);
        }

        addVertex(consumer, mat, normMat, p0, u0, v0, packedLight, r, g, b, 255, nx, ny, nz);
        addVertex(consumer, mat, normMat, p1, u0, v1, packedLight, r, g, b, 255, nx, ny, nz);
        addVertex(consumer, mat, normMat, p2, u1, v1, packedLight, r, g, b, 255, nx, ny, nz);
        addVertex(consumer, mat, normMat, p3, u1, v0, packedLight, r, g, b, 255, nx, ny, nz);
    }

    private static int clampByte(float f) {
        return Math.max(0, Math.min(255, Math.round(f * 255.0F)));
    }

    private static void renderSaggedRope(
            PoseStack poseStack,
            VertexConsumer consumer,
            Level level,
            BlockPos corePos,
            Vec3 start,
            Vec3 end,
            double radius,
            int r, int g, int b, int a
    ) {
        double dist = start.distanceTo(end);
        double sagAmount = Math.min(0.32, dist * 0.05);
        Vec3 prev = start;
        for (int i = 1; i <= GUIDE_SEGMENTS; i++) {
            double t = (double) i / GUIDE_SEGMENTS;
            Vec3 point = start.lerp(end, t).add(0.0, -sagAmount * Math.sin(Math.PI * t), 0.0);
            int light = getMidpointLight(level, corePos, prev, point);
            renderRopeSegment(poseStack, consumer, prev, point, radius, light, r, g, b, a);
            prev = point;
        }
    }

    private static int getMidpointLight(Level level, BlockPos corePos, Vec3 startRel, Vec3 endRel) {
        Vec3 mid = startRel.add(endRel).scale(0.5);
        BlockPos midPos = BlockPos.containing(corePos.getX() + mid.x, corePos.getY() + mid.y, corePos.getZ() + mid.z);
        return LevelRenderer.getLightColor(level, midPos);
    }

    private static void renderRopeSegment(
            PoseStack poseStack,
            VertexConsumer consumer,
            Vec3 start,
            Vec3 end,
            double radius,
            int packedLight,
            int r, int g, int b, int a
    ) {
        Vec3 diff = end.subtract(start);
        double length = diff.length();
        if (length < 1.0E-4) {
            return;
        }

        Vec3 tangent = diff.scale(1.0 / length);
        Vec3 refUp = Math.abs(tangent.y) > 0.95 ? new Vec3(1.0, 0.0, 0.0) : new Vec3(0.0, 1.0, 0.0);
        Vec3 sideA = tangent.cross(refUp).normalize().scale(radius);
        Vec3 sideB = tangent.cross(sideA).normalize().scale(radius);

        Vec3[] startRing = new Vec3[]{
                start.add(sideA).add(sideB),
                start.subtract(sideA).add(sideB),
                start.subtract(sideA).subtract(sideB),
                start.add(sideA).subtract(sideB)
        };
        Vec3[] endRing = new Vec3[]{
                end.add(sideA).add(sideB),
                end.subtract(sideA).add(sideB),
                end.subtract(sideA).subtract(sideB),
                end.add(sideA).subtract(sideB)
        };
        Vec3[] normals = new Vec3[]{
                sideB.normalize(),
                sideA.scale(-1.0).normalize(),
                sideB.scale(-1.0).normalize(),
                sideA.normalize()
        };

        float vMax = (float) Math.max(1.0, length * 3.0);
        PoseStack.Pose pose = poseStack.last();
        Matrix4f mat = pose.pose();
        Matrix3f normMat = pose.normal();

        for (int face = 0; face < 4; face++) {
            int next = (face + 1) & 3;
            Vec3 p0 = startRing[face];
            Vec3 p1 = startRing[next];
            Vec3 p2 = endRing[next];
            Vec3 p3 = endRing[face];
            Vec3 n = normals[face];
            float nx = (float) n.x;
            float ny = (float) n.y;
            float nz = (float) n.z;

            addVertex(consumer, mat, normMat, p0, 0.0F, 0.0F, packedLight, r, g, b, a, nx, ny, nz);
            addVertex(consumer, mat, normMat, p1, 1.0F, 0.0F, packedLight, r, g, b, a, nx, ny, nz);
            addVertex(consumer, mat, normMat, p2, 1.0F, vMax, packedLight, r, g, b, a, nx, ny, nz);
            addVertex(consumer, mat, normMat, p3, 0.0F, vMax, packedLight, r, g, b, a, nx, ny, nz);
        }
    }

    private static void addVertex(
            VertexConsumer consumer,
            Matrix4f mat,
            Matrix3f normMat,
            Vec3 p,
            float u,
            float v,
            int packedLight,
            int r, int g, int b, int a,
            float nx, float ny, float nz
    ) {
        consumer.vertex(mat, (float) p.x, (float) p.y, (float) p.z)
                .color(r, g, b, a)
                .uv(u, v)
                .overlayCoords(OverlayTexture.NO_OVERLAY)
                .uv2(packedLight)
                .normal(normMat, nx, ny, nz)
                .endVertex();
    }
}
