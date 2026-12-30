// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.dev;

import com.miophas.singularity_iteration.common.machine.processing.AdvancedMaceratorBlockEntity;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import org.slf4j.LoggerFactory;

/** Real machines in two independent rows. Power and inputs are controlled by the fixture. */
final class HundredRotorScene extends ProductionScene<HundredRotorScene.Probe> {
    record Probe(int tick, int active, int grinding, int holding, int output, double rpm) {}
    private final AdvancedMaceratorBlockEntity[] row = new AdvancedMaceratorBlockEntity[100];
    private int product;
    private HundredRotorScene() { super("hundred_rotors"); }
    static void run() {
        new HundredRotorScene().record(1380, 75, 240, 370, 530, 650, 755, 875, 925, 1010, 1170, 1300, 1360);
    }
    @Override void place(ServerLevel world) {
        for (int i = 0; i < row.length; i++) {
            row[i] = CycloneScene.place(world, new BlockPos(i < 50 ? -4 - i % 5 : 4 + i % 5, -60, -1 - (i / 5) % 10));
            row[i].setHoldSpeed(false);
        }
        for (int x = -9; x <= 9; x++) for (int z = -13; z <= 4; z++) for (int y = 0; y <= 6; y++)
            if (Math.abs(x) == 9 || z == -13 || z == 4 || y == 6)
                world.setBlock(new BlockPos(x, -60+y, z), (y == 6 && x == 0 ? Blocks.SEA_LANTERN
                    : z == 4 && y == 1 ? Blocks.GLASS : Blocks.STONE).defaultBlockState(), 3);
    }
    private void feed(int first, boolean on) {
        for (int i = first; i < first+50; i++) {
            row[i].setHoldSpeed(true);
            CycloneScene.feed(row[i], on);
        }
    }
    @Override Probe step(int t) {
        switch (t) {
            case 0 -> { begin("left", t); feed(0, true); }
            case 280 -> { begin("right", t); feed(50, true); }
            case 500 -> begin("both", t);
            case 580 -> { begin("holdLeft", t); feed(0, false); }
            case 700 -> { begin("resume", t); feed(0, true); }
            case 800 -> { begin("trip", t); row[0].setHoldSpeed(false); CycloneScene.power(row[0], false); }
            case 880 -> { begin("restore", t); row[0].setHoldSpeed(true); }
            case 940 -> {
                begin("coast", t);
                for (var m : row) { m.setHoldSpeed(false); CycloneScene.power(m, false); }
            }
            case 1340 -> begin("rest", t);
        }
        int active = 0, grinding = 0, holding = 0;
        double rpm = 0;
        for (int i = 0; i < row.length; i++) {
            var m = row[i];
            if (t >= (i < 50 ? 0 : 280) && t < 940 && !(i == 0 && t >= 800 && t < 880) && t % 10 == 0) CycloneScene.power(m, true);
            product += m.getItemHandler().extractItem(m.outputSlot(), 64, false).getCount();
            if (m.isWorking()) grinding++;
            if (m.isHolding()) holding++;
            if (m.getRotorSpeed() > 0) active++;
            rpm += m.getRotorSpeed();
        }
        return new Probe(t, active, grinding, holding, product, rpm / 100);
    }
    @Override void verify(String phase, Probe p, String diag, Map<String,Float> voices) {
        int rotor = 0, grind = 0;
        double left = 0, right = 0;
        for (var sound : Minecraft.getInstance().getSoundManager().soundEngine.instanceToChannel.keySet()) {
            if (!sound.isLooping() || sound.getVolume() < .005f) continue;
            switch (CycloneScene.category(sound.getLocation().getPath())) {
                case "machine.macerator.rotor" -> {
                    rotor++;
                    if (sound.getX() < .5) left = sound.getPitch(); else right = sound.getPitch();
                }
                case "machine.macerator.grind" -> grind++;
            }
        }
        LoggerFactory.getLogger("mio_icif/hundred_rotors").info("meter {} rotor={} grind={} left={} right={}", phase,rotor,grind,left,right);
        int t = p.tick;
        check(p.active == (t < 280 ? 50 : t < 1340 ? 100 : 0), phase + " spin");
        check(rotor == (t < 280 ? 1 : t < 1340 ? 2 : 0), phase + " rotor voices");
        if (t >= 500 && t < 940) {
            int n = t >= 800 && t < 880 ? 99 : t >= 580 && t < 700 ? 50 : 100;
            check(p.grinding == n && p.holding == (n == 50 ? 50 : 0), phase + " work");
            check(grind == (n == 50 ? 1 : 2), phase + " process voices");
            check(left > 0 && right > 0 && Math.abs(left - right) > .000001, phase + " distinct");
        }
        if (t >= 870 && t < 940) check(heardPath("machine.macerator.contactor") == 1, "one trip");
        if (t >= 1000) {
            check(heardPath("machine.macerator.contactor") == 3, "one trip per row on shutdown");
            check(grind == 0, "work after cut");
            check(Math.abs(p.rpm - Math.max(0,1-(t-940)/400.)) < .03, "coast law");
            check(p.output > 0, "missing product");
        }
    }
}
