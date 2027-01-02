// SPDX-License-Identifier: Apache-2.0
package com.miophas.atlas.world;

import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import org.jetbrains.annotations.Nullable;

/** The buildings and the energy ports that are loaded now, for each world. Only the server thread asks. */
public final class Cores {
    private static final class Here { final Set<CoreEntity> cores = new LinkedHashSet<>(); final Set<PowerEntity> ports = new LinkedHashSet<>(); }
    private static final Map<ServerLevel, Here> ALL = new WeakHashMap<>();
    private Cores() { }
    public static void begin() { Freights.begin(net.neoforged.neoforge.common.NeoForge.EVENT_BUS); }
    private static Here here(ServerLevel l) { return ALL.computeIfAbsent(l, k -> new Here()); }
    static void add(ServerLevel l, CoreEntity c) { here(l).cores.add(c); } static void remove(ServerLevel l, CoreEntity c) { here(l).cores.remove(c); }
    static void add(ServerLevel l, PowerEntity p) { here(l).ports.add(p); } static void remove(ServerLevel l, PowerEntity p) { here(l).ports.remove(p); }
    static Set<PowerEntity> ports(ServerLevel l) { return here(l).ports; }
    /** The building to which this block belongs, or that stands right beside it. */
    public static @Nullable CoreEntity at(ServerLevel l, BlockPos p) { CoreEntity near = null; for (var c : here(l).cores) { if (c.covers(p)) return c; if (c.getBlockPos().distManhattan(p) == 1) near = c; } return near; }
}
