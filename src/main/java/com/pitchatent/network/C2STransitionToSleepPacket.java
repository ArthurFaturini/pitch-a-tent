package com.pitchatent.network;

import com.pitchatent.sleepingbag.RestingSessionManager;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/**
 * Client -> Server packet requesting to transition from Cozy Rest Mode inside a tent
 * into full vanilla sleep until dawn (without overwriting player respawn).
 */
public final class C2STransitionToSleepPacket {
    public static final C2STransitionToSleepPacket INSTANCE = new C2STransitionToSleepPacket();

    private C2STransitionToSleepPacket() {
    }

    public void encode(FriendlyByteBuf buf) {
    }

    public static C2STransitionToSleepPacket decode(FriendlyByteBuf buf) {
        return INSTANCE;
    }

    public void handle(Supplier<NetworkEvent.Context> ctxSupplier) {
        NetworkEvent.Context ctx = ctxSupplier.get();
        ctx.enqueueWork(() -> {
            ServerPlayer sender = ctx.getSender();
            if (sender != null) {
                RestingSessionManager.transitionToVanillaSleep(sender);
            }
        });
        ctx.setPacketHandled(true);
    }
}
