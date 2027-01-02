package com.miophas.singularity_iteration.core.api.multiblock.mega;

import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import java.util.Random;
import net.minecraft.core.BlockPos;

/** ATLAS audit: a building over many chunks that come and go, blocks that break seen and unseen. Compared with a full look at the truth. */
public final class SurveyAudit {
    public static void main(String[] args) {
        int falseDamage = 0, wrongState = 0, checks = 0; long looks = 0, most = 0; int[] now = {0};
        for (int seed = 0; seed < 200; seed++) {
            var r = new Random(seed); int zones = 1 + r.nextInt(6), n = 40 + r.nextInt(600); long[][] cells = new long[zones][]; var bad = new LongOpenHashSet(); var away = new LongOpenHashSet();
            for (int z = 0; z < zones; z++) { cells[z] = new long[n]; for (int i = 0; i < n; i++) cells[z][i] = BlockPos.asLong(z * 50 + i % 48, i / 48 % 8, i / 384); java.util.Arrays.sort(cells[z], 0, n); cells[z] = java.util.Arrays.stream(cells[z]).boxed().sorted(java.util.Comparator.comparingLong(ZoneSurvey::chunk)).mapToLong(x -> x).toArray(); }
            var s = new ZoneSurvey(cells); long[] chunks = s.chunks().toLongArray();
            for (long c : chunks) s.chunkHere(c);
            ZoneSurvey.Probe probe = (cell, at) -> { now[0]++; return away.contains(ZoneSurvey.chunk(at)) ? ZoneSurvey.UNKNOWN : bad.contains(at) ? ZoneSurvey.WRONG : ZoneSurvey.GOOD; };
            for (int t = 0; t < 400; t++) {
                for (int k = 0; k < 3; k++) switch (r.nextInt(7)) {
                    case 0 -> { long c = chunks[r.nextInt(chunks.length)]; if (away.remove(c)) s.chunkHere(c); else { away.add(c); s.chunkAway(c); } }
                    case 1 -> { int z = r.nextInt(zones); long at = cells[z][r.nextInt(n)]; if (!away.contains(ZoneSurvey.chunk(at))) { bad.add(at); s.blockChanged(at); } }
                    case 2 -> { for (long at : bad.toLongArray()) if (!away.contains(ZoneSurvey.chunk(at)) && r.nextInt(3) > 0) { bad.remove(at); s.blockChanged(at); } }
                    default -> { }
                }
                now[0] = 0; s.tick(probe, 512, 1); looks += now[0]; most = Math.max(most, now[0]);
                for (int z = 0; z < zones; z++) {
                    boolean out = false, hurt = false;
                    for (long at : cells[z]) { out |= away.contains(ZoneSurvey.chunk(at)); hurt |= bad.contains(at); }
                    var state = s.zones[z].state(); checks++;
                    if (state == ZoneState.DAMAGED && (!hurt || out)) falseDamage++;
                    if (!s.busy() && (out != (state == ZoneState.AWAY) || !out && hurt == (state == ZoneState.WHOLE))) wrongState++;
                }
            }
        }
        System.out.printf("4 zones over chunks that come and go: %d checks, false damage %d, wrong state %d, looks/tick mean %.1f most %d%n", checks, falseDamage, wrongState, looks / 80_000.0, most);
    }
}
