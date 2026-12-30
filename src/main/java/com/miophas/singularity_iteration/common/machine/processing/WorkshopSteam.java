// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.machine.processing;

import net.minecraft.world.level.block.entity.BlockEntity;

/**
 * Steam that really moved, after the fuel and tank transactions. The turbine reports mB/t,
 * the reactor mB per 20-tick cycle. No GUI polling or second condenser lookup.
 */
public final class WorkshopSteam extends WorkshopSignal {
    static final byte TURBINE = 20, REACTOR = 21;
    private static final int BITS = 17, MASK = (1 << BITS) - 1;
    private static final long ACTIVE = 1L << (BITS * 2);
    private static final int RATED = 128;
    private final boolean reactor;
    private int stableTicks;
    private boolean unsettled;

    private WorkshopSteam(boolean reactor) {
        super(reactor ? "si_steam_cycle" : "si_exhaust", reactor ? REACTOR : TURBINE);
        this.reactor = reactor;
    }

    public static WorkshopSteam turbine() { return new WorkshopSteam(false); }
    public static WorkshopSteam reactor() { return new WorkshopSteam(true); }

    public boolean active() { return (sample() & ACTIVE) != 0; }
    public int flow() { return active() ? total(sample()) : 0; }
    public int condensed() { return reactor ? 0 : flow() - vented(); }
    public int vented() { return reactor ? 0 : Math.min(flow(), escape(sample())); }
    public double load() { return Math.min(1, flow() / (double) (reactor ? 20 * RATED : RATED)); }
    public double vent() { return flow() == 0 ? 0 : vented() / (double) flow(); }

    private static int total(long value) { return (int) value & MASK; }
    private static int escape(long value) { return (int) (value >>> BITS) & MASK; }

    public void observe(BlockEntity machine, boolean running, int produced, int vented) {
        if (machine.getLevel() != null && update(machine.getLevel().getGameTime(), running, produced, vented))
            publish(machine);
    }

    boolean update(long now, boolean running, int produced, int vented) {
        int amount = running ? Math.clamp(produced, 0, MASK) : 0;
        int lost = reactor ? 0 : Math.clamp(vented, 0, amount);
        long value = (running ? ACTIVE : 0) | ((long) lost << BITS) | amount;
        long old = sent();
        boolean edge = ((old ^ value) & ACTIVE) != 0 || (total(old) == 0) != (amount == 0)
            || (escape(old) == 0) != (lost == 0) || (total(old) == escape(old)) != (amount == lost);
        // At rated output the turbine alternates between 120 and 130 mB to settle whole fuel units.
        // Wait for smaller changes to settle, while preserving exact chunk snapshots for late listeners.
        if (sample() != value) {
            stableTicks = 0;
            unsettled = true;
        }
        stableTicks = Math.min(10, stableTicks + 1);
        // A late listener may have seen an intermediate flow even if we return to the last sent value.
        boolean bulk = (reactor && old != value) || (unsettled && stableTicks == 10)
            || Math.abs(amount - total(old)) > 10 || Math.abs(lost - escape(old)) > 10;
        if (!due(now, value, edge, bulk)) return false;
        unsettled = false;
        return true;
    }
}
