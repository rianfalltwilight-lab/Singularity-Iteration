// SPDX-License-Identifier: Apache-2.0
package com.miophas.atlas.world;

import com.miophas.atlas.Atlas;
import com.miophas.atlas.engine.build.Sheet;
import com.miophas.atlas.engine.geom.Drawing;
import com.miophas.atlas.engine.geom.Kind;
import com.miophas.atlas.engine.geom.LongMap;
import com.miophas.atlas.engine.works.Work;
import com.miophas.singularity_iteration.core.api.multiblock.mega.CellRule;
import com.miophas.singularity_iteration.core.api.multiblock.mega.MegaPlan;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.block.state.BlockState;

/** The drawings as the game needs them: a plan to check against, a sheet to build from, and where the core stands in the drawing. Made once for each layout. */
public final class Plans {
    /** {@code home}: the block of the drawing in which the core stands. {@code opens}, {@code powers}: places as seen from the core, in the order of the drawing. */
    public record Entry(Work work, int layout, Drawing drawing, MegaPlan plan, Sheet sheet, BlockPos home, int seen, List<BlockPos> opens, List<BlockPos> powers, BlockPos lo, BlockPos hi) { }
    private static final Map<String, Entry> ALL = new ConcurrentHashMap<>();
    private static final CellRule[] STRICT = new CellRule[Kind.ALL.length], FREE = new CellRule[Kind.ALL.length];
    private Plans() { }
    public static Entry of(Work w, int layout) { var key = w.id() + "/" + layout; var e = ALL.get(key); if (e == null) { e = make(w, layout); var other = ALL.putIfAbsent(key, e); if (other != null) e = other; } return e; }

    /** Kinds that only close or carry a building: a player may put any full block there instead. */
    static boolean shell(Kind k) { return k == Kind.HULL || k == Kind.BASE || k == Kind.WINDOW || k == Kind.LAMP || k == Kind.FRAME; }
    static boolean full(BlockState s) { return !s.isAir() && s.isCollisionShapeFullBlock(EmptyBlockGetter.INSTANCE, BlockPos.ZERO); }
    /** Whether a block of the plan is there, as the picture of a missing one asks. */
    public static boolean right(Kind k, BlockState s, boolean core) { return core || fits(k, false, s); }
    static boolean fits(Kind k, boolean strict, BlockState s) { return s.getBlock() instanceof ModuleBlock m ? m.kind == k || !strict && shell(k) : !strict && shell(k) && full(s); }
    private static synchronized CellRule rule(Kind k, boolean strict) { var all = strict ? STRICT : FREE; if (all[k.ordinal()] == null) all[k.ordinal()] = CellRule.of(s -> fits(k, strict, s), Atlas.module(k).defaultBlockState()); return all[k.ordinal()]; }

    private static Entry make(Work w, int l) {
        var d = w.draw(l); int[] home = null; int seen = -1; double best = 1e9;
        for (var z : d.zones) { var c = z.cells(); for (int i = 0; i < c.size(); i++) { double r = c.x[i] * c.x[i] + c.z[i] * c.z[i] + (c.y[i] == 0 ? 0 : 1e6); if (r < best && !d.opens.contains(LongMap.key(c.x[i], c.y[i], c.z[i]))) { best = r; home = new int[]{c.x[i], c.y[i], c.z[i]}; seen = c.kind[i] | c.form[i] << 8; } } }
        int hx = home[0], hy = home[1], hz = home[2]; int[] lo = {0, 0, 0}, hi = {0, 0, 0}; var opens = new ArrayList<BlockPos>(); var powers = new ArrayList<BlockPos>(); var b = MegaPlan.builder(Atlas.id(w.id() + "/" + l));
        for (var z : d.zones) { var c = z.cells(); b.zone(z.id(), q -> { q.needs(z.needs().toArray(new String[0])); if (z.optional()) q.optional();
            for (int i = 0; i < c.size(); i++) { int x = c.x[i] - hx, y = c.y[i] - hy, v = c.z[i] - hz; if (x == 0 && y == 0 && v == 0) continue; boolean open = d.opens.contains(LongMap.key(c.x[i], c.y[i], c.z[i])); q.cell(x, y, v, rule(c.kind(i), open)); if (open) opens.add(new BlockPos(x, y, v)); if (c.kind(i) == Kind.POWER) powers.add(new BlockPos(x, y, v));
                lo[0] = Math.min(lo[0], x); lo[1] = Math.min(lo[1], y); lo[2] = Math.min(lo[2], v); hi[0] = Math.max(hi[0], x); hi[1] = Math.max(hi[1], y); hi[2] = Math.max(hi[2], v); } }); }
        for (var r : d.rooms) { lo[0] = Math.min(lo[0], r.x0() - hx); lo[1] = Math.min(lo[1], r.y0() - hy); lo[2] = Math.min(lo[2], r.z0() - hz); hi[0] = Math.max(hi[0], r.x1() - hx); hi[1] = Math.max(hi[1], r.y1() - hy); hi[2] = Math.max(hi[2], r.z1() - hz); }
        return new Entry(w, l, d, b.build(), Sheet.of(d, z -> Specs.parts(w.id(), z), hx, hy, hz), new BlockPos(hx, hy, hz), seen, List.copyOf(opens), List.copyOf(powers), new BlockPos(lo[0], lo[1], lo[2]), new BlockPos(hi[0], hi[1], hi[2]));
    }
}
