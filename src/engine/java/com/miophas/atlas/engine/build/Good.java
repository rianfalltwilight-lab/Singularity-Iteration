// SPDX-License-Identifier: Apache-2.0
package com.miophas.atlas.engine.build;

import com.miophas.atlas.engine.geom.Mat;

/** What buildings are made of: five goods, each made in one step from plates. One piece fills {@link #UNIT} small cubes, that is sixteen full blocks. */
public enum Good {
    PANEL, BEAM, CONCRETE, WIRE, PANE;
    public static final int UNIT = 128;
    public String id() { return name().toLowerCase(java.util.Locale.ROOT); }
    public static Good of(Mat m) {
        return switch (m) { case SHELL, DECK, AMBER, SIGNAL, LAMP, RUBBER -> PANEL; case FRAME, STEEL, HOT, LENS -> BEAM; case CONCRETE -> CONCRETE; case COPPER, CELL, GOLD -> WIRE; case GLASS, MIRROR -> PANE; };
    }
}
