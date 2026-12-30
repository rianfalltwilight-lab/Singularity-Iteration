// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.machine.processing;

import com.miophas.singularity_iteration.common.Singularity_Iteration;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** Optional S2C. Initial snapshots still travel with the full chunk tag. */
public record WorkshopSignalPacket(BlockPos pos, byte kind, long sample) implements CustomPacketPayload {
    static final byte PRESS = 1, HYDRAULIC = 2, THERMAL = 3, FORMER = 4, FAST_FORMER = 5;
    static final byte DIESEL = 6, SEMIFLUID = 7, ADVANCED_SEMIFLUID = 8;
    static final byte CYCLONE_TRIP = 9;
    public static final byte FORMER_TRIP = 10, FAST_FORMER_TRIP = 11;
    static final byte MILL_TRIP = 12, PRESS_TRIP = 13, HYDRAULIC_TRIP = 14;
    public static final Type<WorkshopSignalPacket> TYPE =
        new Type<>(ResourceLocation.fromNamespaceAndPath(Singularity_Iteration.MOD_ID, "workshop_signal"));
    public static final StreamCodec<FriendlyByteBuf, WorkshopSignalPacket> CODEC = StreamCodec.of(
        (buf, packet) -> {
            buf.writeBlockPos(packet.pos);
            buf.writeByte(packet.kind);
            buf.writeLong(packet.sample);
        },
        buf -> new WorkshopSignalPacket(buf.readBlockPos(), buf.readByte(), buf.readLong()));

    @Override public Type<WorkshopSignalPacket> type() { return TYPE; }

    public static final byte CRANK = 36;

    public static void crank(net.minecraft.world.level.block.entity.BlockEntity machine, long sequence) {
        WorkshopSignal.publish(machine, CRANK, sequence);
    }

    public interface Receiver {
        void acceptAcousticSample(WorkshopSignalPacket packet);
    }

    /** The registrar dispatches on the client main thread. Never request a chunk for an audio sample. */
    public static void handle(WorkshopSignalPacket packet, IPayloadContext context) {
        var player = context.player();
        if (player == null || !player.level().isClientSide()) return;
        var level = player.level();
        if (level.isLoaded(packet.pos) && level.getBlockEntity(packet.pos) instanceof Receiver receiver)
            receiver.acceptAcousticSample(packet);
    }
}
