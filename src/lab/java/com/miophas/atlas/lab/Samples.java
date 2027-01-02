// SPDX-License-Identifier: Apache-2.0
package com.miophas.atlas.lab;

import static com.miophas.atlas.engine.geom.Kind.*;
import com.miophas.atlas.engine.geom.*;
import com.miophas.atlas.engine.plant.Plant;
import com.miophas.atlas.engine.works.*;
import java.util.function.Consumer;

/** Scenes for the eye: single modules, modules next to each other, walls. They are drawn with the same looks as every building. */
final class Samples {
    private record Scene(String id, Consumer<Pen> pen) implements Work { @Override public Drawing draw(int l) { return Drawing.builder().zone("all", pen).build(); } @Override public Plant plant(int l) { return null; } @Override public void pose(int l, View v, Pose p) { } }
    static Work of(String id) {
        return new Scene(id, switch (id) {
            case "single" -> p -> { int i = 0; for (var k : Kind.ALL) { p.set(k, k == MIRROR ? 1 : k.turn == Kind.Turn.SIDE ? 3 : 0, (i % 5) * 2, 0, (i / 5) * 2); i++; } };
            case "join" -> p -> { // one, two, 2 x 2, 3 x 3 of six modules
                int z = 0; for (var k : new Kind[]{HULL, FRAME, COIL, RADIATOR, DRIVE, WINDOW}) { int f = k.turn == Kind.Turn.SIDE ? 3 : 0; p.set(k, f, 0, 0, z); p.box(k, f, 2, 0, z, 3, 0, z); p.box(k, f, 5, 0, z, 6, 1, z); p.box(k, f, 8, 0, z, 10, 2, z); z -= 5; } };
            case "wall" -> p -> { p.box(HULL, 0, 0, 0, 15, 15, 0); p.box(HULL, 18, 0, 0, 25, 7, 0); p.box(HULL, 28, 0, 0, 31, 3, 0); p.box(HULL, 28, 6, 0, 33, 6, 0); p.set(HULL, 36, 0, 0); };
            case "steps" -> p -> { p.ring(HULL, Pen::round, 9.2, 11.4, 0, 6); p.ring(FRAME, Pen::round, 9.2, 11.4, 7, 7); p.ring(COIL, Pen::round, 8.2, 9.1, 3, 3); p.move(30, 0, 0, () -> { p.ring(HULL, Pen::eight, 9.2, 11.4, 0, 6); p.ring(FRAME, Pen::eight, 9.2, 11.4, 7, 7); }); };
            case "house" -> p -> { // everything at once: a small hall
                p.box(BASE, -1, 0, -1, 15, 0, 9); p.box(HULL, 0, 1, 0, 14, 6, 8).clear(1, 1, 1, 13, 6, 7); for (int x = 0; x <= 14; x += 7) for (int q = 0; q < 2; q++) p.box(FRAME, x, 1, q * 8, x, 7, q * 8); p.box(FRAME, 0, 7, 0, 14, 7, 0).box(FRAME, 0, 7, 8, 14, 7, 8).box(FRAME, 0, 7, 1, 0, 7, 7).box(FRAME, 14, 7, 1, 14, 7, 7).box(HULL, 1, 7, 1, 13, 7, 7); p.box(WINDOW, 2, 2, 8, 5, 4, 8).box(RADIATOR, 9, 2, 8, 12, 5, 8).box(LAMP, 1, 6, 8, 6, 6, 8); p.box(DRIVE, 5, 14, 2, 3, 14, 4, 5).set(CONTROL, 3, 7, 2, 8).set(POWER, 5, 14, 2, 7); p.box(COIL, 3, 8, 2, 11, 8, 2).box(COIL, 3, 8, 6, 11, 8, 6).box(COIL, 3, 8, 3, 3, 8, 5).box(COIL, 11, 8, 3, 11, 8, 5).box(EMITTER, 1, 6, 8, 3, 8, 8, 5); };
            default -> throw new IllegalArgumentException("No building and no scene is called " + id);
        });
    }
}
