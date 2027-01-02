package com.miophas.singularity_iteration.core.runtime.energy.facility;

import com.miophas.singularity_iteration.core.runtime.energy.engine.EnergyAmount;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/** ATLAS audit of chapter 16: written from the brief, not from the tests of the mod. Runs against any core jar. */
public final class LedgerAudit {
    static final class Cell implements AccountLedger.Store {
        EnergyAmount held = EnergyAmount.ZERO; long room;
        @Override public EnergyAmount held() { return held; }
        @Override public void lend(long amount, long capacity, long in, long out) { held = EnergyAmount.of(amount); room = capacity; }
        long take(long eu) { long t = Math.min(eu, held.whole()); held = held.subtract(EnergyAmount.of(t)); return t; }
        long put(long eu) { long t = Math.min(eu, held.roomBelow(room).whole()); held = held.add(EnergyAmount.of(t)); return t; }
    }
    static void turn(AccountLedger a) { a.close(); a.nextTick(); a.open(); }
    static void say(String name, boolean ok, String detail) { System.out.printf("%-58s %s  %s%n", name, ok ? "ok    " : "BROKEN", detail); }

    public static void main(String[] args) {
        leaves(); overflow(); random(true); random(false);
    }
    static void leaves() {
        var a = new AccountLedger(EnergyAmount.of(1_000), 1_000); var c = new Cell(); var p = new AccountLedger.Port(c); p.limits(500, 0); a.add(p);
        turn(a); long out = c.take(200); a.remove(p); turn(a);
        say("1 a port leaves inside the tick", a.gaveLastTick().whole() == out, "moved " + out + ", booked " + a.gaveLastTick().whole() + ", balance " + a.exactBalance().whole());
    }
    static void overflow() {
        var a = new AccountLedger(EnergyAmount.ZERO, Long.MAX_VALUE); String fault = "none"; long before = 0, after = 0;
        a.nextTick(); a.open();
        try { a.generate(Long.MAX_VALUE - 1, false); a.consume(Long.MAX_VALUE - 1, false); before = a.exactBalance().whole(); a.generate(Long.MAX_VALUE - 1, false); after = a.exactBalance().whole(); }
        catch (ArithmeticException e) { fault = e.toString(); after = a.exactBalance().whole(); }
        say("2 generation statistics beyond a long", fault.equals("none"), "fault " + fault + ", balance " + before + " -> " + after);
    }
    /** Ports come and go in the middle of ticks; what the ports saw, what was booked and the balance must agree. */
    static void random(boolean oneWay) {
        int wrongNet = 0;
        int wrongBook = 0, wrongBalance = 0, ticks = 0;
        for (int seed = 0; seed < 300; seed++) {
            var r = new Random(seed); long cap = 1L << (10 + r.nextInt(40)), start = r.nextLong(cap);
            var a = new AccountLedger(EnergyAmount.of(start), cap); var ports = new ArrayList<AccountLedger.Port>(); var cells = new ArrayList<Cell>(); var in = new ArrayList<Boolean>();
            for (int i = 0; i < 1 + r.nextInt(12); i++) { var c = new Cell(); var p = new AccountLedger.Port(c); p.limits(1 + r.nextLong(cap), r.nextLong(cap)); a.add(p); ports.add(p); cells.add(c); in.add(true); }
            long expect = start;
            for (int t = 0; t < 80; t++, ticks++) {
                turn(a); long gave = 0, took = 0;
                for (int k = 0; k < 20; k++) {
                    int i = r.nextInt(ports.size());
                    switch (r.nextInt(8)) {
                        case 0 -> { if (in.get(i)) { a.remove(ports.get(i)); in.set(i, false); } }
                        case 1 -> { if (!in.get(i)) { a.add(ports.get(i)); in.set(i, true); } }
                        case 2 -> expect += a.generate(r.nextLong(cap), false);
                        case 3 -> expect -= a.consume(r.nextLong(cap), false);
                        case 4, 5 -> { if (oneWay && i % 2 == 0) break; long x = cells.get(i).take(r.nextLong(cap)); gave += x; expect -= x; }
                        default -> { if (oneWay && i % 2 == 1) break; long x = cells.get(i).put(r.nextLong(cap)); took += x; expect += x; }
                    }
                }
                if (a.exactBalance().whole() != expect) { wrongBalance++; expect = a.exactBalance().whole(); }
                turn(a);
                if (a.gaveLastTick().subtract(a.tookLastTick().min(a.gaveLastTick())).whole() - a.tookLastTick().subtract(a.gaveLastTick().min(a.tookLastTick())).whole() != gave - took) wrongNet++;
                if (a.gaveLastTick().whole() != gave || a.tookLastTick().whole() != took) wrongBook++;
            }
        }
        String way = oneWay ? "one-way" : "two-way";
        say("3 random " + way + " ports: balance", wrongBalance == 0, wrongBalance + " of " + ticks + " ticks wrong");
        say("3 random " + way + " ports: net flow", wrongNet == 0, wrongNet + " of " + ticks + " ticks wrong");
        say("3 random " + way + " ports: gave and took", wrongBook == 0, wrongBook + " of " + ticks + " ticks wrong");
    }
}
