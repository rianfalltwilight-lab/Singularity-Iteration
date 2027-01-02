// SPDX-License-Identifier: Apache-2.0
package com.miophas.atlas.engine.plan;

import com.miophas.atlas.engine.plant.DamPlant;
import com.miophas.atlas.engine.plant.River;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * The dams of one world, also those that are not loaded now. A power house may stand far below its dam, where nobody sees both at once; so this book keeps
 * how much water each dam had and how much runs in, and goes on with these two numbers until the dam is back and takes them over.
 */
public final class Valley {
    /** Blocks along the ground that a tunnel may reach, and the least height that is worth one. */
    public static final int FAR = 384, LEAST = 4;
    /** Blocks from the foot of a dam up to the water when as good as nothing is left in the basin. */
    public static final double FLOOR = 4;

    public static final class Dam {
        public final long id; public final String owner; public final int x, y, z; /** What runs in now, and what runs in when it does not rain: this goes on while the dam is away. */ public double stream, calm, water; public long time; public boolean on; private DamPlant here;
        public Dam(long id, String owner, int x, int y, int z) { this.id = id; this.owner = owner; this.x = x; this.y = y; this.z = z; }
        public boolean loaded() { return here != null; } public double level() { return (here != null ? here.water() : water) / DamPlant.HOLDS; }
        /** How high its water stands in the world. */
        public double surface() { return y + FLOOR + DamPlant.DEEP * level(); }
        /** What has run in since the last look. */
        private void catchUp(long now) { if (here == null && on && now > time) water = Math.min(DamPlant.HOLDS, water + calm * (now - time) / 20.0); time = now; }
        double draw(double n, long now) { if (here != null) return here.draw(n); catchUp(now); if (!on || !(n > 0)) return 0; double got = Math.min(n, water); water -= got; return got; }
    }
    public final Map<Long, Dam> dams = new LinkedHashMap<>();

    /** A dam that is loaded says how it stands, after each of its ticks. When it comes back it takes over what has happened in the meantime. True: this dam is new here. */
    public boolean tell(long id, String owner, int x, int y, int z, DamPlant plant, double calm, long now) {
        var d = dams.get(id); boolean fresh = d == null || !d.owner.equals(owner) || d.x != x || d.y != y || d.z != z; if (fresh) { d = new Dam(id, owner, x, y, z); dams.put(id, d); }
        else if (d.here != plant && d.on) { d.catchUp(now); plant.fill(d.water); }
        d.here = plant; d.water = plant.water(); d.stream = plant.stream(); d.calm = calm; d.on = plant.open(); d.time = now; return fresh;
    }
    /** The dam is not loaded any more, or only a part of it is. */
    public void away(long id) { var d = dams.get(id); if (d != null) { d.here = null; d.stream = d.calm; } }
    /** It was taken down. */
    public boolean gone(long id) { return dams.remove(id) != null; }

    /** The dam for a power house with its wheels here: the one to which its tunnel already goes, or else the nearest that stands higher. */
    public Dam find(String owner, int x, double wheels, int z, long from) { var old = dams.get(from); if (old != null && fits(old, owner, x, wheels, z)) return old; Dam best = null; double near = Double.MAX_VALUE; for (var d : dams.values()) { if (!fits(d, owner, x, wheels, z)) continue; double q = Math.sqrt((double) (d.x - x) * (d.x - x) + (double) (d.z - z) * (d.z - z)); if (q < near) { near = q; best = d; } } return best; }
    private static boolean fits(Dam d, String owner, int x, double wheels, int z) { double a = d.x - x, b = d.z - z; return d.owner.equals(owner) && a * a + b * b <= (double) FAR * FAR && d.y + FLOOR + DamPlant.DEEP - wheels >= LEAST; }

    /** One dam as one power house sees it. {@code now} has to be set in each tick. */
    public static final class Reach implements River {
        public final Dam dam; private final double wheels, way; public long now;
        public Reach(Dam d, int x, double wheels, int z) { dam = d; this.wheels = wheels; double a = d.x - x, b = d.z - z, c = d.y + FLOOR - wheels; way = Math.sqrt(a * a + b * b + c * c); }
        @Override public long id() { return dam.id; } @Override public double height() { return Math.max(0, dam.surface() - wheels); } @Override public double way() { return way; } @Override public double draw(double water) { return dam.draw(water, now); }
    }
}
