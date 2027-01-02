// SPDX-License-Identifier: Apache-2.0
package com.miophas.atlas.net;

import com.miophas.atlas.Atlas;
import com.miophas.atlas.world.CoreEntity;
import com.miophas.atlas.world.CoreMenu;
import com.miophas.atlas.world.PistonEntity;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.ChunkPos;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/** The three messages of ATLAS: what a machine does (to all who can see it), what its window shows (to the one who has it open), and what that player asks for. */
public final class Net {
    private static final int MOST = 64;
    /** A few numbers from which every moving part follows. {@code open}: seconds of unfolding. {@code to}: whether it goes on opening or closing. {@code zones}: one bit for each that stands whole. {@code asked}: one for each that the player wants. {@code site}: the cell in which the site works now. */
    public record Pulse(BlockPos pos, int layout, float open, byte way, float to, int zones, int asked, float[] value, long site) implements CustomPacketPayload {
        public static final Type<Pulse> TYPE = new Type<>(Atlas.id("pulse")); public static final StreamCodec<RegistryFriendlyByteBuf, Pulse> CODEC = StreamCodec.of(Pulse::write, Pulse::read);
        private static void write(RegistryFriendlyByteBuf b, Pulse p) { b.writeBlockPos(p.pos); b.writeByte(p.layout); b.writeFloat(p.open); b.writeByte(p.way); b.writeFloat(p.to); b.writeVarInt(p.zones); b.writeVarInt(p.asked); b.writeByte(p.value.length); for (float v : p.value) b.writeFloat(v); b.writeLong(p.site); }
        private static Pulse read(RegistryFriendlyByteBuf b) { var at = b.readBlockPos(); int l = b.readByte(); float o = b.readFloat(); byte w = b.readByte(); float t = b.readFloat(); int z = b.readVarInt(), q = b.readVarInt(); var v = new float[Math.min(MOST, b.readUnsignedByte())]; for (int i = 0; i < v.length; i++) v[i] = b.readFloat(); return new Pulse(at, l, o, w, t, z, q, v, b.readLong()); }
        @Override public Type<Pulse> type() { return TYPE; }
    }
    public record Report(BlockPos pos, String what, CompoundTag tag) implements CustomPacketPayload {
        public static final Type<Report> TYPE = new Type<>(Atlas.id("report")); public static final StreamCodec<RegistryFriendlyByteBuf, Report> CODEC = StreamCodec.of((b, p) -> { b.writeBlockPos(p.pos); b.writeUtf(p.what, 16); b.writeNbt(p.tag); }, b -> new Report(b.readBlockPos(), b.readUtf(16), b.readNbt()));
        @Override public Type<Report> type() { return TYPE; }
    }
    public record Order(BlockPos pos, String what, long number, String text) implements CustomPacketPayload {
        public static final Type<Order> TYPE = new Type<>(Atlas.id("order")); public static final StreamCodec<RegistryFriendlyByteBuf, Order> CODEC = StreamCodec.of((b, p) -> { b.writeBlockPos(p.pos); b.writeUtf(p.what, 16); b.writeVarLong(p.number); b.writeUtf(p.text, 256); }, b -> new Order(b.readBlockPos(), b.readUtf(16), b.readVarLong(), b.readUtf(256)));
        @Override public Type<Order> type() { return TYPE; }
    }
    /** Set by the client. */
    public static Consumer<Report> window = r -> { };
    private Net() { }
    public static void register(RegisterPayloadHandlersEvent e) {
        var r = e.registrar("1");
        r.playToClient(Pulse.TYPE, Pulse.CODEC, (p, c) -> { var t = c.player().level().getBlockEntity(p.pos); if (t instanceof CoreEntity core) core.hear(p); else if (t instanceof PistonEntity g) g.hear(p); });
        r.playToClient(Report.TYPE, Report.CODEC, (p, c) -> window.accept(p));
        // only the building whose window this player has open listens to the player
        r.playToServer(Order.TYPE, Order.CODEC, (p, c) -> { if (c.player() instanceof ServerPlayer s && s.containerMenu instanceof CoreMenu m && m.core != null && m.core.getBlockPos().equals(p.pos) && m.stillValid(s)) m.core.order(s, p); });
    }
    public static void near(ServerLevel l, BlockPos p, CustomPacketPayload m) { PacketDistributor.sendToPlayersTrackingChunk(l, new ChunkPos(p), m); }
    public static void to(ServerPlayer p, CustomPacketPayload m) { PacketDistributor.sendToPlayer(p, m); }
}
