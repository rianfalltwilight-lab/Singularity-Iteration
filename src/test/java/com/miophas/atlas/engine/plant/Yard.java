package com.miophas.atlas.engine.plant;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/** A place for plants in tests: an account with exact books, a demand from outside, tanks and a sky. */
public class Yard implements Site {
    public double stored, capacity, demand, feed; public long given, takenIn; public double delivered; public boolean more;
    public final Map<String, Double> tanks = new HashMap<>(), made = new HashMap<>(); public final Set<String> missing = new HashSet<>();
    public double generated, consumed, sent, received; public float[] sun = {0, 1, 0}; public double light = 1, ground = 1;
    public Yard(double stored, double capacity) { this.stored = stored; this.capacity = capacity; }
    /** What happens outside in one tick. */
    public void outside() { double in = Math.min(feed, capacity - stored); stored += in; received += in; delivered = Math.min(demand, stored); more = delivered < demand; stored -= delivered; sent += delivered; }
    @Override public long stored() { return (long) stored; }
    @Override public long capacity() { return (long) capacity; }
    @Override public long consume(long eu) { long p = (long) Math.min(eu, Math.floor(stored)); stored -= p; consumed += p; return p; }
    @Override public long generate(long eu) { long p = (long) Math.min(eu, Math.floor(capacity - stored)); stored += p; generated += p; return p; }
    @Override public long delivered() { return (long) delivered; }
    @Override public boolean wantsMore() { return more; }
    @Override public boolean zone(String id) { return !missing.contains(id); }
    @Override public double take(String s, double n) { double had = tanks.getOrDefault(s, 1e18), t = Math.min(had, n); tanks.put(s, had - t); return t; }
    @Override public double give(String s, double n) { made.merge(s, n, Double::sum); return n; }
    @Override public float[] sun() { return sun; }
    @Override public double daylight() { return light; }
    @Override public double ground() { return ground; }
}
