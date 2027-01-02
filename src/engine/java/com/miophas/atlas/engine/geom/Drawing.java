// SPDX-License-Identifier: Apache-2.0
package com.miophas.atlas.engine.geom;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import org.joml.Matrix4f;

/**
 * A finished drawing: zones that are built and checked on their own, joints that move, and the places that mean something.
 * It is made once for each layout and shared. Nothing in it changes.
 */
public final class Drawing {
    /** One zone. {@code needs}: zones that must stand first. {@code optional}: the work runs without it. */
    public record Zone(String id, int index, List<String> needs, boolean optional, Mesh mesh, Cells cells) { }

    /** A part that moves. {@code rest}: where it is fixed on its parent. */
    public record Joint(String id, int index, int parent, int zone, Matrix4f rest, Mesh mesh) { }

    /** A place with a meaning: a port, a console, a lamp, the middle of the star. {@code dx dy dz}: where it looks. */
    public record Spot(String kind, String zone, float x, float y, float z, float dx, float dy, float dz) { }

    /** Many equal things that turn by one rule (the mirrors of a field): one mesh, and x, y, z for each. {@code tx ty tz}: what they look at. */
    public record Swarm(String id, int zone, Mesh mesh, float[] places, float tx, float ty, float tz) { public int size() { return places.length / 3; } }

    /** A space that must be free of ground. */
    public record Room(int x0, int y0, int z0, int x1, int y1, int z1) { }

    public final List<Zone> zones; public final List<Joint> joints; public final List<Spot> spots; public final List<Room> rooms; public final List<Swarm> swarms;
    private final Map<String, Integer> jointAt = new HashMap<>(), zoneAt = new HashMap<>();

    private Drawing(List<Zone> zones, List<Joint> joints, List<Spot> spots, List<Room> rooms, List<Swarm> swarms) {
        this.swarms = List.copyOf(swarms);
        this.zones = List.copyOf(zones); this.joints = List.copyOf(joints); this.spots = List.copyOf(spots); this.rooms = List.copyOf(rooms);
        for (var j : joints) jointAt.put(j.id, j.index);
        for (var z : zones) zoneAt.put(z.id, z.index);
    }
    public int joint(String id) { var at = jointAt.get(id); if (at == null) throw new IllegalArgumentException("No joint " + id); return at; }
    public int zone(String id) { var at = zoneAt.get(id); if (at == null) throw new IllegalArgumentException("No zone " + id); return at; }
    public List<Spot> spots(String kind) { return spots.stream().filter(s -> s.kind.equals(kind)).toList(); }
    public int cells() { int n = 0; for (var z : zones) n += z.cells.size(); return n; }
    public int triangles() { int n = 0; for (var z : zones) n += z.mesh.triangles(); for (var j : joints) n += j.mesh.triangles(); for (var s : swarms) n += s.mesh.triangles() * s.size(); return n; }

    public static Builder builder(int detail, boolean seen) { return new Builder(detail, seen); }

    /** Collects zones and joints. */
    public static final class Builder {
        private final int detail; private final boolean seen;
        private final Map<String, List<Draw.Piece>> pieces = new LinkedHashMap<>();
        private final Map<String, Draw> pens = new LinkedHashMap<>();
        private final Map<String, List<String>> needs = new HashMap<>(); private final Map<String, Boolean> optional = new HashMap<>();
        private final List<Joint> joints = new ArrayList<>(); private final Map<String, Integer> jointAt = new HashMap<>();
        private final List<Spot> spots = new ArrayList<>(); private final List<Room> rooms = new ArrayList<>(); private final List<Swarm> swarms = new ArrayList<>();
        private Builder(int detail, boolean seen) { this.detail = detail; this.seen = seen; }

        /** Draws in a zone; called again, it goes on with the same zone. */
        public Builder zone(String id, boolean optional, List<String> needs, Consumer<Draw> what) {
            var list = pieces.computeIfAbsent(id, k -> new ArrayList<>());
            this.optional.putIfAbsent(id, optional); this.needs.putIfAbsent(id, needs);
            what.accept(pens.computeIfAbsent(id, k -> new Draw(detail, seen, list)));
            return this;
        }
        public Builder zone(String id, Consumer<Draw> what) { return zone(id, false, List.of(), what); }

        /** A moving part, drawn around its own zero. {@code parent} null: fixed on the building. It belongs to {@code zone}. */
        public Builder joint(String id, String parent, String zone, Matrix4f rest, Consumer<Draw> what) {
            var draw = new Draw(detail, seen, new ArrayList<>());
            draw.solid(false); what.accept(draw);
            int at = joints.size();
            if (jointAt.put(id, at) != null) throw new IllegalArgumentException("Two joints " + id);
            int z = new ArrayList<>(pieces.keySet()).indexOf(zone);
            if (z < 0) throw new IllegalArgumentException("Joint " + id + " of an unknown zone " + zone);
            joints.add(new Joint(id, at, parent == null ? -1 : jointAt.get(parent), z, rest, draw.mesh));
            return this;
        }
        public Builder spot(String kind, String zone, float x, float y, float z, float dx, float dy, float dz) { spots.add(new Spot(kind, zone, x, y, z, dx, dy, dz)); return this; }
        public Builder swarm(String id, String zone, float[] places, float tx, float ty, float tz, Consumer<Draw> what) { var draw = new Draw(detail, seen, new ArrayList<>()); draw.solid(false); what.accept(draw); swarms.add(new Swarm(id, new ArrayList<>(pieces.keySet()).indexOf(zone), draw.mesh, places, tx, ty, tz)); return this; }
        public Builder room(int x0, int y0, int z0, int x1, int y1, int z1) { rooms.add(new Room(x0, y0, z0, x1, y1, z1)); return this; }

        public Drawing build() {
            var zones = new ArrayList<Zone>(); var taken = new HashMap<Long, Integer>();
            for (var id : pieces.keySet()) {
                var list = pieces.get(id); var from = pens.get(id).mesh;
                // what carries first, from the ground up, and around the building rather than back and forth
                list.sort(Comparator.comparing((Draw.Piece p) -> p.stage).thenComparingDouble(p -> Math.floor(p.low / 4)).thenComparingDouble(p -> Math.atan2(p.z, p.x)));
                var mesh = new Mesh(); int[] ends = new int[list.size()];
                for (int i = 0; i < ends.length; i++) { var p = list.get(i); mesh.append(from, p.first, p.count); ends[i] = mesh.indices; }
                var cells = Cells.of(list, ends, taken, zones.size());
                zones.add(new Zone(id, zones.size(), needs.get(id), optional.get(id), mesh, cells));
            }
            if (seen) { var shade = new Shade(zones); for (var z : zones) shade.lamps(z.mesh); Spot star = null; for (var p : spots) if (p.kind.equals("star")) star = p; for (var z : zones) shade.bake(z.mesh, star);
                var rest = new ArrayList<Matrix4f>(); for (var j : joints) { rest.add(j.parent < 0 ? j.rest : new Matrix4f(rest.get(j.parent)).mul(j.rest)); shade.warm(j.mesh, rest.getLast()); } }
            return new Drawing(zones, joints, spots, rooms, swarms);
        }
    }
}
