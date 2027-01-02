// SPDX-License-Identifier: Apache-2.0
package com.miophas.atlas.engine.works;

import java.util.List;

/** Every building of ATLAS. */
public final class Works {
    public static final List<Work> ALL = List.of(new Piston(), new Array(), new Combine(), new Helios(), new Garden(), new Pillar(), new Prometheus(), new Daedalus(), new Hyperion(), new Vulcan(), new Hermes(), new Tethys(), new Argus(), new Volta(), new Achelous(), new Alpheus(), new Nereus());
    /** Single blocks that unfold: they stand in the works above by the hundred. */
    public static final List<Work> PARTS = List.of(new Mirror());
    private Works() { }
    public static Work of(String id) { for (var w : ALL) if (w.id().equals(id)) return w; return null; }
}
