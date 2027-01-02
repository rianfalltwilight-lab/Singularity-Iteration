package com.miophas.atlas.engine.plant;

import static org.junit.jupiter.api.Assertions.*;
import com.miophas.atlas.engine.plant.StarPlant.Phase;
import java.util.*;
import org.junit.jupiter.api.Test;

class StarPlantTest {
    private static int until(StarPlant s, Yard y, Phase p, int most) { int t = 0; for (; t < most && s.state() != p; t++) { y.outside(); s.step(y); } assertEquals(p, s.state(), "after " + t + " ticks, x " + s.temperature() + " gas " + s.gas() + " charge " + s.charge()); return t; }

    @Test void theFirstIgnition() {
        var y = new Yard(1e10, 1e12); y.feed = 4.1e7; var s = new StarPlant(); s.order(true); var log = new StringBuilder(); Phase last = null; int t = 0;
        for (; t < 6000 && s.state() != Phase.RUN; t++) { y.outside(); s.step(y); if (s.state() != last) { last = s.state(); log.append(String.format("%s %.1fs  ", last, t / 20.0)); } }
        System.out.println("first start: " + log); assertEquals(Phase.RUN, s.state());
        y.feed = 0; y.demand = 2e9; for (int i = 0; i < 2400; i++) { y.outside(); s.step(y); }
        System.out.printf("full load: %.0f EU/t, x %.3f gas %.3f radius %.3f basin %.3f%n", s.output(), s.temperature(), s.gas(), s.radius(), s.basin());
        assertEquals(9.8e8, s.output(), 2e7); assertEquals(1, s.temperature(), 0.06); assertEquals(1, s.radius(), 0.06);
    }

    /** What goes in comes out or is still there: over starts, loads, stops, trips, missing halls and blackouts. */
    @Test void energyIsNeverMadeFromNothing() {
        for (int seed = 0; seed < 12; seed++) {
            var r = new Random(seed); var y = new Yard(4e10, 2e11); var s = new StarPlant(); s.order(true); double gasHeat = 0;
            for (int t = 0; t < 12_000; t++) {
                if (r.nextInt(700) == 0) s.order(r.nextInt(3) > 0); if (r.nextInt(4000) == 0) s.trip(); if (r.nextInt(300) == 0) { y.demand = r.nextDouble() * 1.4e9; y.feed = r.nextInt(3) == 0 ? 6e7 : 0; }
                if (r.nextInt(900) == 0) { if (!y.missing.remove("hall/1")) y.missing.add("hall/1"); } if (r.nextInt(5000) == 0) { if (!y.missing.remove("core")) y.missing.add("core"); }
                y.outside(); double before = s.stored(); s.step(y); double[] q = s.sums();
                assertTrue(Double.isFinite(s.stored()) && s.radius() >= 0 && s.radius() <= 1.22 && s.gas() >= 0 && s.temperature() < 3, "tick " + t);
            }
            double[] q = s.sums(); double in = q[0] + q[4], out = q[1] + q[2] + q[3];
            assertEquals(in, out + s.stored(), 1e-6 * in + 10, "seed " + seed + " in " + in + " out " + out + " left " + s.stored());
            assertEquals(q[1], y.generated, 1e-6 * q[1] + 1);
        }
    }

    @Test void itFollowsTheLoad() {
        var y = new Yard(5e10, 4e11); var s = new StarPlant(); y.feed = 6e7; s.order(true); until(s, y, Phase.RUN, 6000); y.feed = 0;
        double low = 0, high = 0;
        for (double d : new double[]{2e8, 8e8, 1e8, 9e8}) { y.demand = d; int brown = 0; for (int t = 0; t < 2400; t++) { y.outside(); if (y.more) brown++; s.step(y); } assertEquals(0, brown, "the lights went out at " + d); if (d == 1e8) low = s.gas(); if (d == 9e8) high = s.gas(); }
        assertTrue(high > low * 1.5, low + " " + high);
    }

    @Test void itGoesOutSafely() {
        var y = new Yard(5e10, 1e12); var s = new StarPlant(); y.feed = 6e7; s.order(true); until(s, y, Phase.RUN, 6000); s.trip(); assertEquals(Phase.DUMP, s.state()); double most = 0;
        for (int t = 0; t < 400; t++) { y.outside(); s.step(y); most = Math.max(most, s.basin()); } assertTrue(s.radius() < 0.02, "gone after 20 s"); assertTrue(most < 1, "the basin takes it: " + most);
        // no power, no water, a broken arm: it stops, and can be started again
        s.order(true); until(s, y, Phase.RUN, 6000); y.tanks.put("water", 0.0); until(s, y, Phase.COOL, 4000); y.tanks.put("water", 1e18); s.order(true); until(s, y, Phase.RUN, 6000);
        y.missing.add("arms"); until(s, y, Phase.REST, 3000); y.missing.clear(); until(s, y, Phase.RUN, 6000);
    }

    @Test void savedAndLoadedItGoesOn() {
        var y = new Yard(5e10, 1e12); var s = new StarPlant(); y.feed = 6e7; s.order(true); var r = new Random(3);
        for (int t = 0; t < 6000; t++) { y.outside(); s.step(y); if (r.nextInt(60) == 0) { var m = new HashMap<String, Double>(); double e = s.stored(); s.save(m); s = new StarPlant(); s.load(m); assertEquals(e, s.stored(), 1e-6 * e + 1); } }
        assertEquals(Phase.RUN, s.state());
    }
}
