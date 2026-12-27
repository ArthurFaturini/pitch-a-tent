package com.pitchatent.network;

import com.pitchatent.sleepingbag.RestingSessionManager;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/**
 * Client -> Server packet requesting to stand up from Cozy Rest Mode.
 */
public final class C2SStopRestPacket {
    public static final C2SStopRestPacket INSTANCE = new C2SStopRestPacket();

    private C2SStopRestPacket() {
    }

    public void encode(FriendlyByteBuf buf) {
    }

    public static C2SStopRestPacket decode(FriendlyByteBuf buf) {
        return INSTANCE;
    }

    public void handle(Supplier<NetworkEvent.Context> ctxSupplier) {
        NetworkEvent.Context ctx = ctxSupplier.get();
        ctx.enqueueWork(() -> {
            ServerPlayer sender = ctx.getSender();
            if (sender != null) {
                RestingSessionManager.stopResting(sender);
            }
        });
        ctx.setPacketHandled(true);
    }
}
