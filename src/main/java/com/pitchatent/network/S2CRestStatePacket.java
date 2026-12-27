package com.pitchatent.network;

import com.pitchatent.client.ClientRestHandler;
import com.pitchatent.sleepingbag.SleepingBagTier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.UUID;
import java.util.function.Supplier;

/**
 * Server -> Client packet synchronizing whether a player is currently in Cozy Rest Mode
 * on a sleeping bag, including bed orientation and comfort metadata for rendering and
 * context-aware ambient thoughts.
 */
public record S2CRestStatePacket(
        UUID playerId,
        boolean resting,
        BlockPos headPos,
        Direction bedFacing,
        SleepingBagTier tier,
        boolean hasGroundsheet,
        boolean regenActive,
        int regenIntervalTicks,
        int regenElapsedTicks
) {
    public static S2CRestStatePacket stop(UUID playerId) {
        return new S2CRestStatePacket(
                playerId,
                false,
                BlockPos.ZERO,
                Direction.NORTH,
                SleepingBagTier.BASIC,
                false,
                false,
                0,
                0
        );
    }

    public void encode(FriendlyByteBuf buf) {
        buf.writeUUID(this.playerId);
        buf.writeBoolean(this.resting);
        if (this.resting) {
            buf.writeBlockPos(this.headPos);
            buf.writeByte(this.bedFacing.get2DDataValue());
            buf.writeByte(this.tier.ordinal());
            buf.writeBoolean(this.hasGroundsheet);
            buf.writeBoolean(this.regenActive);
            buf.writeVarInt(Math.max(0, this.regenIntervalTicks));
            buf.writeVarInt(Math.max(0, this.regenElapsedTicks));
        }
    }

    public static S2CRestStatePacket decode(FriendlyByteBuf buf) {
        UUID playerId = buf.readUUID();
        boolean resting = buf.readBoolean();
        if (!resting) {
            return stop(playerId);
        }
        BlockPos headPos = buf.readBlockPos();
        Direction bedFacing = Direction.from2DDataValue(buf.readByte());
        SleepingBagTier tier = SleepingBagTier.byOrdinal(buf.readByte());
        boolean hasGroundsheet = buf.readBoolean();
        boolean regenActive = buf.readBoolean();
        int regenIntervalTicks = buf.readVarInt();
        int regenElapsedTicks = buf.readVarInt();
        return new S2CRestStatePacket(
                playerId,
                true,
                headPos,
                bedFacing,
                tier,
                hasGroundsheet,
                regenActive,
                regenIntervalTicks,
                regenElapsedTicks
        );
    }

    public void handle(Supplier<NetworkEvent.Context> ctxSupplier) {
        NetworkEvent.Context ctx = ctxSupplier.get();
        ctx.enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> ClientRestHandler.handleRestState(this)));
        ctx.setPacketHandled(true);
    }
}
