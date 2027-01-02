// SPDX-License-Identifier: Apache-2.0
package com.miophas.atlas.lattice;

import com.miophas.atlas.world.CoreEntity;
import com.miophas.singularity_iteration.core.api.lattice.Certainty;
import com.miophas.singularity_iteration.core.api.lattice.LatticeCategory;
import com.miophas.singularity_iteration.core.api.lattice.LatticeProbe;
import com.miophas.singularity_iteration.core.api.lattice.LatticeRegistry;
import com.miophas.singularity_iteration.core.api.lattice.LatticeReport;
import com.miophas.singularity_iteration.core.api.machine.MachineProblem;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.AABB;

/** What a building of ATLAS says in the lattice view of the main mod. Sections, progress and energy come from the main mod itself; here are only the machine and its site. This class is loaded only where that view exists. */
public final class Sight implements LatticeProbe<CoreEntity> {
    public static void begin() { LatticeRegistry.register(CoreEntity.class, LatticeCategory.STRUCTURE, new Sight()); }
    private static Component t(String key, Object... with) { return Component.translatable("si_atlas." + key, with); }
    @Override public void read(CoreEntity c, LatticeReport r, ServerPlayer viewer) {
        var id = c.work.id(); r.name(t("name." + id)); boolean whole = c.whole(); if (whole) r.row(t("sight.phase"), t("phase." + id + "." + c.plant().phase()), -1); var hold = c.plant().holdup();
        if (!hold.isEmpty()) r.finding(Certainty.CONFIRMED, MachineProblem.Severity.FAULT, t("holdup." + hold), t("holdup." + hold + ".hint"), null);
        double open = c.unfolded(); if (open > 0 && open < 1) { r.row(t("sight.open"), Component.literal(Math.round(open * 100) + " %"), open); var b = c.moving(); if (b != null) r.motion(new com.miophas.singularity_iteration.core.api.lattice.LatticeMotion(t("sight.moves"), b, b, c.plant().opens() ? c.seconds() * (1 - open) : c.seconds() * open)); }
        var why = c.job().why(); var w = c.job().where(); if (!why.isEmpty()) { BlockPos at = w == null ? null : c.place(w[0], w[1], w[2]); boolean goods = why.startsWith("goods:"); r.finding(Certainty.CONFIRMED, MachineProblem.Severity.WAIT, t("sight.site"), goods ? t("sight.goods", Component.literal(why.substring(6))) : t("sight." + why), at); if (at != null) r.mark(new AABB(at), t("sight.site"), MachineProblem.Severity.WAIT); }
        if (r.inDepth() && whole) { boolean on = c.plant().ordered(); r.action(on ? "stop" : "start", t(on ? "button.stop" : "button.start"), on, () -> { c.order(!on); return t(on ? "sight.stopped" : "sight.started"); }); }
    }
}
