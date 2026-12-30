// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.machine.processing;

import net.minecraft.world.level.block.entity.BlockEntity;

/** Heat is a stored quantity. Only paid input or work done this tick can start the sound. */
public final class WorkshopThermal extends WorkshopSignal {
    private static final byte INDUCTION = 37, BOILER = 38, FURNACE = 39;
    private static final int SCALE = 40, INPUT = 8, WORK = 12, SHIFT = 6, MASK = (1 << SHIFT) - 1;

    public interface Source extends WorkshopSignalPacket.Receiver {
        WorkshopThermal acousticThermal();

        @Override default void acceptAcousticSample(WorkshopSignalPacket packet) {
            acousticThermal().receiveDelta(packet);
        }
    }

    private WorkshopThermal(String key, byte kind) { super(key, kind); }
    public static WorkshopThermal induction() { return new WorkshopThermal("si_induction", INDUCTION); }
    public static WorkshopThermal boiler() { return new WorkshopThermal("si_boiler", BOILER); }
    public static WorkshopThermal furnace() { return new WorkshopThermal("si_furnace", FURNACE); }

    // Bits above the original heat and work lanes are optional. A valve setting alone is silent.
    public int steamSetting() { return power(sample()) > INPUT ? Math.min(300, (int)((sample() >>> 12) & 511)) : 0; }
    public boolean processing() { return power(sample()) > INPUT; }

    private static int power(long value) { return (int) value & MASK; }
    private static int warmth(long value) { return (int) (value >>> SHIFT) & MASK; }
    public boolean active() { return power(sample()) != 0; }
    public double heat() { return Math.min(SCALE, warmth(sample())) / (double) SCALE; }
    public double load() { return Math.min(SCALE, power(sample())) / (double) SCALE; }

    /** All inputs are fractions of their rated ranges. Heating alone occupies the lowest fifth of the mix. */
    public void observe(BlockEntity machine, double heat, double input, boolean working, double throughput) {
        observe(machine, heat, input, working, throughput, 0);
    }

    public void observe(BlockEntity machine, double heat, double input, boolean working, double throughput, int setting) {
        var level = machine.getLevel();
        if (level != null && update(level.getGameTime(), heat, input, working, throughput, setting)) publish(machine);
    }

    private static int quantise(double fraction, int range) {
        return (int) Math.round(Math.clamp(fraction, 0, 1) * range);
    }

    boolean update(long now, double heat, double input, boolean working, double throughput) {
        return update(now, heat, input, working, throughput, 0);
    }

    boolean update(long now, double heat, double input, boolean working, double throughput, int setting) {
        int draw = input > 0 ? Math.max(1, quantise(input, INPUT)) : 0;
        int load = draw + (working ? WORK + quantise(throughput, SCALE - INPUT - WORK) : 0);
        int temperature = quantise(heat, SCALE);
        long valve = working && throughput > 0 ? Math.clamp(setting, 0, 300) : 0;
        long value = (valve << 12) | ((long) temperature << SHIFT) | load;
        long old = sent();
        boolean edge = (power(old) == 0) != (load == 0) || (power(old) > INPUT) != (load > INPUT);
        // Idle cooling needs only coarse corrections and a final zero. A chunk tag always has the current reading.
        boolean bulk = load > 0 ? old != value : Math.abs(temperature - warmth(old)) >= 4
            || (temperature == 0 && warmth(old) != 0);
        return due(now, value, edge, bulk);
    }
}
