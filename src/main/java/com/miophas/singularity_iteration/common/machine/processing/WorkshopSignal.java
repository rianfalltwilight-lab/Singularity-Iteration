// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.machine.processing;

import com.miophas.singularity_iteration.common.blockentity.producer.mio_icif_centrifuge_elc;
import com.miophas.singularity_iteration.common.energy.EngineGovernor;
import com.miophas.singularity_iteration.common.energy.EngineMachine;
import com.miophas.singularity_iteration.core.prefab.state.StateIO;
import com.miophas.singularity_iteration.core.runtime.sync.ClientSyncThrottle;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.neoforge.network.PacketDistributor;

/** One transient observer sample per machine. Full chunk tags carry the latest sample even during coalescing. */
public abstract class WorkshopSignal {
    private static final long ABSENT = -1;
    private final String key;
    private final byte kind;
    private long sent = ABSENT;
    private long current = ABSENT;
    private long lastTick = Long.MIN_VALUE;
    private boolean pendingEdge;
    private int pushes;

    WorkshopSignal(String key, byte kind) {
        this.key = key;
        this.kind = kind;
    }

    public final boolean known() { return current != ABSENT; }
    public final int syncCount() { return pushes; }
    final long sample() { return known() ? current : 0; }
    final long sent() { return sent; }

    /** Delay the placement baseline one tick. A brief edge still needs its tail for mid-window observers. */
    final boolean due(long now, long value, boolean edge, boolean bulk) {
        current = value;
        if (lastTick == Long.MIN_VALUE) {
            lastTick = now;
            return false;
        }
        long elapsed = now - lastTick;
        pendingEdge |= edge;
        if (elapsed == 0) return false;
        if (elapsed > 0 && sent != ABSENT) {
            if (!pendingEdge && !bulk) return false;
            int interval = pendingEdge ? ClientSyncThrottle.MIN_INTERVAL_TICKS : 10;
            if (elapsed < interval) return false;
        }
        pendingEdge = false;
        sent = current;
        lastTick = now;
        return true;
    }

    public final void state(StateIO s) {
        if (s.sending() && known()) s.io(key, current, StateIO.SYNC_ONLY);
        else if (s.receiving()) read(s.tag());
    }

    private void read(CompoundTag tag) {
        current = tag.contains(key, Tag.TAG_LONG) ? tag.getLong(key) : ABSENT;
    }

    public final boolean receiveDelta(WorkshopSignalPacket packet) {
        // A different machine may have replaced the sender at the same position.
        if (packet.kind() != kind || packet.sample() < 0) return false;
        current = packet.sample();
        return true;
    }

    final WorkshopSignalPacket delta(BlockPos pos) {
        return new WorkshopSignalPacket(pos, kind, sent);
    }

    /** An older listener would treat a partial block entity tag as a full update. */
    final void publish(BlockEntity machine) {
        if (publish(machine, kind, sent)) pushes++;
    }

    static boolean publish(BlockEntity machine, byte kind, long sample) {
        if (!(machine.getLevel() instanceof ServerLevel level) || machine.isRemoved()) return false;
        var players = level.getChunkSource().chunkMap.getPlayers(new ChunkPos(machine.getBlockPos()), false);
        WorkshopSignalPacket packet = null;
        for (var player : players) {
            if (player.connection == null || !player.connection.hasChannel(WorkshopSignalPacket.TYPE)) continue;
            if (packet == null) packet = new WorkshopSignalPacket(machine.getBlockPos(), kind, sample);
            PacketDistributor.sendToPlayer(player, packet);
        }
        return packet != null;
    }

    public interface Governed extends EngineMachine, WorkshopSignalPacket.Receiver {
        Engine acousticEngine();

        @Override
        default void acceptAcousticSample(WorkshopSignalPacket packet) {
            acousticEngine().receiveDelta(packet);
        }
    }

    /** Four original 11-bit lanes plus a signed reserve trend at bit 44. Old samples decode as neutral. The shaft can coast with no output, even while the governor still reports load. */
    public static final class Engine extends WorkshopSignal {
        private static final int RPM = 0, LOAD = 11, WARMTH = 22, OUTPUT = 33;
        private static final int SCALE = 1024;

        private Engine(byte kind) { super("si_engine", kind); }
        public static Engine diesel() { return new Engine(WorkshopSignalPacket.DIESEL); }
        public static Engine semifluid() { return new Engine(WorkshopSignalPacket.SEMIFLUID); }
        public static Engine advancedSemifluid() { return new Engine(WorkshopSignalPacket.ADVANCED_SEMIFLUID); }

        private static int lane(long sample, int shift) { return (int)(sample >>> shift) & 2047; }
        private double fraction(int shift) { return Math.min(SCALE, lane(sample(), shift)) / (double) SCALE; }
        public double rpm() { return Math.min(1800, lane(sample(), RPM)); }
        public double load() { return fraction(LOAD); }
        public double warmth() { return fraction(WARMTH); }
        public double output() { return fraction(OUTPUT); }

        private static final int TREND = 44;
        private long previousEU, previousTick = Long.MIN_VALUE;
        private double trend;

        private static int trendCode(long value) { return (byte)(value >>> TREND); }
        public double discharge() { return Math.clamp(trendCode(sample()) / 127., -1, 1); }

        // Sample the internal reserve after generation. Positive means net discharge, not a grid fault.
        void meter(long now, long eu, double rated) {
            if (previousTick == Long.MIN_VALUE || now - previousTick != 1 || !(rated > 0)) trend = 0;
            else {
                double delta = Math.clamp((previousEU - eu) / rated, -1, 1);
                trend += (delta - trend) * .12;
            }
            previousEU = eu;
            previousTick = now;
        }

        public void observe(BlockEntity machine, EngineGovernor engine, double rated) {
            var level = machine.getLevel();
            if (level == null) return;
            if (machine instanceof Governed source)
                meter(level.getGameTime(), source.getEnergyStorage().getAmount(), rated);
            if (update(level.getGameTime(), engine, rated)) publish(machine);
        }

        private static long scaled(double value) { return Math.round(SCALE * Math.clamp(value, 0, 1)); }

        boolean update(long now, EngineGovernor engine, double rated) {
            // The governor decays exponentially. Quantise its tail to a definite stop for all listeners.
            long rpm = engine.rpm() < 8 ? 0 : Math.round(Math.min(1800, engine.rpm()));
            long load = scaled(engine.load());
            long warmth = scaled((engine.coolant() - 20) / 60);
            long output = rated > 0 ? scaled(engine.lastOutput() / rated) : 0;
            long balance = output > 0 ? Math.round(127 * trend) : 0;
            long value = rpm | (load << LOAD) | (warmth << WARMTH) | (output << OUTPUT)
                | ((balance & 255L) << TREND);
            long old = sent();
            boolean edge = (rpm == 0) != (lane(old, RPM) == 0) || (output == 0) != (lane(old, OUTPUT) == 0);
            // Do not broadcast coolant decay from a parked machine. Late joiners get the current reading.
            boolean bulk = rpm > 0 && (Math.abs(rpm - lane(old, RPM)) >= 18
                || Math.abs(load - lane(old, LOAD)) >= SCALE / 32
                || Math.abs(warmth - lane(old, WARMTH)) >= SCALE / 16
                || Math.abs(output - lane(old, OUTPUT)) >= SCALE / 32
                || Math.abs(balance - trendCode(old)) >= 12
                || (Math.abs(balance) < 3 && Math.abs(trendCode(old)) >= 3));
            return due(now, value, edge, bulk);
        }
    }

    /** Forming mode comes from the block state, actual motion from work edges. */
    public static final class Former extends WorkshopSignal {
        public Former(boolean advanced) {
            super("si_forming", advanced ? WorkshopSignalPacket.FAST_FORMER : WorkshopSignalPacket.FORMER);
        }
        public boolean forming() { return sample() == 1; }
        public void observe(BlockEntity machine, boolean working) {
            if (machine.getLevel() != null && update(machine.getLevel().getGameTime(), working)) publish(machine);
        }
        boolean update(long now, boolean working) {
            // The block's lit property deliberately lingers after the last actual work tick.
            long value = working ? 1 : 0;
            return due(now, value, value != sent(), false);
        }
    }

    /** Bits 0..1 action, 2..12 normalised pressure, 13..44 cumulative operations. */
    public static final class Press extends WorkshopSignal {
        private static final int PRESSING = 1, PUMPING = 2, SCALE = 1024;
        private int operations;
        private long previousEnergy = -1;
        private int pumpTail;

        public Press() { this(false); }
        public Press(boolean hydraulic) {
            super("si_press", hydraulic ? WorkshopSignalPacket.HYDRAULIC : WorkshopSignalPacket.PRESS);
        }

        public boolean pressing() { return (sample() & PRESSING) != 0; }
        public boolean pumping() { return (sample() & PUMPING) != 0; }
        public double pressure() { return Math.min(SCALE, pressure(sample())) / (double) SCALE; }
        private static int pressure(long value) { return (int) ((value >>> 2) & 2047); }
        public int strokes() { return (int) (sample() >>> 13); }

        void completed(int count) { operations += count; }

        void observe(BlockEntity machine, boolean advancing, boolean charging, long stored, long capacity) {
            if (machine.getLevel() != null && update(machine.getLevel().getGameTime(), advancing, charging, stored, capacity))
                publish(machine);
        }

        boolean update(long now, boolean advancing, boolean charging, long stored, long capacity) {
            // A held press can have its lamp lit for the whole wait. Only rising energy drives the pump.
            if (!charging) pumpTail = 0;
            else if (previousEnergy >= 0 && stored > previousEnergy) pumpTail = 5;
            else if (pumpTail > 0) pumpTail--;
            previousEnergy = stored;
            boolean stroke = advancing || operations != strokes();
            int flags = stroke ? PRESSING : pumpTail > 0 ? PUMPING : 0;
            int level = (int) Math.round(SCALE * Math.clamp((double) stored / Math.max(1, capacity), 0, 1));
            long value = (Integer.toUnsignedLong(operations) << 13) | (level << 2) | flags;
            boolean edge = ((sent() ^ value) & 3) != 0;
            boolean bulk = (sent() >>> 13) != (value >>> 13) || Math.abs(pressure(sent()) - level) >= SCALE / 32;
            return due(now, value, edge, bulk);
        }
    }

    /** A thermal centrifuge may heat and spin at once. A powerless charge can also hold heat without cooling. */
    public static final class Thermal extends WorkshopSignal {
        private static final int PROCESSING = 1, HEATING = 2, COOLING = 4;
        private static final int SCALE = 4000;
        private static final long CLOCK_MASK = (1L << 35) - 1;

        public Thermal() { super("si_thermal", WorkshopSignalPacket.THERMAL); }

        public boolean processing() { return (sample() & PROCESSING) != 0; }
        public boolean heating() { return (sample() & HEATING) != 0; }
        public double speed(long now) { return speed(sample(), now); }
        public double heat(long now) { return heat(sample(), now) / (double) mio_icif_centrifuge_elc.MAX_HEAT; }

        // 35 low game-time bits, 13 heat bits, 12 speed bits and three independent action flags.
        private static long elapsed(long value, long now) {
            long ticks = (now - (value >>> 28)) & CLOCK_MASK;
            return ticks > CLOCK_MASK / 2 ? 0 : ticks;
        }

        private static double speed(long value, long now) {
            double rate = (value & PROCESSING) != 0 ? mio_icif_centrifuge_elc.SPIN_UP_PER_TICK
                : -mio_icif_centrifuge_elc.COAST_PER_TICK;
            return Math.clamp(((value >>> 3) & 4095) / (double) SCALE + elapsed(value, now) * rate, 0, 1);
        }

        private static int heat(long value, long now) {
            int rate = (value & HEATING) != 0 ? mio_icif_centrifuge_elc.HEAT_GENERATION_RATE
                : (value & COOLING) != 0 ? -mio_icif_centrifuge_elc.HEAT_COOLING_RATE : 0;
            return Math.clamp(((value >>> 15) & 8191) + elapsed(value, now) * rate, 0, mio_icif_centrifuge_elc.MAX_HEAT);
        }

        public void observe(BlockEntity machine, double speed, boolean processing, int before, int after) {
            if (machine.getLevel() != null && update(machine.getLevel().getGameTime(), speed, processing, before, after))
                publish(machine);
        }

        boolean update(long now, double speed, boolean processing, int before, int after) {
            int flags = (processing ? PROCESSING : 0) | (after > before ? HEATING : after < before ? COOLING : 0);
            long rotor = Math.round(Math.clamp(speed, 0, 1) * SCALE);
            long value = ((now & CLOCK_MASK) << 28) | ((long) after << 15) | (rotor << 3) | flags;
            boolean edge = ((sent() ^ value) & 7) != 0;
            boolean correction = Math.abs(speed(sent(), now) - speed) > .001 || heat(sent(), now) != after;
            return due(now, value, edge, correction);
        }
    }
}
