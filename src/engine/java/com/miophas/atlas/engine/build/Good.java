// SPDX-License-Identifier: Apache-2.0
package com.miophas.atlas.engine.build;

/** What buildings are made of: five goods, each made in one step from plates. One piece makes {@link #UNIT} eighths of a block, that is sixteen full blocks. */
public enum Good {
    PANEL, BEAM, CONCRETE, WIRE, PANE;
    public static final int UNIT = 128;
    public String id() { return name().toLowerCase(java.util.Locale.ROOT); }
}
