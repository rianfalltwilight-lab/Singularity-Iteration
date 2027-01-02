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
    public record Zone(String id, int index, List<String> needs, boolean optional, Cells cells) { }

    /** A part that moves. {@code rest}: where it is fixed on its parent. */
    public record Joint(String id, int index, int parent, int zone, Matrix4f rest, Quads quads, List<Cubes.Solid> solids) { }

    /** A place with a meaning: a port, a console, a lamp, the middle of the star. {@code dx dy dz}: where it looks. */
    public record Spot(String kind, String zone, float x, float y, float z, float dx, float dy, float dz) { }

    /** Many equal things that turn by one rule (the mirrors of a field): one mesh, and x, y, z for each. {@code tx ty tz}: what they look at. */
    /** Many of the same: {@code quads} stand in the frame of {@code joint}, and that frame once at each place. {@code aimed}: turned about the joint {@code pivot} towards the point {@code t} and the sun. */
    public record Swarm(String id, int zone, Quads quads, float[] places, float tx, float ty, float tz, int joint, int pivot, boolean aimed) { public int size() { return places.length / 3; } }

    /** A space that must be free of ground, both ends included. What lies under y = 0 is dug out, so a shaft has a room of its own. */
    public record Room(int x0, int y0, int z0, int x1, int y1, int z1) { }

    public final List<Zone> zones; public final List<Joint> joints; public final List<Spot> spots; public final List<Room> rooms; public final List<Swarm> swarms;
    /** The blocks that make way when the building unfolds: they stay in the world, but the moving parts are drawn in their place. */
    public final java.util.Set<Long> opens;
    private final Map<String, Integer> jointAt = new HashMap<>(), zoneAt = new HashMap<>();

    private Drawing(List<Zone> zones, List<Joint> joints, List<Spot> spots, List<Room> rooms, List<Swarm> swarms, java.util.Set<Long> opens) {
        this.opens = java.util.Set.copyOf(opens);
        this.swarms = List.copyOf(swarms);
        this.zones = List.copyOf(zones); this.joints = List.copyOf(joints); this.spots = List.copyOf(spots); this.rooms = List.copyOf(rooms);
        for (var j : joints) jointAt.put(j.id, j.index);
        for (var z : zones) zoneAt.put(z.id, z.index);
    }
    public int joint(String id) { var at = jointAt.get(id); if (at == null) throw new IllegalArgumentException("No joint " + id); return at; }
    public int zone(String id) { var at = zoneAt.get(id); if (at == null) throw new IllegalArgumentException("No zone " + id); return at; }
    public List<Spot> spots(String kind) { return spots.stream().filter(s -> s.kind.equals(kind)).toList(); }
    public int cells() { int n = 0; for (var z : zones) n += z.cells.size(); return n; }
    /** The blocks as a grid; {@code closed}: with those that make way. */
    public Grid grid(boolean closed) { var all = new ArrayList<Cells>(); for (var z : zones) all.add(z.cells); var g = Cells.grid(all, i -> Integer.MAX_VALUE); return closed ? g : (x, y, z) -> opens.contains(LongMap.key(x, y, z)) ? Grid.THIN : g.at(x, y, z); }
    /** Faces of the moving parts. */
    public int moving() { int n = 0; for (var j : joints) n += j.quads.count; for (var s : swarms) n += s.quads.count * s.size(); return n; }

    public static Builder builder() { return new Builder(); }

    /** Collects zones and joints. */
    public static final class Builder {
        private final Map<String, Pen> pens = new LinkedHashMap<>(); private final Map<String, List<String>> needs = new HashMap<>(); private final Map<String, Boolean> optional = new HashMap<>();
        private final List<Joint> joints = new ArrayList<>(); private final Map<String, Integer> jointAt = new HashMap<>(); private final List<Spot> spots = new ArrayList<>(); private final List<Room> rooms = new ArrayList<>(); private final List<Swarm> swarms = new ArrayList<>(); private final java.util.Set<Long> opens = new java.util.HashSet<>();

        /** Draws in a zone; called again, it goes on with the same zone. */
        public Builder zone(String id, boolean optional, List<String> needs, Consumer<Pen> what) { this.optional.putIfAbsent(id, optional); this.needs.putIfAbsent(id, needs); what.accept(pens.computeIfAbsent(id, k -> new Pen())); return this; }
        public Builder zone(String id, Consumer<Pen> what) { return zone(id, false, List.of(), what); }
        private int zone(String id) { int z = new ArrayList<>(pens.keySet()).indexOf(id); if (z < 0) throw new IllegalArgumentException("Unknown zone " + id); return z; }
        /** A moving part, drawn around its own zero. {@code parent} null: fixed on the building. It belongs to {@code zone}. */
        public Builder joint(String id, String parent, String zone, Matrix4f rest, Consumer<Cubes> what) {
            var draw = new Cubes(); what.accept(draw); int at = joints.size(); if (jointAt.put(id, at) != null) throw new IllegalArgumentException("Two joints " + id);
            joints.add(new Joint(id, at, parent == null ? -1 : jointAt.get(parent), zone(zone), rest, draw.quads, List.copyOf(draw.solids))); return this;
        }
        /** These blocks make way when the building unfolds. */
        public Builder opens(int x0, int y0, int z0, int x1, int y1, int z1) { for (int y = y0; y <= y1; y++) for (int z = z0; z <= z1; z++) for (int x = x0; x <= x1; x++) opens.add(LongMap.key(x, y, z)); return this; }
        /** What has been drawn so far, for parts that are cut out of it. */
        public Grid sofar() { return (x, y, z) -> { for (var p : pens.values()) { var c = p.cells.get(LongMap.key(x, y, z)); if (c != null) return Grid.of(c.kind(), c.form()); } return Grid.AIR; }; }
        public Builder spot(String kind, String zone, double x, double y, double z, double dx, double dy, double dz) { spots.add(new Spot(kind, zone, (float) x, (float) y, (float) z, (float) dx, (float) dy, (float) dz)); return this; }
        public Builder swarm(String id, String zone, float[] places, float tx, float ty, float tz, String joint, String pivot, boolean aimed, Consumer<Cubes> what) { var draw = new Cubes(); what.accept(draw); swarms.add(new Swarm(id, zone(zone), draw.quads, places, tx, ty, tz, jointAt.get(joint), jointAt.get(pivot), aimed)); return this; }
        public Builder room(int x0, int y0, int z0, int x1, int y1, int z1) { rooms.add(new Room(x0, y0, z0, x1, y1, z1)); return this; }

        public Drawing build() {
            var zones = new ArrayList<Zone>(); var taken = new java.util.HashSet<Long>();
            for (var id : pens.keySet()) {
                // what carries first, from the ground up, and around the building rather than back and forth
                var list = pens.get(id).cells.entrySet().stream().filter(e -> taken.add(e.getKey())).map(Map.Entry::getValue)
                    .sorted(Comparator.comparing(Pen.Cell::stage).thenComparingInt(c -> Math.floorDiv(c.y(), 3)).thenComparingDouble(c -> Math.atan2(c.z(), c.x())).thenComparingInt(Pen.Cell::y).thenComparingInt(Pen.Cell::x).thenComparingInt(Pen.Cell::z)).toList();
                var c = new Cells(list.size()); for (int i = 0; i < c.x.length; i++) { var e = list.get(i); c.x[i] = e.x(); c.y[i] = e.y(); c.z[i] = e.z(); c.kind[i] = (byte) e.kind().ordinal(); c.form[i] = (byte) e.form(); }
                zones.add(new Zone(id, zones.size(), needs.get(id), optional.get(id), c));
            }
            return new Drawing(zones, joints, spots, rooms, swarms, opens);
        }
    }
}
