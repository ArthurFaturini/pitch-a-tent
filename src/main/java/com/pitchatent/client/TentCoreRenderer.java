package com.pitchatent.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.pitchatent.PitchATentMod;
import com.pitchatent.blockentity.TentCoreBlockEntity;
import com.pitchatent.tent.TentAnchorNode;
import com.pitchatent.tent.TentGeometry;
import com.pitchatent.tent.TentRopeEdge;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix3f;
import org.joml.Matrix4f;

import java.util.Map;
import java.util.UUID;

/**
 * Renders taut 3D ropes (1 ridgeline + 4 guy-lines) and live in-hand guide ropes
 * while a player walks between anchors.
 */
public class TentCoreRenderer implements BlockEntityRenderer<TentCoreBlockEntity> {
    private static final ResourceLocation ROPE_TEXTURE =
            ResourceLocation.fromNamespaceAndPath(PitchATentMod.MOD_ID, "textures/block/rope.png");

    private static final double TAUT_ROPE_RADIUS = 0.032;
    private static final double GUIDE_ROPE_RADIUS = 0.026;
    private static final int GUIDE_SEGMENTS = 6;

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
        if (!hasAnyTied && !hasAnyActive) {
            return;
        }

        BlockPos corePos = blockEntity.getBlockPos();
        VertexConsumer consumer = bufferSource.getBuffer(RenderType.entityCutoutNoCull(ROPE_TEXTURE));

        // 1. Render all tied taut ropes
        if (hasAnyTied) {
            for (TentRopeEdge edge : TentRopeEdge.values()) {
                if (!blockEntity.hasRope(edge)) {
                    continue;
                }
                Vec3 startRel = TentGeometry.getAnchorCoreRelativePos(
                        corePos, blockEntity.getFacing(), blockEntity.getTentType(), edge.getStart()
                );
                Vec3 endRel = TentGeometry.getAnchorCoreRelativePos(
                        corePos, blockEntity.getFacing(), blockEntity.getTentType(), edge.getEnd()
                );
                int segmentLight = getMidpointLight(level, corePos, startRel, endRel);
                renderRopeSegment(poseStack, consumer, startRel, endRel, TAUT_ROPE_RADIUS, segmentLight, 255, 255, 255, 255);
            }
        }

        // 2. Render live guide rope from anchor to player's hand while walking
        if (hasAnyActive) {
            for (Map.Entry<UUID, TentAnchorNode> entry : blockEntity.getActiveRopeAnchors().entrySet()) {
                Player player = level.getPlayerByUUID(entry.getKey());
                if (player == null) {
                    continue;
                }
                Vec3 startRel = TentGeometry.getAnchorCoreRelativePos(
                        corePos, blockEntity.getFacing(), blockEntity.getTentType(), entry.getValue()
                );
                Vec3 handWorld = player.getRopeHoldPosition(partialTick);
                Vec3 endRel = handWorld.subtract(corePos.getX(), corePos.getY(), corePos.getZ());

                renderSaggedRope(poseStack, consumer, level, corePos, startRel, endRel, GUIDE_ROPE_RADIUS, 255, 236, 170, 255);
            }
        }
    }

    @Override
    public boolean shouldRenderOffScreen(TentCoreBlockEntity blockEntity) {
        return blockEntity.hasActiveRopeAnchors();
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
