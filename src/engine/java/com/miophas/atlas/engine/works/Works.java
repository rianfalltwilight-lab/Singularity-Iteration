// SPDX-License-Identifier: Apache-2.0
package com.miophas.atlas.engine.works;

import java.util.List;

/** Every building of ATLAS. */
public final class Works {
    public static final Helios HELIOS = new Helios();
    public static final Piston PISTON = new Piston(); public static final Combine COMBINE = new Combine(); public static final Garden GARDEN = new Garden(); public static final Pillar PILLAR = new Pillar(); public static final Prometheus PROMETHEUS = new Prometheus();
    public static final Daedalus DAEDALUS = new Daedalus();
    public static final List<Work> ALL = List.of(PISTON, COMBINE, GARDEN, PILLAR, PROMETHEUS, DAEDALUS, HELIOS);
    private Works() { }
    public static Work of(String id) { for (var w : ALL) if (w.id().equals(id)) return w; return null; }
}
