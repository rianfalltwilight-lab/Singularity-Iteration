// SPDX-License-Identifier: Apache-2.0
package com.miophas.atlas.world;

import com.miophas.atlas.engine.plan.Valley;
import com.miophas.atlas.engine.plant.DamPlant;
import com.miophas.atlas.engine.plant.HydroPlant;
import com.miophas.atlas.engine.plant.River;
import com.miophas.atlas.engine.plant.SeaPlant;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.templates.FluidTank;

/** What the three works of water have to do with the country: the brooks that fill a dam, the dam above a power house, and the sea around a platform. */
final class Waters {
    /** What comes out of the sea, both things of the main mod. */
    static final String LITHIUM = "mio_icif:resource/item_lithium_dust_small"; private static final ResourceLocation HEAVY = ResourceLocation.fromNamespaceAndPath("mio_icif", "unstable_hotwater");
    /** Blocks from the core up to the jets of a power house. */
    private static final double JETS = 6;
    private static final double PEAK = Math.cbrt(3 * Math.PI / 4);

    private final CoreEntity core; private final String work; private int clock; private double flow = -1, rain, sea = -1, due; private boolean ocean; private Valley.Reach reach; private int found = -1, layout = -1; private List<BlockPos> cells = List.of();
    /** Nothing can be put into it from outside. */
    final FluidTank heavy = new FluidTank(CoreEntity.TANK, s -> false) { @Override protected void onContentsChanged() { core.setChanged(); } };
    Waters(CoreEntity c) { core = c; work = c.work.id(); }

    boolean dam() { return work.equals("achelous"); } boolean house() { return work.equals("alpheus"); } boolean platform() { return work.equals("nereus"); }
    private BlockPos at() { return core.getBlockPos(); } private String owner() { return String.valueOf(core.owner().getId()); }

    // ---- what the plant asks
    /** Cubic metres a second. What lies higher than the dam sends its water here; lakes and brooks around it give more, and so does rain. */
    double stream(ServerLevel l) { if (flow < 0 || clock % 200 == 1) { double n = Terrain.stream(l, at().above(17)); if (!Double.isNaN(n)) flow = n; else if (flow < 0) flow = Terrain.BROOK; rain = Terrain.wet(l, at().above(17)); } return flow + rain; }
    River river(ServerLevel l) {
        if (reach == null || clock != found && clock % 40 == 1) { found = clock; var all = Dams.of(l); if (reach != null) all.look(l, reach.dam); long from = core.plant() instanceof HydroPlant p ? p.from() : 0; double y = at().getY() + JETS; var d = all.valley.find(owner(), at().getX(), y, at().getZ(), from); if (d == null) reach = null; else if (reach == null || reach.dam != d) reach = new Valley.Reach(d, at().getX(), y, at().getZ()); }
        if (reach != null) { reach.now = l.getGameTime(); if (!reach.dam.loaded() && clock % 40 == 1) Dams.of(l).setDirty(); } return reach;
    }
    /** The tide of the main mod, so that all machines at one coast feel the same one: two floods and two ebbs a day, strongest at full and new moon. */
    double tide(ServerLevel l) { sea(l); return ocean ? PEAK * Math.sin(2 * Math.PI * Math.floorMod(l.getDayTime(), 12_000L) / 12_000) * Math.cbrt(1 + 0.3 * Math.cos(l.getMoonPhase() * Math.PI / 2)) : 0; }
    double waves(ServerLevel l) { sea(l); return ocean ? 0.3 + 0.4 * l.getRainLevel(1) + 0.3 * l.getThunderLevel(1) : 0.1; }
    double sea(ServerLevel l) { if (sea < 0 || layout != core.layout() || clock % 200 == 1) { if (layout != core.layout()) { layout = core.layout(); cells = cells(); } double n = Terrain.sea(l, at(), core.turn(), cells); if (!Double.isNaN(n)) sea = n; else if (sea < 0) return 0; ocean = Terrain.ocean(l, at()); } return sea; }
    /** Places between the parts of the platform that have to be water. */
    private List<BlockPos> cells() {
        var e = core.entry(); var h = e.home(); var s = e.sheet(); var full = new HashSet<BlockPos>(); for (int i = 0; i < s.x.length; i++) if (s.y[i] < h.getY()) full.add(new BlockPos(s.x[i] - h.getX(), s.y[i] - h.getY(), s.z[i] - h.getZ())); var out = new ArrayList<BlockPos>();
        for (int y = -2; y >= -10; y -= 4) for (int x = e.lo().getX(); x <= e.hi().getX(); x += 4) for (int z = e.lo().getZ(); z <= e.hi().getZ(); z += 4) { var p = new BlockPos(x, y, z); if (!full.contains(p)) out.add(p); } return out;
    }
    /** What the sea has given. Lithium goes into the store, heavy water into its tank. Less than 0: there is no place for it now. */
    double give(String what, double n) {
        if (what.equals("lithium")) return core.store.add(LITHIUM, (long) n); if (!what.equals("heavy")) return 0; var f = fluid(); if (f == Fluids.EMPTY || heavy.getSpace() <= 0) return -1; due += n; int whole = (int) Math.min(due, heavy.getSpace());
        if (whole > 0) { heavy.setFluid(new FluidStack(f, heavy.getFluidAmount() + whole)); due -= whole; core.setChanged(); } double over = Math.max(0, due - 1); due -= over; return n - over;
    }
    private static Fluid fluid() { return BuiltInRegistries.FLUID.get(HEAVY); }

    // ---- the life of the core
    void tick() { clock++; }
    /** After the tick of a dam: the book of this world learns how it stands. */
    void after(ServerLevel l) { if (!dam() || !(core.plant() instanceof DamPlant p)) return; long id = Dams.id(at()); var all = Dams.of(l); if (!core.whole() && !all.valley.dams.containsKey(id)) return; if (all.valley.tell(id, owner(), at().getX(), at().getY(), at().getZ(), p, Math.max(0, flow), l.getGameTime()) || clock % 40 == 0) all.setDirty(); }
    /** A part of it is not loaded, or the core itself is about to go. */
    void away(ServerLevel l) { if (dam()) Dams.of(l).valley.away(Dams.id(at())); }
    void gone(ServerLevel l) { if (dam()) { var all = Dams.of(l); if (all.valley.gone(Dams.id(at()))) all.setDirty(); } }
    /** Whether a place from which a module is taken fills with water again. */
    boolean wet(BlockPos p) { return platform() && sea > 0.3 && p.getY() < at().getY(); }

    /** The tunnel of a power house for those who can see through rock; null: there is none. */
    CoreEntity.Tunnel tunnel() { if (reach == null || !(core.plant() instanceof HydroPlant p) || p.from() != reach.dam.id) return null; var d = reach.dam; return new CoreEntity.Tunnel(new BlockPos(d.x, d.y + (int) Valley.FLOOR, d.z), at().above((int) JETS), p.way() > 0 ? Math.min(1, p.bored() / p.way()) : 0, Math.min(1, p.used() / (HydroPlant.EACH * p.wheels()))); }
    void report(ServerLevel l, CompoundTag t) {
        if (core.plant() instanceof DamPlant p) { t.putDouble("pond", p.water()); t.putDouble("stream", stream(l)); t.putDouble("drain", p.drain()); t.putDouble("spill", p.spill()); }
        if (core.plant() instanceof HydroPlant p) { var r = river(l); t.putBoolean("dam", r != null); if (reach != null) { var d = reach.dam; t.putDouble("height", reach.height()); t.putDouble("way", reach.way()); t.putDouble("bored", p.from() == d.id ? p.bored() : 0); t.putDouble("water", p.used()); t.putDouble("pond", d.level()); t.putDouble("stream", d.stream); t.putIntArray("dam_at", new int[]{d.x, d.y, d.z}); } }
        if (core.plant() instanceof SeaPlant) { double v = tide(l), m = PEAK * Math.cbrt(1.3); t.putDouble("sea", Math.max(0, sea)); t.putBoolean("ocean", ocean); t.putDouble("tide", v / m); t.putInt("tank", heavy.getFluidAmount()); t.putString("liquid", fluid() == Fluids.EMPTY ? "" : fluid().getFluidType().getDescriptionId()); }
    }
    CompoundTag save() { var t = new CompoundTag(); t.putInt("heavy", heavy.getFluidAmount()); t.putDouble("due", due); t.putDouble("flow", flow); t.putDouble("sea", sea); return t; }
    void load(CompoundTag t) { int n = Math.clamp(t.getInt("heavy"), 0, heavy.getCapacity()); var f = fluid(); heavy.setFluid(n > 0 && f != Fluids.EMPTY ? new FluidStack(f, n) : FluidStack.EMPTY); due = Math.clamp(t.getDouble("due"), 0, 1); flow = t.contains("flow") ? t.getDouble("flow") : -1; sea = t.contains("sea") ? t.getDouble("sea") : -1; }
}
