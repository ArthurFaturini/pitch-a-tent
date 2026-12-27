package com.pitchatent.client;

import com.pitchatent.network.S2CRestStatePacket;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.player.Player;

/**
 * Client-only handler for {@link S2CRestStatePacket}.
 * Only ever invoked through {@code DistExecutor.unsafeRunWhenOn(Dist.CLIENT, ...)}
 * so Dedicated Servers never touch client classes.
 */
public final class ClientRestHandler {
    private ClientRestHandler() {
    }

    public static void handleRestState(S2CRestStatePacket packet) {
        Minecraft mc = Minecraft.getInstance();
        Player target = mc.level != null ? mc.level.getPlayerByUUID(packet.playerId()) : null;
        if (target == null && mc.player != null && mc.player.getUUID().equals(packet.playerId())) {
            target = mc.player;
        }

        if (packet.resting()) {
            ClientRestState.Entry entry = new ClientRestState.Entry(
                    packet.headPos(),
                    packet.bedFacing(),
                    packet.tier(),
                    packet.hasGroundsheet(),
                    packet.regenActive(),
                    packet.regenIntervalTicks(),
                    packet.regenElapsedTicks()
            );
            ClientRestState.setResting(packet.playerId(), entry);

            if (target != null) {
                target.setForcedPose(Pose.SLEEPING);
                if (target.getPose() != Pose.SLEEPING) {
                    target.setPose(Pose.SLEEPING);
                    target.refreshDimensions();
                }
            }

            if (mc.player != null && mc.player.getUUID().equals(packet.playerId())) {
                if (mc.screen instanceof RestOverlayScreen overlay) {
                    overlay.onRestStateUpdated(entry);
                } else {
                    mc.setScreen(new RestOverlayScreen(entry));
                }
            }
        } else {
            ClientRestState.remove(packet.playerId());
            if (target != null) {
                target.setForcedPose(null);
                target.refreshDimensions();
            }
            if (mc.player != null
                    && mc.player.getUUID().equals(packet.playerId())
                    && mc.screen instanceof RestOverlayScreen) {
                mc.setScreen(null);
            }
        }
    }
}
