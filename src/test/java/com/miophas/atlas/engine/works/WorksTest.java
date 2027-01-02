package com.miophas.atlas.engine.works;

import static org.junit.jupiter.api.Assertions.*;
import com.miophas.atlas.engine.geom.Drawing;
import java.util.*;
import org.junit.jupiter.api.Test;

/** What must be true of every building. */
class WorksTest {
    static final List<Work> ALL = Works.ALL;

    @Test void everyBuildingIsWhole() {
        var every = new ArrayList<Object[]>(); for (var w : ALL) for (int l = 0; l < w.layouts().size(); l++) every.add(new Object[]{w, l});
        every.parallelStream().forEach(e -> { var w = (Work) e[0]; int l = (int) e[1];
            long t = System.nanoTime(); var server = w.draw(l, 1, false); double ms = (System.nanoTime() - t) / 1e6; t = System.nanoTime(); var fine = w.draw(l, 2, true); double ms2 = (System.nanoTime() - t) / 1e6; var far = w.draw(l, 0, true); var mid = w.draw(l, 1, true);
            System.out.printf("%s/%s: %d blocks, %d / %d / %d triangles, %d joints, server %.0f ms, client %.0f ms%n", w.id(), w.layouts().get(l), server.cells(), far.triangles(), mid.triangles(), fine.triangles(), fine.joints.size(), ms, ms2);
            assertEquals(server.cells(), fine.cells(), "the same blocks on both sides");
            var seen = new HashSet<String>(); var ids = new HashSet<String>();
            for (var z : server.zones) { ids.add(z.id()); assertTrue(ids.containsAll(z.needs()), z.id() + " needs a zone that comes later");
                for (int i = 0; i < z.cells().size(); i++) assertTrue(seen.add(z.cells().x[i] + " " + z.cells().y[i] + " " + z.cells().z[i]), "one block in two zones"); }
            for (var z : fine.zones) { var m = z.mesh(); for (int i = 0; i < m.vertices * 3; i++) assertTrue(Float.isFinite(m.pos[i]) && Float.isFinite(m.nor[i])); int last = 0; for (int s : z.cells().shows) { assertTrue(s >= last); last = s; } }
            for (var s : server.spots) if (!s.kind().equals("star")) assertTrue(s.zone().isEmpty() || ids.contains(s.zone()));
            check(w, l, fine);
        });
    }
    /** Joints stay finite and rigid, over a whole run of the plant. */
    private static void check(Work w, int l, Drawing d) {
        var plant = w.plant(l); var y = new com.miophas.atlas.engine.plant.Yard(1e12, 2e12); plant.order(true); var v = new Work.View(plant.channels().size()); var p = new Pose(d);
        for (int t = 0; t < 2400; t++) { y.outside(); y.stored = 1e12; plant.step(y); plant.read(v.value); for (int i = 0; i < v.angle.length; i++) { assertTrue(Float.isFinite(v.value[i]), plant.channels().get(i).id()); v.angle[i] += v.value[i] * 0.05; } v.clock += 0.05;
            if (t % 20 == 0) { w.pose(l, v, p); p.solve(); for (int i = 0; i < d.joints.size(); i++) { float det = p.place(i).determinant3x3(); assertTrue(Math.abs(det) > 0.999 && Math.abs(det) < 1.001, d.joints.get(i).id() + " " + det); } } }
    }
}
