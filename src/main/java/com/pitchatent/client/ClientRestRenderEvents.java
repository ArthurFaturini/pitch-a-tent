package com.pitchatent.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.pitchatent.PitchATentMod;
import com.pitchatent.block.SleepingBagBlock;
import com.pitchatent.sleepingbag.SleepingBagRules;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.event.RenderNameTagEvent;
import net.minecraftforge.client.event.RenderPlayerEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.EntityEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.Optional;

/**
 * Client-only player pose, eye-height, and rendering adjustments for Pitch A Tent sleeping bags:
 * - Enforces {@code Pose.SLEEPING} on client players in Cozy Rest Mode so {@code updatePlayerPose()}
 *   never overrides them into standing, crouching, or crawling under sloped tent walls.
 * - Raises first-person eye height in Cozy Rest Mode to pillow height matching vanilla beds.
 * - Aligns both Cozy Rest Mode and Vanilla Sleep models flush onto the sleeping bag surface using
 *   dynamic Y compensation (preventing sinking underground or floating above the bag).
 */
@Mod.EventBusSubscriber(modid = PitchATentMod.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE, value = Dist.CLIENT)
public final class ClientRestRenderEvents {
    private static boolean pushedPose = false;
    private static boolean savedRotations = false;
    private static float appliedRestYaw = 0.0F;
    private static float prevBodyRot;
    private static float prevBodyRotO;
    private static float prevHeadRot;
    private static float prevHeadRotO;

    private ClientRestRenderEvents() {
    }

    @SubscribeEvent
    public static void onClientPlayerTick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.START) {
            return;
        }
        Player player = event.player;
        if (player == null || !player.level().isClientSide) {
            return;
        }
        ClientRestState.Entry restEntry = ClientRestState.get(player.getUUID());
        if (restEntry != null && player.getSleepingPos().isEmpty()) {
            player.setForcedPose(Pose.SLEEPING);
            if (player.getPose() != Pose.SLEEPING) {
                player.setPose(Pose.SLEEPING);
                player.refreshDimensions();
            }
            player.setDeltaMovement(Vec3.ZERO);
            return;
        }

        Optional<BlockPos> sleepingPos = player.getSleepingPos();
        if (sleepingPos.isPresent() && player.level().isLoaded(sleepingPos.get())) {
            BlockState state = player.level().getBlockState(sleepingPos.get());
            if (state.getBlock() instanceof SleepingBagBlock bagBlock) {
                float expectedEyeHeight = bagBlock.getTier().getVanillaSleepEyeHeight();
                if (Math.abs(player.getEyeHeight() - expectedEyeHeight) > 0.01F) {
                    player.refreshDimensions();
                }
            }
        }
    }

    @SubscribeEvent
    public static void onEntitySize(EntityEvent.Size event) {
        if (!(event.getEntity() instanceof Player player) || event.getPose() != Pose.SLEEPING) {
            return;
        }
        if (player.level() == null || !player.level().isClientSide) {
            return;
        }
        ClientRestState.Entry restEntry = ClientRestState.get(player.getUUID());
        if (restEntry != null && player.getSleepingPos().isEmpty()) {
            event.setNewEyeHeight(restEntry.tier().getRestEyeHeight());
            return;
        }
        SleepingBagBlock bagBlock = resolveSleepingBagAtSleepPos(player);
        if (bagBlock != null) {
            event.setNewEyeHeight(bagBlock.getTier().getVanillaSleepEyeHeight());
        }
    }

    private static SleepingBagBlock resolveSleepingBagAtSleepPos(Player player) {
        Optional<BlockPos> sleepingPos = player.getSleepingPos();
        if (sleepingPos.isPresent() && player.level().isLoaded(sleepingPos.get())) {
            BlockState state = player.level().getBlockState(sleepingPos.get());
            if (state.getBlock() instanceof SleepingBagBlock bagBlock) {
                return bagBlock;
            }
        }
        // Fallback for when LivingEntity#startSleeping calls setPose(SLEEPING) right before setSleepingPos(pos)
        BlockPos pos = player.blockPosition();
        if (player.level().isLoaded(pos)) {
            BlockState state = player.level().getBlockState(pos);
            if (state.getBlock() instanceof SleepingBagBlock bagBlock && state.getValue(SleepingBagBlock.PART).isUnrolled()) {
                return bagBlock;
            }
        }
        return null;
    }

    @SubscribeEvent(priority = EventPriority.LOWEST, receiveCanceled = false)
    public static void onRenderPlayerPre(RenderPlayerEvent.Pre event) {
        pushedPose = false;
        savedRotations = false;
        appliedRestYaw = 0.0F;
        Player player = event.getEntity();
        if (player == null || !player.hasPose(Pose.SLEEPING)) {
            return;
        }

        double interpolatedY = Mth.lerp(event.getPartialTick(), player.yo, player.getY());

        // Case 1: Cozy Rest Mode (forced Pose.SLEEPING synced via ClientRestState, no vanilla sleepingPos)
        ClientRestState.Entry restEntry = ClientRestState.get(player.getUUID());
        if (restEntry != null && player.getSleepingPos().isEmpty()) {
            Direction bedFacing = restEntry.bedFacing();
            float targetYaw = SleepingBagRules.sleepDirectionToBodyYaw(bedFacing);

            prevBodyRot = player.yBodyRot;
            prevBodyRotO = player.yBodyRotO;
            prevHeadRot = player.yHeadRot;
            prevHeadRotO = player.yHeadRotO;
            savedRotations = true;

            // Forge's LivingEntity#getBedOrientation returns Direction.UP when sleepingPos is empty,
            // so LivingEntityRenderer#setupRotations ignores yBodyRot and always applies Ry(0) * Rz(90) * Ry(270).
            // Zeroing body/head rotations (so netHeadYaw == 0 and any fallback is 0) and rotating the PoseStack
            // by targetYaw after the head-to-feet translation reproduces vanilla bed alignment identically.
            player.yBodyRot = 0.0F;
            player.yBodyRotO = 0.0F;
            player.yHeadRot = 0.0F;
            player.yHeadRotO = 0.0F;

            // Match vanilla LivingEntityRenderer sleeping shift: head sits at pillow (headPos), feet extend toward FOOT
            float headToFeetShift = player.getEyeHeight(Pose.STANDING) - 0.1F;
            double targetY = restEntry.headPos().getY() + restEntry.tier().getLyingRenderY();
            double offsetY = targetY - interpolatedY;

            PoseStack poseStack = event.getPoseStack();
            poseStack.pushPose();
            poseStack.translate(
                    -bedFacing.getStepX() * headToFeetShift,
                    offsetY,
                    -bedFacing.getStepZ() * headToFeetShift
            );
            poseStack.mulPose(Axis.YP.rotationDegrees(targetYaw));
            appliedRestYaw = targetYaw;
            pushedPose = true;
            return;
        }

        // Case 2: Vanilla sleep on a Pitch A Tent SleepingBagBlock -> place flush onto the bag surface
        Optional<BlockPos> sleepingPos = player.getSleepingPos();
        if (sleepingPos.isPresent() && player.level() != null && player.level().isLoaded(sleepingPos.get())) {
            BlockState state = player.level().getBlockState(sleepingPos.get());
            if (state.getBlock() instanceof SleepingBagBlock bagBlock) {
                double targetY = sleepingPos.get().getY() + bagBlock.getTier().getLyingRenderY();
                double offsetY = targetY - interpolatedY;
                PoseStack poseStack = event.getPoseStack();
                poseStack.pushPose();
                poseStack.translate(0.0D, offsetY, 0.0D);
                pushedPose = true;
            }
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onRenderNameTag(RenderNameTagEvent event) {
        if (pushedPose && appliedRestYaw != 0.0F && event.getEntity() instanceof Player) {
            // Undo the Y-axis rest-body rotation right before EntityRenderer renders the billboard nametag
            // so multiplayer nametags stay cleanly camera-facing instead of rotated sideways.
            event.getPoseStack().mulPose(Axis.YP.rotationDegrees(-appliedRestYaw));
            appliedRestYaw = 0.0F;
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onRenderPlayerPost(RenderPlayerEvent.Post event) {
        appliedRestYaw = 0.0F;
        if (savedRotations) {
            Player player = event.getEntity();
            if (player != null) {
                player.yBodyRot = prevBodyRot;
                player.yBodyRotO = prevBodyRotO;
                player.yHeadRot = prevHeadRot;
                player.yHeadRotO = prevHeadRotO;
            }
            savedRotations = false;
        }
        if (pushedPose) {
            event.getPoseStack().popPose();
            pushedPose = false;
        }
    }

    @SubscribeEvent
    public static void onClientLoggingOut(ClientPlayerNetworkEvent.LoggingOut event) {
        ClientRestState.clear();
        Minecraft mc = Minecraft.getInstance();
        if (mc.player != null) {
            mc.player.setForcedPose(null);
        }
    }
}
