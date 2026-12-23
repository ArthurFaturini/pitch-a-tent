package com.pitchatent.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.pitchatent.PitchATentMod;
import com.pitchatent.blockentity.TentCoreBlockEntity;
import com.pitchatent.item.CanvasTarpItem;
import com.pitchatent.tent.StakeStage;
import com.pitchatent.tent.TentAnchorNode;
import com.pitchatent.tent.TentCorner;
import com.pitchatent.tent.TentDoorState;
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
 * and the continuous A-Frame canvas canopy with 1:1 world-proportional UVs (16 px/block),
 * 16 softened dye colors, subtle ridge/hem/corner grommet detailing, and 3-state front/rear doors.
 */
public class TentCoreRenderer implements BlockEntityRenderer<TentCoreBlockEntity> {
    @SuppressWarnings("removal")
    private static final ResourceLocation ROPE_TEXTURE =
            new ResourceLocation(PitchATentMod.MOD_ID, "textures/block/rope.png");
    @SuppressWarnings("removal")
    private static final ResourceLocation CANVAS_TEXTURE =
            new ResourceLocation(PitchATentMod.MOD_ID, "textures/block/canvas_base.png");

    private static final double TAUT_ROPE_RADIUS = 0.020;
    private static final double GUIDE_ROPE_RADIUS = 0.017;
    private static final int GUIDE_SEGMENTS = 6;
    private static final Vec3 UP = new Vec3(0.0, 1.0, 0.0);

    // Tent A-Frame dimensions in local space (lx=0 centerline, lz=0 front pole, lz=3 back pole, ly=0 ground).
    // Pole hammered top ends cleanly at ly=2.00; canvas apex sits right on top at ly=2.06 (no poke-through).
    private static final double Z_FRONT = -0.08;
    private static final double Z_BACK = 3.08;
    private static final double Z_SPAN = Z_BACK - Z_FRONT;
    private static final double Z_FRONT_DOOR = -0.04;
    private static final double Z_BACK_DOOR = 3.04;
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

    // Structural fabric detail offsets & widths (separated for zero Z-fighting up to 256 blocks)
    private static final double INNER_OFFSET = 0.022;
    private static final double HEM_OFFSET = 0.006;
    private static final double PATCH_OFFSET = 0.006;
    private static final double GROMMET_OFFSET = 0.014;
    private static final double CORNER_PATCH_Z_END = 0.235; // patch occupies 0.015..0.235 from Z_FRONT/Z_BACK
    private static final double HEM_WIDTH = 0.105; // ~1.7 px stitched hem band
    private static final int SLOPE_STEPS = 4;

    // Groundsheet (optional interior floor tarp) derived directly from the inner skirt & doorway planes:
    // - Lateral inset keeps it flush inside the sloped inner skirt (SKIRT_X_TIGHT - INNER_OFFSET = 1.978)
    //   and clear of the stake soil rings (inner edge at +/-1.906).
    // - Longitudinal inset keeps it flush inside the front/rear door planes and clear of pole soil rings (+/-0.125).
    private static final double GS_LATERAL_CLEARANCE = 0.08;
    private static final double GS_POLE_SOIL_CLEARANCE = 0.135;
    private static final double GS_MAX_X = SKIRT_X_TIGHT - INNER_OFFSET - GS_LATERAL_CLEARANCE;
    private static final double GS_MIN_X = -GS_MAX_X;
    private static final double GS_MIN_Z = Math.max(Z_FRONT_DOOR + INNER_OFFSET + 0.04, GS_POLE_SOIL_CLEARANCE);
    private static final double GS_MAX_Z = Math.min(Z_BACK_DOOR - INNER_OFFSET - 0.04, 3.0 - GS_POLE_SOIL_CLEARANCE);
    private static final double GS_Y = 0.014;
    private static final double GS_HEM = 0.095;

    // Subtle tone multipliers relative to the tent's active color (coherent across all 16 dyes + default olive)
    private static final float RIDGE_BAND_FACTOR = 0.83F;
    private static final float HEM_BAND_FACTOR = 0.84F;
    private static final float CORNER_PATCH_FACTOR = 0.77F;

    // Dark forged iron grommet color (matching the tent pole ferrules)
    private static final float GROMMET_R = 56.0F / 255.0F;
    private static final float GROMMET_G = 60.0F / 255.0F;
    private static final float GROMMET_B = 66.0F / 255.0F;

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
        boolean hasGroundsheet = blockEntity.hasGroundsheet();
        if (!hasAnyTied && !hasAnyActive && !hasTarp && !hasGroundsheet) {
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

        // 2. Render continuous A-Frame canvas canopy, stitched details & interactive doors
        if (hasTarp) {
            renderCanvasCanopy(blockEntity, level, corePos, facing, poseStack, bufferSource);
        }

        // 3. Render optional interior 3x2 Groundsheet (floor tarp) with upward normal & non-overlapping border hem
        if (hasGroundsheet) {
            renderGroundsheet(blockEntity, level, corePos, facing, poseStack, bufferSource);
        }
    }

    @Override
    public boolean shouldRenderOffScreen(TentCoreBlockEntity blockEntity) {
        return blockEntity.hasActiveRopeAnchors();
    }

    @Override
    public int getViewDistance() {
        return 256;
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

        int exteriorLight = sampleSafeExteriorLight(level, corePos, facing);
        int interiorLight = sampleInteriorLight(level, corePos, facing);

        int tintRgb = CanvasTarpItem.getTintRgb(blockEntity.getTarpColor());
        float rawR = ((tintRgb >> 16) & 0xFF) / 255.0F;
        float rawG = ((tintRgb >> 8) & 0xFF) / 255.0F;
        float rawB = (tintRgb & 0xFF) / 255.0F;

        float baseR = allTight ? rawR : Math.min(1.0F, rawR * 1.07F);
        float baseG = allTight ? rawG : Math.min(1.0F, rawG * 1.03F);
        float baseB = allTight ? rawB : Math.min(1.0F, rawB * 1.03F);

        float ridgeR = baseR * RIDGE_BAND_FACTOR;
        float ridgeG = baseG * RIDGE_BAND_FACTOR;
        float ridgeB = baseB * RIDGE_BAND_FACTOR;

        float hemR = baseR * HEM_BAND_FACTOR;
        float hemG = baseG * HEM_BAND_FACTOR;
        float hemB = baseB * HEM_BAND_FACTOR;

        float patchR = baseR * CORNER_PATCH_FACTOR;
        float patchG = baseG * CORNER_PATCH_FACTOR;
        float patchB = baseB * CORNER_PATCH_FACTOR;

        double ridgeY = allTight ? RIDGE_Y_TIGHT : RIDGE_Y_LOOSE;

        VertexConsumer canvas = bufferSource.getBuffer(RenderType.entityCutout(CANVAS_TEXTURE));
        PoseStack.Pose pose = poseStack.last();
        Matrix4f mat = pose.pose();
        Matrix3f normMat = pose.normal();

        // Left & right roof slopes + mud-skirts + bottom/eave hems + corner grommets
        renderRoofSlope(mat, normMat, canvas, facing, -1.0, ridgeY, tFL, tBL,
                baseR, baseG, baseB, hemR, hemG, hemB, patchR, patchG, patchB, exteriorLight, interiorLight);
        renderRoofSlope(mat, normMat, canvas, facing, +1.0, ridgeY, tFR, tBR,
                baseR, baseG, baseB, hemR, hemG, hemB, patchR, patchG, patchB, exteriorLight, interiorLight);

        // Reinforced ridge seam band along the apex (1:1 world UVs, micro-offset above slopes)
        renderRidgeCap(mat, normMat, canvas, facing, ridgeY, ridgeR, ridgeG, ridgeB, exteriorLight);

        // Interactive Front Door (lz = Z_FRONT_DOOR, outward = -1)
        renderEndDoor(mat, normMat, canvas, facing, Z_FRONT_DOOR, -1.0, ridgeY, tFL, tFR,
                blockEntity.getFrontDoorState(), baseR, baseG, baseB, hemR, hemG, hemB, exteriorLight, interiorLight);

        // Interactive Back Door (lz = Z_BACK_DOOR, outward = +1)
        renderEndDoor(mat, normMat, canvas, facing, Z_BACK_DOOR, +1.0, ridgeY, tBL, tBR,
                blockEntity.getBackDoorState(), baseR, baseG, baseB, hemR, hemG, hemB, exteriorLight, interiorLight);
    }

    /**
     * Renders the optional interior 3x2 Groundsheet slightly above the floor (ly = 0.014)
     * as 5 strictly non-overlapping coplanar quads (center fabric + 4 stitched edge hems)
     * with exact upward normal (0, 1, 0) and CCW front-facing winding for Vanilla & Oculus shaders.
     */
    private void renderGroundsheet(
            TentCoreBlockEntity blockEntity,
            Level level,
            BlockPos corePos,
            Direction facing,
            PoseStack poseStack,
            MultiBufferSource bufferSource
    ) {
        int floorLight = sampleGroundsheetLight(level, corePos, facing);
        int tintRgb = CanvasTarpItem.getTintRgb(blockEntity.getGroundsheetColor());
        float baseR = ((tintRgb >> 16) & 0xFF) / 255.0F * 0.90F;
        float baseG = ((tintRgb >> 8) & 0xFF) / 255.0F * 0.90F;
        float baseB = (tintRgb & 0xFF) / 255.0F * 0.90F;

        float hemR = baseR * HEM_BAND_FACTOR;
        float hemG = baseG * HEM_BAND_FACTOR;
        float hemB = baseB * HEM_BAND_FACTOR;

        VertexConsumer consumer = bufferSource.getBuffer(RenderType.entityCutout(CANVAS_TEXTURE));
        PoseStack.Pose pose = poseStack.last();
        Matrix4f mat = pose.pose();
        Matrix3f normMat = pose.normal();

        double innerMinX = GS_MIN_X + GS_HEM;
        double innerMaxX = GS_MAX_X - GS_HEM;
        double innerMinZ = GS_MIN_Z + GS_HEM;
        double innerMaxZ = GS_MAX_Z - GS_HEM;

        // Center fabric panel
        addGroundsheetQuad(mat, normMat, consumer, facing, innerMinX, innerMaxX, innerMinZ, innerMaxZ, baseR, baseG, baseB, floorLight);

        // 4 strictly non-overlapping stitched border hems (front/back full width, left/right clipped between them)
        addGroundsheetQuad(mat, normMat, consumer, facing, GS_MIN_X, GS_MAX_X, GS_MIN_Z, innerMinZ, hemR, hemG, hemB, floorLight);
        addGroundsheetQuad(mat, normMat, consumer, facing, GS_MIN_X, GS_MAX_X, innerMaxZ, GS_MAX_Z, hemR, hemG, hemB, floorLight);
        addGroundsheetQuad(mat, normMat, consumer, facing, GS_MIN_X, innerMinX, innerMinZ, innerMaxZ, hemR, hemG, hemB, floorLight);
        addGroundsheetQuad(mat, normMat, consumer, facing, innerMaxX, GS_MAX_X, innerMinZ, innerMaxZ, hemR, hemG, hemB, floorLight);
    }

    private static void addGroundsheetQuad(
            Matrix4f mat,
            Matrix3f normMat,
            VertexConsumer consumer,
            Direction facing,
            double minX, double maxX,
            double minZ, double maxZ,
            float r, float g, float b,
            int packedLight
    ) {
        Vec3 p0 = localToRel(facing, minX, GS_Y, minZ);
        Vec3 p1 = localToRel(facing, minX, GS_Y, maxZ);
        Vec3 p2 = localToRel(facing, maxX, GS_Y, maxZ);
        Vec3 p3 = localToRel(facing, maxX, GS_Y, minZ);

        float u0 = (float) (minX - GS_MIN_X);
        float u1 = (float) (maxX - GS_MIN_X);
        float v0 = (float) (minZ - GS_MIN_Z);
        float v1 = (float) (maxZ - GS_MIN_Z);

        addQuadExplicitUv(mat, normMat, consumer,
                p0, u0, v0,
                p1, u0, v1,
                p2, u1, v1,
                p3, u1, v0,
                UP, UP, r, g, b, packedLight);
    }

    private static int sampleGroundsheetLight(Level level, BlockPos corePos, Direction facing) {
        int light = sampleInteriorLight(level, corePos, facing);
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = 1; dz <= 2; dz++) {
                BlockPos cell = TentGeometry.toWorldPos(corePos, facing, new Vec3i(dx, 0, dz));
                if (!level.getBlockState(cell).isSolidRender(level, cell)) {
                    light = maxPackedLight(light, LevelRenderer.getLightColor(level, cell));
                }
            }
        }
        return light;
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
            float hemR, float hemG, float hemB,
            float patchR, float patchG, float patchB,
            int exteriorLight,
            int interiorLight
    ) {
        double eaveXFront = sideSign * lerp(EAVE_X_LOOSE, EAVE_X_TIGHT, tFront);
        double eaveYFront = lerp(EAVE_Y_LOOSE, EAVE_Y_TIGHT, tFront);
        double eaveXBack = sideSign * lerp(EAVE_X_LOOSE, EAVE_X_TIGHT, tBack);
        double eaveYBack = lerp(EAVE_Y_LOOSE, EAVE_Y_TIGHT, tBack);

        double sagFront = (1.0 - tFront) * 0.16;
        double sagBack = (1.0 - tBack) * 0.16;

        float outerShade = sideSign < 0 ? 0.96F : 0.92F;
        float innerShade = 0.78F;
        float uMax = (float) Z_SPAN;

        Vec3 outerNormal = localDir(facing, sideSign * 0.707, 0.707, 0.0);
        Vec3 innerCullNormal = outerNormal.scale(-1.0);
        Vec3 innerNormal = UP;
        Vec3 inShift = localDir(facing, -sideSign * INNER_OFFSET * 0.7, -INNER_OFFSET * 0.7, 0.0);
        Vec3 hemOutShift = localDir(facing, sideSign * HEM_OFFSET * 0.707, HEM_OFFSET * 0.707, 0.0);

        // Track cumulative real arc-length along the slope so every texel stays 1:1 (16 px/block)
        double vFrontCum = 0.0;
        double vBackCum = 0.0;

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

            double segFrontLen = Math.hypot(xF1 - xF0, yF1 - yF0);
            double segBackLen = Math.hypot(xB1 - xB0, yB1 - yB0);
            float vf0 = (float) vFrontCum;
            float vf1 = (float) (vFrontCum + segFrontLen);
            float vb0 = (float) vBackCum;
            float vb1 = (float) (vBackCum + segBackLen);
            vFrontCum += segFrontLen;
            vBackCum += segBackLen;

            Vec3 pF0 = localToRel(facing, xF0, yF0, Z_FRONT);
            Vec3 pF1 = localToRel(facing, xF1, yF1, Z_FRONT);
            Vec3 pB1 = localToRel(facing, xB1, yB1, Z_BACK);
            Vec3 pB0 = localToRel(facing, xB0, yB0, Z_BACK);

            // Outer roof surface with exact per-edge world arc-length UVs
            addQuadExplicitUv(mat, normMat, consumer,
                    pF0, 0.0F, vf0,
                    pF1, 0.0F, vf1,
                    pB1, uMax, vb1,
                    pB0, uMax, vb0,
                    outerNormal, outerNormal, baseR * outerShade, baseG * outerShade, baseB * outerShade, exteriorLight);

            // Inner roof surface (receives interior lantern light, front-facing into the tent)
            addQuadExplicitUv(mat, normMat, consumer,
                    pF0.add(inShift), 0.0F, vf0,
                    pB0.add(inShift), uMax, vb0,
                    pB1.add(inShift), uMax, vb1,
                    pF1.add(inShift), 0.0F, vf1,
                    innerCullNormal, innerNormal, baseR * innerShade, baseG * innerShade, baseB * innerShade, interiorLight);

            // Discrete front & rear roof edge hem strips (~1.6 px wide, zero Z-fighting)
            Vec3 pF0Hem = localToRel(facing, xF0, yF0, Z_FRONT + HEM_WIDTH).add(hemOutShift);
            Vec3 pF1Hem = localToRel(facing, xF1, yF1, Z_FRONT + HEM_WIDTH).add(hemOutShift);
            addQuadExplicitUv(mat, normMat, consumer,
                    pF0.add(hemOutShift), 0.0F, vf0,
                    pF1.add(hemOutShift), 0.0F, vf1,
                    pF1Hem, (float) HEM_WIDTH, vf1,
                    pF0Hem, (float) HEM_WIDTH, vf0,
                    outerNormal, outerNormal, hemR * outerShade, hemG * outerShade, hemB * outerShade, exteriorLight);

            Vec3 pB0Hem = localToRel(facing, xB0, yB0, Z_BACK - HEM_WIDTH).add(hemOutShift);
            Vec3 pB1Hem = localToRel(facing, xB1, yB1, Z_BACK - HEM_WIDTH).add(hemOutShift);
            addQuadExplicitUv(mat, normMat, consumer,
                    pB0Hem, (float) (Z_SPAN - HEM_WIDTH), vb0,
                    pB1Hem, (float) (Z_SPAN - HEM_WIDTH), vb1,
                    pB1.add(hemOutShift), uMax, vb1,
                    pB0.add(hemOutShift), uMax, vb0,
                    outerNormal, outerNormal, hemR * outerShade, hemG * outerShade, hemB * outerShade, exteriorLight);
        }

        // Side mud-skirt dropping from eave down near the ground (1:1 world UV)
        double skirtXFront = sideSign * lerp(SKIRT_X_LOOSE, SKIRT_X_TIGHT, tFront);
        double skirtYFront = lerp(SKIRT_Y_LOOSE, SKIRT_Y_TIGHT, tFront);
        double skirtXBack = sideSign * lerp(SKIRT_X_LOOSE, SKIRT_X_TIGHT, tBack);
        double skirtYBack = lerp(SKIRT_Y_LOOSE, SKIRT_Y_TIGHT, tBack);

        float skirtLenFront = (float) Math.hypot(skirtXFront - eaveXFront, eaveYFront - skirtYFront);
        float skirtLenBack = (float) Math.hypot(skirtXBack - eaveXBack, eaveYBack - skirtYBack);

        Vec3 sF0 = localToRel(facing, eaveXFront, eaveYFront, Z_FRONT);
        Vec3 sF1 = localToRel(facing, skirtXFront, skirtYFront, Z_FRONT);
        Vec3 sB1 = localToRel(facing, skirtXBack, skirtYBack, Z_BACK);
        Vec3 sB0 = localToRel(facing, eaveXBack, eaveYBack, Z_BACK);

        float skirtShade = 0.89F;
        Vec3 skirtOutNormal = localDir(facing, sideSign * 0.92, 0.39, 0.0);
        Vec3 skirtInCullNormal = skirtOutNormal.scale(-1.0);
        addQuadExplicitUv(mat, normMat, consumer,
                sF0, 0.0F, 0.0F,
                sF1, 0.0F, skirtLenFront,
                sB1, uMax, skirtLenBack,
                sB0, uMax, 0.0F,
                skirtOutNormal, skirtOutNormal, baseR * skirtShade, baseG * skirtShade, baseB * skirtShade, exteriorLight);

        Vec3 skirtIn = localDir(facing, -sideSign * INNER_OFFSET, 0.0, 0.0);
        addQuadExplicitUv(mat, normMat, consumer,
                sF0.add(skirtIn), 0.0F, 0.0F,
                sB0.add(skirtIn), uMax, 0.0F,
                sB1.add(skirtIn), uMax, skirtLenBack,
                sF1.add(skirtIn), 0.0F, skirtLenFront,
                skirtInCullNormal, innerNormal, baseR * 0.76F, baseG * 0.76F, baseB * 0.76F, interiorLight);

        // Stitched bottom hem band clipped strictly between the front & back corner patches (zero overlap/Z-fighting)
        double hemTFront = Math.max(0.0, 1.0 - HEM_WIDTH / Math.max(0.12, skirtLenFront));
        double hemTBack = Math.max(0.0, 1.0 - HEM_WIDTH / Math.max(0.12, skirtLenBack));
        double tZStart = CORNER_PATCH_Z_END / Z_SPAN;
        double tZEnd = 1.0 - tZStart;
        Vec3 skirtHemShift = localDir(facing, sideSign * HEM_OFFSET, 0.0, 0.0);
        Vec3 hemTopFront = sF0.lerp(sF1, hemTFront);
        Vec3 hemTopBack = sB0.lerp(sB1, hemTBack);
        Vec3 hF0 = hemTopFront.lerp(hemTopBack, tZStart).add(skirtHemShift);
        Vec3 hF1 = sF1.lerp(sB1, tZStart).add(skirtHemShift);
        Vec3 hB1 = sF1.lerp(sB1, tZEnd).add(skirtHemShift);
        Vec3 hB0 = hemTopFront.lerp(hemTopBack, tZEnd).add(skirtHemShift);
        float uHemStart = (float) CORNER_PATCH_Z_END;
        float uHemEnd = (float) (Z_SPAN - CORNER_PATCH_Z_END);
        addQuadExplicitUv(mat, normMat, consumer,
                hF0, uHemStart, 0.0F,
                hF1, uHemStart, (float) HEM_WIDTH,
                hB1, uHemEnd, (float) HEM_WIDTH,
                hB0, uHemEnd, 0.0F,
                skirtOutNormal, skirtOutNormal, hemR * skirtShade, hemG * skirtShade, hemB * skirtShade, exteriorLight);

        // Discrete corner reinforcement patches + dark forged-iron grommets at front & back lower corners
        renderCornerGrommet(mat, normMat, consumer, facing, sideSign,
                eaveXFront, eaveYFront, skirtXFront, skirtYFront, Z_FRONT, +1.0,
                patchR * skirtShade, patchG * skirtShade, patchB * skirtShade, skirtOutNormal, exteriorLight);
        renderCornerGrommet(mat, normMat, consumer, facing, sideSign,
                eaveXBack, eaveYBack, skirtXBack, skirtYBack, Z_BACK, -1.0,
                patchR * skirtShade, patchG * skirtShade, patchB * skirtShade, skirtOutNormal, exteriorLight);
    }

    /**
     * Renders a small reinforced fabric corner patch (~3.5 x 2.8 px) and a tiny dark iron
     * grommet/eyelet dot (~0.9 px) at a lower tent corner with clean outward micro-offsets.
     */
    private void renderCornerGrommet(
            Matrix4f mat,
            Matrix3f normMat,
            VertexConsumer consumer,
            Direction facing,
            double sideSign,
            double eaveX, double eaveY,
            double skirtX, double skirtY,
            double zEdge,
            double zInwardDir,
            float patchR, float patchG, float patchB,
            Vec3 normal,
            int light
    ) {
        double patchW = 0.22;
        double z0 = zEdge + zInwardDir * 0.015;
        double z1 = z0 + zInwardDir * patchW;
        double zMin = Math.min(z0, z1);
        double zMax = Math.max(z0, z1);

        // Span from ~35% down the skirt to the bottom edge
        double topX = lerp(eaveX, skirtX, 0.40);
        double topY = lerp(eaveY, skirtY, 0.40);
        double botX = lerp(eaveX, skirtX, 0.96);
        double botY = lerp(eaveY, skirtY, 0.96);

        Vec3 patchShift = localDir(facing, sideSign * PATCH_OFFSET, 0.0, 0.0);
        Vec3 p0 = localToRel(facing, topX, topY, zMin).add(patchShift);
        Vec3 p1 = localToRel(facing, botX, botY, zMin).add(patchShift);
        Vec3 p2 = localToRel(facing, botX, botY, zMax).add(patchShift);
        Vec3 p3 = localToRel(facing, topX, topY, zMax).add(patchShift);

        float patchH = (float) Math.hypot(botX - topX, topY - botY);
        addQuadExplicitUv(mat, normMat, consumer,
                p0, 0.0F, 0.0F,
                p1, 0.0F, patchH,
                p2, (float) patchW, patchH,
                p3, (float) patchW, 0.0F,
                normal, normal, patchR, patchG, patchB, light);

        // Dark iron grommet/eyelet dot centered in the lower-outer corner of the patch
        double gZCenter = zEdge + zInwardDir * 0.095;
        double gHalfZ = 0.028;
        double gTopX = lerp(eaveX, skirtX, 0.62);
        double gTopY = lerp(eaveY, skirtY, 0.62);
        double gBotX = lerp(eaveX, skirtX, 0.78);
        double gBotY = lerp(eaveY, skirtY, 0.78);

        Vec3 grommetShift = localDir(facing, sideSign * GROMMET_OFFSET, 0.0, 0.0);
        Vec3 g0 = localToRel(facing, gTopX, gTopY, gZCenter - gHalfZ).add(grommetShift);
        Vec3 g1 = localToRel(facing, gBotX, gBotY, gZCenter - gHalfZ).add(grommetShift);
        Vec3 g2 = localToRel(facing, gBotX, gBotY, gZCenter + gHalfZ).add(grommetShift);
        Vec3 g3 = localToRel(facing, gTopX, gTopY, gZCenter + gHalfZ).add(grommetShift);

        addQuadExplicitUv(mat, normMat, consumer,
                g0, 0.0F, 0.0F,
                g1, 0.0F, 0.06F,
                g2, 0.06F, 0.06F,
                g3, 0.06F, 0.0F,
                normal, normal, GROMMET_R, GROMMET_G, GROMMET_B, light);
    }

    private void renderRidgeCap(
            Matrix4f mat,
            Matrix3f normMat,
            VertexConsumer consumer,
            Direction facing,
            double ridgeY,
            float ridgeR, float ridgeG, float ridgeB,
            int exteriorLight
    ) {
        double halfW = 0.072;
        double topY = ridgeY + 0.010;
        double sideY = ridgeY - 0.048;
        double zF = Z_FRONT - 0.003;
        double zB = Z_BACK + 0.003;
        float uMax = (float) (zB - zF);
        float vBand = (float) Math.hypot(halfW, topY - sideY);

        Vec3 fL = localToRel(facing, -halfW, sideY, zF);
        Vec3 fT = localToRel(facing, 0.0, topY, zF);
        Vec3 fR = localToRel(facing, halfW, sideY, zF);
        Vec3 bL = localToRel(facing, -halfW, sideY, zB);
        Vec3 bT = localToRel(facing, 0.0, topY, zB);
        Vec3 bR = localToRel(facing, halfW, sideY, zB);

        Vec3 leftNormal = localDir(facing, -0.60, 0.80, 0.0);
        Vec3 rightNormal = localDir(facing, 0.60, 0.80, 0.0);

        addQuadExplicitUv(mat, normMat, consumer,
                fT, 0.0F, 0.0F,
                fL, 0.0F, vBand,
                bL, uMax, vBand,
                bT, uMax, 0.0F,
                leftNormal, leftNormal, ridgeR * 0.97F, ridgeG * 0.97F, ridgeB * 0.97F, exteriorLight);
        addQuadExplicitUv(mat, normMat, consumer,
                fR, 0.0F, vBand,
                fT, 0.0F, 0.0F,
                bT, uMax, 0.0F,
                bR, uMax, vBand,
                rightNormal, rightNormal, ridgeR * 0.92F, ridgeG * 0.92F, ridgeB * 0.92F, exteriorLight);
    }

    /**
     * Renders either the front (outSign = -1) or rear (outSign = +1) triangular end doorway
     * in all 3 interactive states using exact 1:1 planar world-space UVs (zero trapezoid distortion)
     * plus stitched edge hems with clean outward micro-offsets.
     */
    private void renderEndDoor(
            Matrix4f mat,
            Matrix3f normMat,
            VertexConsumer consumer,
            Direction facing,
            double zPlane,
            double outSign,
            double ridgeY,
            double tL,
            double tR,
            TentDoorState doorState,
            float baseR, float baseG, float baseB,
            float hemR, float hemG, float hemB,
            int exteriorLight,
            int interiorLight
    ) {
        double eaveXL = -lerp(EAVE_X_LOOSE, EAVE_X_TIGHT, tL);
        double eaveYL = lerp(EAVE_Y_LOOSE, EAVE_Y_TIGHT, tL);
        double skirtXL = -lerp(SKIRT_X_LOOSE, SKIRT_X_TIGHT, tL);
        double skirtYL = lerp(SKIRT_Y_LOOSE, SKIRT_Y_TIGHT, tL);

        double eaveXR = lerp(EAVE_X_LOOSE, EAVE_X_TIGHT, tR);
        double eaveYR = lerp(EAVE_Y_LOOSE, EAVE_Y_TIGHT, tR);
        double skirtXR = lerp(SKIRT_X_LOOSE, SKIRT_X_TIGHT, tR);
        double skirtYR = lerp(SKIRT_Y_LOOSE, SKIRT_Y_TIGHT, tR);

        double bottomY = Math.min(skirtYL, skirtYR);
        double topY = ridgeY - 0.01;
        float outerShade = 0.91F;
        float innerShade = 0.78F;

        Vec3 outNormal = localDir(facing, 0.0, 0.35, outSign * 0.93);
        Vec3 inCullNormal = localDir(facing, 0.0, 0.0, -outSign);
        Vec3 inNormal = UP;
        double zIn = zPlane - outSign * INNER_OFFSET;
        double zHem = zPlane + outSign * HEM_OFFSET;

        if (doorState == TentDoorState.CLOSED) {
            // Left & right outer halves with 1:1 planar world-space UVs
            addPlanarEndQuad(mat, normMat, consumer, facing, zPlane, ridgeY,
                    0.0, topY, eaveXL, eaveYL, skirtXL, skirtYL, 0.0, bottomY,
                    outNormal, outNormal, baseR * outerShade, baseG * outerShade, baseB * outerShade, exteriorLight);
            addPlanarEndQuad(mat, normMat, consumer, facing, zPlane, ridgeY,
                    0.0, topY, 0.0, bottomY, skirtXR, skirtYR, eaveXR, eaveYR,
                    outNormal, outNormal, baseR * outerShade, baseG * outerShade, baseB * outerShade, exteriorLight);

            // Center overlap placket hem (~1.4 px wide, starts cleanly above bottom hem) + bottom hem (~1.6 px tall)
            double halfSeam = 0.044;
            addPlanarEndQuad(mat, normMat, consumer, facing, zHem, ridgeY,
                    -halfSeam, topY - 0.01, -halfSeam, bottomY + HEM_WIDTH, halfSeam, bottomY + HEM_WIDTH, halfSeam, topY - 0.01,
                    outNormal, outNormal, hemR * outerShade, hemG * outerShade, hemB * outerShade, exteriorLight);
            addPlanarEndQuad(mat, normMat, consumer, facing, zHem, ridgeY,
                    skirtXL, bottomY + HEM_WIDTH, skirtXL, bottomY, skirtXR, bottomY, skirtXR, bottomY + HEM_WIDTH,
                    outNormal, outNormal, hemR * outerShade, hemG * outerShade, hemB * outerShade, exteriorLight);

            // Interior faces (lit by interior lantern light, front-facing into the tent)
            addPlanarEndQuad(mat, normMat, consumer, facing, zIn, ridgeY,
                    0.0, topY, 0.0, bottomY, skirtXL, skirtYL, eaveXL, eaveYL,
                    inCullNormal, inNormal, baseR * innerShade, baseG * innerShade, baseB * innerShade, interiorLight);
            addPlanarEndQuad(mat, normMat, consumer, facing, zIn, ridgeY,
                    0.0, topY, eaveXR, eaveYR, skirtXR, skirtYR, 0.0, bottomY,
                    inCullNormal, inNormal, baseR * innerShade, baseG * innerShade, baseB * innerShade, interiorLight);
            return;
        }

        if (doorState == TentDoorState.PARTIAL) {
            double zParted = zPlane + outSign * 0.045;
            double zPartedIn = zParted - outSign * INNER_OFFSET;
            double zPartedHem = zParted + outSign * HEM_OFFSET;
            double botPartX = 0.72;
            double botPartY = bottomY + 0.02;

            // Left parted flap (outer + inner + stitched inner-edge hem)
            addPlanarEndQuad(mat, normMat, consumer, facing, zPlane, zParted, ridgeY,
                    0.0, topY, false, eaveXL, eaveYL, false, skirtXL, skirtYL, false, -botPartX, botPartY, true,
                    outNormal, outNormal, baseR * outerShade, baseG * outerShade, baseB * outerShade, exteriorLight);
            addPlanarEndQuad(mat, normMat, consumer, facing, zIn, zPartedIn, ridgeY,
                    0.0, topY, false, -botPartX, botPartY, true, skirtXL, skirtYL, false, eaveXL, eaveYL, false,
                    inCullNormal, inNormal, baseR * innerShade, baseG * innerShade, baseB * innerShade, interiorLight);

            // Stitched hem along the diagonal parted opening edge (left flap)
            addPlanarEndQuad(mat, normMat, consumer, facing, zHem, zPartedHem, ridgeY,
                    0.0, topY, false, -0.10, topY - 0.09, false, -botPartX - HEM_WIDTH, botPartY, true, -botPartX, botPartY, true,
                    outNormal, outNormal, hemR * outerShade, hemG * outerShade, hemB * outerShade, exteriorLight);

            // Right parted flap (outer + inner + stitched inner-edge hem)
            addPlanarEndQuad(mat, normMat, consumer, facing, zPlane, zParted, ridgeY,
                    0.0, topY, false, botPartX, botPartY, true, skirtXR, skirtYR, false, eaveXR, eaveYR, false,
                    outNormal, outNormal, baseR * outerShade, baseG * outerShade, baseB * outerShade, exteriorLight);
            addPlanarEndQuad(mat, normMat, consumer, facing, zIn, zPartedIn, ridgeY,
                    0.0, topY, false, eaveXR, eaveYR, false, skirtXR, skirtYR, false, botPartX, botPartY, true,
                    inCullNormal, inNormal, baseR * innerShade, baseG * innerShade, baseB * innerShade, interiorLight);

            // Stitched hem along the diagonal parted opening edge (right flap)
            addPlanarEndQuad(mat, normMat, consumer, facing, zHem, zPartedHem, ridgeY,
                    0.0, topY, false, botPartX, botPartY, true, botPartX + HEM_WIDTH, botPartY, true, 0.10, topY - 0.09, false,
                    outNormal, outNormal, hemR * outerShade, hemG * outerShade, hemB * outerShade, exteriorLight);
            return;
        }

        // OPEN: neatly rolled/tied-back narrow flaps framing the outer slopes with stitched hem accent + inner backing
        double trimDrop = 0.13;
        double topInY = ridgeY - trimDrop;
        double eaveInXL = eaveXL * 0.83;
        double eaveInYL = eaveYL - 0.03;
        double skirtInXL = skirtXL * 0.85;

        double eaveInXR = eaveXR * 0.83;
        double eaveInYR = eaveYR - 0.03;
        double skirtInXR = skirtXR * 0.85;

        // Left rolled-back flap (outer + inner + darker inner hem edge)
        addPlanarEndQuad(mat, normMat, consumer, facing, zPlane, ridgeY,
                0.0, topY, eaveXL, eaveYL, eaveInXL, eaveInYL, 0.0, topInY,
                outNormal, outNormal, baseR * outerShade, baseG * outerShade, baseB * outerShade, exteriorLight);
        addPlanarEndQuad(mat, normMat, consumer, facing, zPlane, ridgeY,
                eaveXL, eaveYL, skirtXL, skirtYL, skirtInXL, skirtYL, eaveInXL, eaveInYL,
                outNormal, outNormal, baseR * outerShade, baseG * outerShade, baseB * outerShade, exteriorLight);
        addPlanarEndQuad(mat, normMat, consumer, facing, zIn, ridgeY,
                0.0, topY, 0.0, topInY, eaveInXL, eaveInYL, eaveXL, eaveYL,
                inCullNormal, inNormal, baseR * innerShade, baseG * innerShade, baseB * innerShade, interiorLight);
        addPlanarEndQuad(mat, normMat, consumer, facing, zIn, ridgeY,
                eaveXL, eaveYL, eaveInXL, eaveInYL, skirtInXL, skirtYL, skirtXL, skirtYL,
                inCullNormal, inNormal, baseR * innerShade, baseG * innerShade, baseB * innerShade, interiorLight);

        // Stitched hem along the inner edge of the open left flap
        addPlanarEndQuad(mat, normMat, consumer, facing, zHem, ridgeY,
                0.0, topInY + 0.055, eaveInXL - 0.06, eaveInYL + 0.04, eaveInXL, eaveInYL, 0.0, topInY,
                outNormal, outNormal, hemR * outerShade, hemG * outerShade, hemB * outerShade, exteriorLight);
        addPlanarEndQuad(mat, normMat, consumer, facing, zHem, ridgeY,
                eaveInXL - 0.06, eaveInYL, skirtInXL - 0.06, skirtYL, skirtInXL, skirtYL, eaveInXL, eaveInYL,
                outNormal, outNormal, hemR * outerShade, hemG * outerShade, hemB * outerShade, exteriorLight);

        // Right rolled-back flap (outer + inner + darker inner hem edge)
        addPlanarEndQuad(mat, normMat, consumer, facing, zPlane, ridgeY,
                0.0, topY, 0.0, topInY, eaveInXR, eaveInYR, eaveXR, eaveYR,
                outNormal, outNormal, baseR * outerShade, baseG * outerShade, baseB * outerShade, exteriorLight);
        addPlanarEndQuad(mat, normMat, consumer, facing, zPlane, ridgeY,
                eaveXR, eaveYR, eaveInXR, eaveInYR, skirtInXR, skirtYR, skirtXR, skirtYR,
                outNormal, outNormal, baseR * outerShade, baseG * outerShade, baseB * outerShade, exteriorLight);
        addPlanarEndQuad(mat, normMat, consumer, facing, zIn, ridgeY,
                0.0, topY, eaveXR, eaveYR, eaveInXR, eaveInYR, 0.0, topInY,
                inCullNormal, inNormal, baseR * innerShade, baseG * innerShade, baseB * innerShade, interiorLight);
        addPlanarEndQuad(mat, normMat, consumer, facing, zIn, ridgeY,
                eaveXR, eaveYR, skirtXR, skirtYR, skirtInXR, skirtYR, eaveInXR, eaveInYR,
                inCullNormal, inNormal, baseR * innerShade, baseG * innerShade, baseB * innerShade, interiorLight);

        // Stitched hem along the inner edge of the open right flap
        addPlanarEndQuad(mat, normMat, consumer, facing, zHem, ridgeY,
                0.0, topInY + 0.055, 0.0, topInY, eaveInXR, eaveInYR, eaveInXR + 0.06, eaveInYR + 0.04,
                outNormal, outNormal, hemR * outerShade, hemG * outerShade, hemB * outerShade, exteriorLight);
        addPlanarEndQuad(mat, normMat, consumer, facing, zHem, ridgeY,
                eaveInXR + 0.06, eaveInYR, eaveInXR, eaveInYR, skirtInXR, skirtYR, skirtInXR + 0.06, skirtYR,
                outNormal, outNormal, hemR * outerShade, hemG * outerShade, hemB * outerShade, exteriorLight);
    }

    /**
     * Emits a quad on a constant-Z front/rear doorway plane using exact 1:1 planar world UVs:
     * u = lx + 2.5, v = ridgeY - ly (guarantees square 16px/block texels with zero trapezoid warp).
     */
    private static void addPlanarEndQuad(
            Matrix4f mat,
            Matrix3f normMat,
            VertexConsumer consumer,
            Direction facing,
            double zPlane,
            double ridgeY,
            double x0, double y0,
            double x1, double y1,
            double x2, double y2,
            double x3, double y3,
            Vec3 cullNormal,
            Vec3 lightNormal,
            float rf, float gf, float bf,
            int packedLight
    ) {
        addPlanarEndQuad(mat, normMat, consumer, facing, zPlane, zPlane, ridgeY,
                x0, y0, false, x1, y1, false, x2, y2, false, x3, y3, false,
                cullNormal, lightNormal, rf, gf, bf, packedLight);
    }

    private static void addPlanarEndQuad(
            Matrix4f mat,
            Matrix3f normMat,
            VertexConsumer consumer,
            Direction facing,
            double zBase,
            double zFlared,
            double ridgeY,
            double x0, double y0, boolean f0,
            double x1, double y1, boolean f1,
            double x2, double y2, boolean f2,
            double x3, double y3, boolean f3,
            Vec3 cullNormal,
            Vec3 lightNormal,
            float rf, float gf, float bf,
            int packedLight
    ) {
        Vec3 p0 = localToRel(facing, x0, y0, f0 ? zFlared : zBase);
        Vec3 p1 = localToRel(facing, x1, y1, f1 ? zFlared : zBase);
        Vec3 p2 = localToRel(facing, x2, y2, f2 ? zFlared : zBase);
        Vec3 p3 = localToRel(facing, x3, y3, f3 ? zFlared : zBase);

        addQuadExplicitUv(mat, normMat, consumer,
                p0, (float) (x0 + 2.5), (float) (ridgeY - y0),
                p1, (float) (x1 + 2.5), (float) (ridgeY - y1),
                p2, (float) (x2 + 2.5), (float) (ridgeY - y2),
                p3, (float) (x3 + 2.5), (float) (ridgeY - y3),
                cullNormal, lightNormal, rf, gf, bf, packedLight);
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

    private static void addQuadExplicitUv(
            Matrix4f mat,
            Matrix3f normMat,
            VertexConsumer consumer,
            Vec3 p0, float u0, float v0,
            Vec3 p1, float u1, float v1,
            Vec3 p2, float u2, float v2,
            Vec3 p3, float u3, float v3,
            Vec3 cullNormal,
            Vec3 lightNormal,
            float rf, float gf, float bf,
            int packedLight
    ) {
        int r = clampByte(rf);
        int g = clampByte(gf);
        int b = clampByte(bf);

        double nLen = lightNormal.length();
        float nx = 0.0F;
        float ny = 1.0F;
        float nz = 0.0F;
        if (nLen > 1.0E-5) {
            nx = (float) (lightNormal.x / nLen);
            ny = (float) (lightNormal.y / nLen);
            nz = (float) (lightNormal.z / nLen);
        }

        // Enforce consistent CCW front-facing winding toward cullNormal for GPU backface culling
        Vec3 geoNormal = p2.subtract(p0).cross(p3.subtract(p1));
        if (geoNormal.dot(cullNormal) < 0.0) {
            addVertex(consumer, mat, normMat, p0, u0, v0, packedLight, r, g, b, 255, nx, ny, nz);
            addVertex(consumer, mat, normMat, p3, u3, v3, packedLight, r, g, b, 255, nx, ny, nz);
            addVertex(consumer, mat, normMat, p2, u2, v2, packedLight, r, g, b, 255, nx, ny, nz);
            addVertex(consumer, mat, normMat, p1, u1, v1, packedLight, r, g, b, 255, nx, ny, nz);
        } else {
            addVertex(consumer, mat, normMat, p0, u0, v0, packedLight, r, g, b, 255, nx, ny, nz);
            addVertex(consumer, mat, normMat, p1, u1, v1, packedLight, r, g, b, 255, nx, ny, nz);
            addVertex(consumer, mat, normMat, p2, u2, v2, packedLight, r, g, b, 255, nx, ny, nz);
            addVertex(consumer, mat, normMat, p3, u3, v3, packedLight, r, g, b, 255, nx, ny, nz);
        }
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
