// SPDX-License-Identifier: Apache-2.0
package com.miophas.atlas.engine.works;

import java.util.List;

/** Every building of ATLAS. */
public final class Works {
    public static final Helios HELIOS = new Helios();
    public static final List<Work> ALL = List.of(HELIOS);
    private Works() { }
    public static Work of(String id) { for (var w : ALL) if (w.id().equals(id)) return w; return null; }
}
