// SPDX-License-Identifier: Apache-2.0
package com.miophas.atlas.engine.build;

import com.miophas.atlas.engine.geom.*;
import java.util.*;

/** What a job works through: cells in building order, in sections that follow one another. It comes from a drawing of ATLAS or from a building that a player has recorded. */
public final class Sheet {
    /** Cells {@code from .. to}. {@code parts}: whole machines that are set in when the section begins. */
    public record Section(String id, int from, int to, List<String> needs, boolean optional, Map<String, Integer> parts) { }
    public record Box(int x0, int y0, int z0, int x1, int y1, int z1) { public long size() { return (long) (x1 - x0) * (y1 - y0) * (z1 - z0); } }

    public final List<Section> sections; public final List<Box> rooms; public final short[] x, y, z; public final int[] what;
    /** The good of a cell as an index of {@link #goods}, and how much of it in small cubes. */
    public final byte[] good; public final short[] amount; public final List<String> goods; public final int unit;

    public Sheet(List<Section> sections, List<Box> rooms, short[] x, short[] y, short[] z, int[] what, byte[] good, short[] amount, List<String> goods, int unit) {
        this.sections = List.copyOf(sections); this.rooms = List.copyOf(rooms); this.x = x; this.y = y; this.z = z; this.what = what; this.good = good; this.amount = amount; this.goods = List.copyOf(goods); this.unit = unit;
    }
    public int size() { return x.length; }

    /** The form, the material: what a cell of a drawing is. */
    public static int what(int mask, int mat) { return mask & 255 | mat << 8; }

    /** {@code skip}: the block of the core itself, which is there already. */
    public static Sheet of(Drawing d, java.util.function.Function<String, Map<String, Integer>> parts, int skipX, int skipY, int skipZ) {
        int n = d.cells(); var x = new short[n]; var y = new short[n]; var z = new short[n]; var what = new int[n]; var good = new byte[n]; var amount = new short[n]; var sections = new ArrayList<Section>(); int at = 0;
        for (var zone : d.zones) { int from = at; var c = zone.cells();
            for (int i = 0; i < c.size(); i++) { if (c.x[i] == skipX && c.y[i] == skipY && c.z[i] == skipZ) continue; x[at] = (short) c.x[i]; y[at] = (short) c.y[i]; z[at] = (short) c.z[i]; what[at] = what(c.mask[i], c.mat[i]); good[at] = (byte) Good.of(Mat.values()[c.mat[i]]).ordinal(); amount[at++] = (short) Integer.bitCount(c.mask[i] & 255); }
            sections.add(new Section(zone.id(), from, at, zone.needs(), zone.optional(), parts.apply(zone.id()))); }
        var rooms = new ArrayList<Box>(); for (var r : d.rooms) rooms.add(new Box(r.x0(), r.y0(), r.z0(), r.x1(), r.y1(), r.z1()));
        return new Sheet(sections, rooms, Arrays.copyOf(x, at), Arrays.copyOf(y, at), Arrays.copyOf(z, at), Arrays.copyOf(what, at), Arrays.copyOf(good, at), Arrays.copyOf(amount, at), Arrays.stream(Good.values()).map(Good::id).toList(), Good.UNIT);
    }

    /** Everything that the chosen sections need, in pieces. */
    public Map<String, Long> bill(java.util.function.Predicate<String> chosen) {
        var small = new long[goods.size()]; var out = new LinkedHashMap<String, Long>();
        for (var s : sections) { if (s.optional && !chosen.test(s.id)) continue; for (int i = s.from; i < s.to; i++) small[good[i]] += amount[i]; s.parts.forEach((k, v) -> out.merge(k, (long) v, Long::sum)); }
        for (int i = 0; i < small.length; i++) if (small[i] > 0) out.merge(goods.get(i), (small[i] + unit - 1) / unit, Long::sum); return out;
    }
}
