// SPDX-License-Identifier: Apache-2.0
package com.miophas.atlas.world;

import com.miophas.atlas.engine.plant.Feeders;
import com.miophas.atlas.engine.plant.SwitchPlant;
import com.miophas.singularity_iteration.core.api.MioIcifAPI;
import com.miophas.singularity_iteration.core.api.energy.facility.EnergyFacility;
import com.miophas.singularity_iteration.core.api.energy.facility.PortMode;
import com.miophas.singularity_iteration.core.api.energy.grid.LoadPriority;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.server.level.ServerLevel;

/**
 * The lines of a switchyard in the world: for each what the player has set, where its port stands, what went through it, and what the cable behind it can bear.
 *
 * <p>The voltage of a line that gives starts at the lowest, which nothing in the world is too weak for. Before a line is connected, and once a second from then on, its cable is looked at; if
 * the voltage is more than it bears, the breaker stays open. Machines are not looked at: the main mod tells only what the cables bear.
 */
public final class Bays implements Feeders {
    public static final int MOST = 12; /** EU a tick through one line. */ public static final long LINE = 268_435_456;
    private static final class Bay { boolean gives, off; int rank = 1, tier; double moved, bears = -1, unmet = -1; boolean hot; BlockPos at; }
    private final CoreEntity core; private final Bay[] all = new Bay[MOST]; private double free;
    Bays(CoreEntity c) { core = c; for (int i = 0; i < MOST; i++) { all[i] = new Bay(); all[i].gives = (i & 1) == 1; if ((i & 1) == 0) all[i].rank = 2; } }
    private SwitchPlant plant() { return (SwitchPlant) core.plant(); }

    @Override public boolean gives(int i) { return all[i].gives; } @Override public int rank(int i) { return all[i].rank; } @Override public boolean wanted(int i) { return !all[i].off; } @Override public boolean blocked(int i) { return all[i].gives && all[i].hot; } @Override public double moved(int i) { return all[i].moved; } @Override public double free() { return free; }

    /** Which line a port belongs to, by its place; -1: to none. */
    int line(BlockPos at) { for (int i = 0; i < plant().lines(); i++) if (at.equals(all[i].at)) return i; return -1; }
    /** The drawing has changed, or the building stands somewhere new. */
    void place() { var s = core.entry().drawing().spots("port"); for (int i = 0; i < MOST; i++) all[i].at = i < s.size() ? core.place((int) Math.floor(s.get(i).x()), (int) Math.floor(s.get(i).y()), (int) Math.floor(s.get(i).z())) : null; }

    /** Before the plant thinks: what its lines did and what hangs on them. */
    void tick(ServerLevel l, EnergyFacility f, int clock) {
        if (all[0].at == null) place(); free = Math.max(0, f.stored() - f.reserve()); if (clock % 4 == 0) { for (var b : all) b.moved = 0; for (var r : f.readPorts()) { int i = line(r.position()); if (i >= 0) all[i].moved = plant().gives(i) ? r.delivered() : r.received(); } }
        int i = clock % 20; if (i < plant().lines()) look(l, i);
    }
    private void look(ServerLevel l, int i) {
        var b = all[i]; b.bears = b.unmet = -1; var net = MioIcifAPI.instance().getEnergyNetAPI(); for (var d : Direction.values()) { var p = b.at.relative(d); if (!l.isLoaded(p) || l.getBlockState(p).getBlock() instanceof ModuleBlock || l.getBlockState(p).isAir()) continue; var r = net.readGrid(l, p).orElse(null); if (r == null) continue; double most = Double.isInfinite(r.packetLimit()) ? Double.MAX_VALUE : r.packetLimit(); b.bears = b.bears < 0 ? most : Math.min(b.bears, most); b.unmet = Math.max(0, b.unmet) + r.unmet(); }
        b.hot = b.bears >= 0 && CoreEntity.voltage(b.tier) > b.bears;
    }
    /** Sets the port of line {@code i} as its breaker and the player want it. A line that is to be turned round is closed until its arms have been open. */
    void set(PowerEntity p, int i) {
        var b = all[i]; boolean on = plant().gate(i) && plant().gives(i) == b.gives && !blocked(i); p.byHand(false); p.set(!on ? PortMode.CLOSED : b.gives ? PortMode.OUT : PortMode.IN, CoreEntity.voltage(b.tier), LINE, LINE);
        // on its own network, a line that fills the yard is a load like any other: important, plain, or one that takes what is left
        var w = b.gives ? LoadPriority.NORMAL : LoadPriority.values()[b.rank]; if (p.loadPriority() != w) p.setLoadPriority(w);
    }

    /** {@code what}: 0 turn round, 1 next rank, 2 voltage, 3 on or off; with the line and a value packed into one number. */
    void order(ServerLevel l, long n) {
        int i = (int) (n & 15), what = (int) (n >> 4 & 15), v = (int) (n >> 8); if (i >= plant().lines()) return; var b = all[i];
        switch (what) { case 0 -> b.gives = !b.gives; case 1 -> b.rank = (b.rank + 1) % 3; case 2 -> { b.tier = Math.clamp(v, 0, 13); if (b.at != null) look(l, i); } case 3 -> b.off = !b.off; default -> { } }
    }
    public static long order(int line, int what, int value) { return line | what << 4 | (long) value << 8; }

    void report(CompoundTag t) {
        var l = new ListTag(); for (int i = 0; i < plant().lines(); i++) { var b = all[i]; var q = new CompoundTag(); q.putBoolean("gives", b.gives); q.putBoolean("off", b.off); q.putInt("rank", b.rank); q.putInt("tier", b.tier); q.putInt("state", plant().state(i).ordinal()); q.putDouble("flow", plant().flow(i)); q.putDouble("bears", b.bears); q.putDouble("unmet", b.unmet); l.add(q); } t.put("lines", l);
    }
    CompoundTag save() { var t = new CompoundTag(); var l = new ListTag(); for (var b : all) { var q = new CompoundTag(); q.putBoolean("gives", b.gives); q.putBoolean("off", b.off); q.putInt("rank", b.rank); q.putInt("tier", b.tier); l.add(q); } t.put("all", l); return t; }
    void load(CompoundTag t) { var l = t.getList("all", CompoundTag.TAG_COMPOUND); for (int i = 0; i < Math.min(MOST, l.size()); i++) { var q = l.getCompound(i); var b = all[i]; b.gives = q.getBoolean("gives"); b.off = q.getBoolean("off"); b.rank = Math.clamp(q.getInt("rank"), 0, 2); b.tier = Math.clamp(q.getInt("tier"), 0, 13); } }
}
