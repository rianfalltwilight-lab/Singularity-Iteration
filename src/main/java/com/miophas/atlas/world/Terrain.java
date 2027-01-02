// SPDX-License-Identifier: Apache-2.0
package com.miophas.atlas.world;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.levelgen.Heightmap;

/** What the country around a building is good for. Only chunks that are loaded are looked at; nothing is loaded for it. */
final class Terrain {
    private Terrain() { }
    /** How hot the rock is: 0.8 for plain ground and up to 2 with much lava at the bottom of the world under it. A world of fire has 2.5, a world without a sky and without fire 0.3. NaN when too little of it is loaded. */
    static double rock(ServerLevel l, BlockPos p) {
        if (l.dimensionType().ultraWarm()) return 2.5; if (!l.dimensionType().hasSkyLight()) return 0.3; int seen = 0, lava = 0, low = l.getMinBuildHeight(); var at = new BlockPos.MutableBlockPos();
        for (int x = -32; x <= 32; x += 8) for (int z = -32; z <= 32; z += 8) { at.set(p.getX() + x, low, p.getZ() + z); if (!l.isLoaded(at)) continue; for (int y = 2; y < 18; y += 3) { seen++; at.setY(low + y); if (l.getFluidState(at).is(FluidTags.LAVA)) lava++; } } return seen < 240 ? Double.NaN : 0.8 + Math.min(1.2, 10.0 * lava / seen);
    }
    /** EU a tick of water that comes to a basin with its rim at {@code rim} by itself: rain on it, and brooks from all ground that is higher. */
    static double brook(ServerLevel l, BlockPos rim) { int higher = 0; for (int i = 0; i < 24; i++) { double a = Math.PI * i / 12; int r = i % 2 == 0 ? 40 : 64, x = rim.getX() + (int) (r * Math.cos(a)), z = rim.getZ() + (int) (r * Math.sin(a)); if (l.isLoaded(new BlockPos(x, rim.getY(), z)) && l.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z) > rim.getY() + 2) higher++; } return 12_288.0 * higher / 24; }
    static double rain(ServerLevel l, BlockPos rim) { return l.isRainingAt(rim.above()) ? 8_192 * l.getRainLevel(1) : 0; }
    /** Cubic metres a second that run into a basin anywhere under an open sky. */
    static final double BROOK = 4;
    /** What the country sends into a basin with its rim at {@code rim}, in cubic metres a second: a brook everywhere, up to 14 more from ground that is higher, and up to 8 more from lakes and rivers around it. NaN when too little of it is loaded. */
    static double stream(ServerLevel l, BlockPos rim) {
        if (l.dimensionType().ultraWarm()) return 0; if (!l.dimensionType().hasSkyLight()) return BROOK / 2; int seen = 0, higher = 0, wet = 0;
        for (int i = 0; i < 48; i++) { double a = Math.PI * i / 24; int r = 56 + i % 3 * 20, x = rim.getX() + (int) (r * Math.cos(a)), z = rim.getZ() + (int) (r * Math.sin(a)); var at = new BlockPos(x, rim.getY(), z); if (!l.isLoaded(at)) continue; seen++; int y = l.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z); if (y > rim.getY() + 2) higher++; if (l.getFluidState(at.atY(y - 1)).is(FluidTags.WATER)) wet++; }
        return seen < 24 ? Double.NaN : BROOK + 14.0 * higher / seen + Math.min(8, 24.0 * wet / seen);
    }
    /** More of it while it rains or snows here. */
    static double wet(ServerLevel l, BlockPos rim) { return l.getBiome(rim).value().hasPrecipitation() ? 6 * l.getRainLevel(1) : 0; }
    /** How much of these places, as seen from {@code o}, is water. */
    static double sea(ServerLevel l, BlockPos o, net.minecraft.world.level.block.Rotation turn, java.util.List<BlockPos> cells) { int seen = 0, wet = 0; for (var c : cells) { var p = o.offset(c.rotate(turn)); if (!l.isLoaded(p)) continue; seen++; if (l.getFluidState(p).is(FluidTags.WATER)) wet++; } return seen * 2 < cells.size() || seen == 0 ? Double.NaN : (double) wet / seen; }
    /** Whether there is a tide here, as the main mod sees it: an ocean or a beach. */
    static boolean ocean(ServerLevel l, BlockPos p) { var b = l.getBiome(p); var n = b.unwrapKey().map(k -> k.location().getPath()).orElse(""); return b.is(net.minecraft.tags.BiomeTags.IS_OCEAN) || b.is(net.minecraft.tags.BiomeTags.IS_BEACH) || n.contains("ocean") || n.contains("beach"); }
}
