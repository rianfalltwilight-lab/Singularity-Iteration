// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.machine;

import com.miophas.singularity_iteration.common.blockentity.build.mio_icif_tank_entity;
import com.miophas.singularity_iteration.common.client.machine.WorkshopSource.Plant;
import com.miophas.singularity_iteration.common.machine.processing.WorkshopFlow;
import java.util.WeakHashMap;
import com.miophas.singularity_iteration.common.client.state.ClientState;

/** Only the individual tank's existing render snapshot is read. Never traverse a column. */
final class WorkshopLiquid {
    private static final WeakHashMap<mio_icif_tank_entity, WorkshopLiquid> LEVELS = ClientState.perLevel(new WeakHashMap<>());
    private int last = -1;
    private long scan, change;
    private double rate;

    static Plant pipe(WorkshopFlow flow) {
        if (flow == null || flow.rate() == 0) return null;
        double u = Math.sqrt(flow.rate());
        float medium = flow.medium() == 2 ? .71f : flow.medium() == 1 ? 1.16f : 1;
        return new Plant(WorkshopSource.Kind.HYDRAULICS, "machine.loop.pipe_flow", .36f,
            (float)((.76 + .34 * u) * medium), .12 + .88 * u, 0);
    }

    static Plant tank(mio_icif_tank_entity tank) {
        return LEVELS.computeIfAbsent(tank, k -> new WorkshopLiquid()).sample(tank.getLevel().getGameTime(),
            tank.getFluidTank().getFluidAmount(), tank.tankCapacity);
    }

    Plant sample(long now, int amount, int capacity) {
        if (last < 0 || now < scan || now - scan > 24) {
            rate = 0;
            change = now;
        } else if (amount != last) {
            rate = (amount - last) / (double)Math.max(1, now - change);
            change = now;
        } else if (now - change >= 14) rate = 0;
        scan = now;
        last = amount;
        if (rate == 0) {
            change = now;
            return null;
        }
        double fill = Math.clamp(amount / (double)Math.max(1, capacity), 0, 1);
        double drive = Math.min(1, Math.sqrt(Math.abs(rate) / 80));
        // Less air above the surface raises the cavity tone. A submerged inlet loses its splash.
        return new Plant(WorkshopSource.Kind.HYDRAULICS, rate > 0 ? "machine.loop.tank_fill" : "machine.loop.tank_drain",
            (float)(.48 - .15 * fill), (float)(.75 + .53 * fill), .12 + .88 * drive, 0);
    }
}
