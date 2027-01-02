// SPDX-License-Identifier: Apache-2.0
package com.miophas.atlas.engine.geom;

/** The materials of ATLAS. The number goes into the vertex; the look is worked out by the shader (shaders/include/surface.glsl), so there are no large textures. */
public enum Mat {
    /** Rolled silver sheet in large panels: what closes a building. */ SHELL,
    /** Graphite steel: what carries. */ FRAME,
    /** Machined steel: what runs in bearings. */ STEEL,
    /** Cast foundation. */ CONCRETE,
    /** Chequer plate and grating: where people walk. */ DECK,
    /** Conductors. */ COPPER,
    /** Dark window glass. */ GLASS,
    /** Lamps; bright as the lighting of the zone. */ LAMP,
    /** The one accent: ends of moving parts, and nothing else. */ AMBER,
    /** Mirrors. */ MIRROR,
    /** Photovoltaic cells. */ CELL,
    /** Glows with its temperature. */ HOT,
    /** Status lamp of a machine. */ SIGNAL,
    /** Seals, hoses, belts. */ RUBBER,
    /** Lens of a coherent emitter. */ LENS,
    /** Gold-coated tungsten: what looks at the star. */ GOLD;
}
