// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.dev;

import static net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction.EXECUTE;
import com.miophas.singularity_iteration.common.blockentity.build.mio_icif_tank_entity;
import com.miophas.singularity_iteration.common.blockentity.pipe.mio_icif_pipe_fluid;
import com.miophas.singularity_iteration.common.registry.mio_icif_blocks;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.fluids.FluidStack;
import org.slf4j.LoggerFactory;

import com.miophas.singularity_iteration.common.blockentity.producer.mio_icif_scanner_elc;
import com.miophas.singularity_iteration.common.blockentity.producer.mio_icif_solar_distiller;
import com.miophas.singularity_iteration.common.machine.processing.ElectricFurnaceBlockEntity;
import com.miophas.singularity_iteration.common.client.machine.MachineSoundManager;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import java.util.ArrayList;
import java.util.List;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.client.event.ClientTickEvent;

final class MemoryScene extends ProductionScene<MemoryScene.Probe> {
    private static final org.slf4j.Logger LOG = LoggerFactory.getLogger("mio_icif/memory");
    private static final boolean SHORT = "short".equals(System.getProperty("si.capture.course"));
    private final List<ElectricFurnaceBlockEntity> ovens = new ArrayList<>();
    private ServerLevel level;
    private ServerPlayer listener;
    private Line service;
    private mio_icif_solar_distiller still;
    private mio_icif_scanner_elc scanner;
    private volatile int tick = -60;
    private int last = -60, fed, used;
    private boolean invalid;
    private String a, b;
    private double x;
    record Probe(int tick, double x, int installed, int active, int iron, int water, int distilled,
        int scan, int fed, int used, int pipe, boolean invalid) {}
    private record Line(mio_icif_pipe_fluid pipe, mio_icif_tank_entity tank) {
        int store() { return tank.getFluidTank().getFluidAmount(); }
        int feed(int mb, boolean hot) {
            return pipe.getFluidHandlerCapability(Direction.SOUTH).fill(new FluidStack(hot ? Fluids.LAVA : Fluids.WATER, mb), EXECUTE);
        }
        int draw(int mb) { return tank.getFluidTank().drain(mb, EXECUTE).getAmount(); }
        int packets() { return pipe.acousticFlow() == null ? 0 : pipe.acousticFlow().syncCount(); }
    }
    private static Line line(ServerLevel level, int x) {
        var at = new BlockPos(x, -60, -3);
        level.setBlock(at.north(), mio_icif_blocks.BRONZE_TANK.get().defaultBlockState(), 3);
        level.setBlock(at, mio_icif_blocks.FLUID_PIPE_BRONZE.get().defaultBlockState(), 3);
        var p = (mio_icif_pipe_fluid)level.getBlockEntity(at);
        p.unblockDirection(Direction.NORTH);
        p.unblockDirection(Direction.SOUTH);
        return new Line(p, (mio_icif_tank_entity)level.getBlockEntity(at.north()));
    }

    private MemoryScene() { super("memory"); }
    static void run() {
        var s = new MemoryScene();
        NeoForge.EVENT_BUS.addListener((ClientTickEvent.Post e) -> s.listen());
        if (SHORT) s.record(660,-10,190,420,630);
        else s.record(4320,-10,190,420,630,870,1130,1500,1810,2090,2540,3050,3600,4280);
    }

    private void listen() {
        int t = tick;
        if (t < 0 || t-last < 10) return;
        last = t;
        var d = MachineSoundManager.describe();
        LOG.info("[memory] mix={} targets={} overload={} overlap={} scan={}",t,
            AcousticLabScene.field(d,"targets"),AcousticLabScene.field(d,"processMix"),
            AcousticLabScene.field(d,"overlap"),MachineSoundManager.lastScanNanos());
    }

    private void move(double at) {
        x = at;
        listener.teleportTo(level,x+.5,-60,.5,180,0);
    }

    private void add(int px,int pz) {
        var pos = new BlockPos(px,-60,pz);
        level.setBlock(pos,mio_icif_blocks.FURNACE_ELC.get().defaultBlockState(),3);
        var oven = (ElectricFurnaceBlockEntity)level.getBlockEntity(pos);
        input(oven,oven.inputSlot(),new ItemStack(Items.RAW_IRON,64));
        ovens.add(oven);
    }

    @Override void place(ServerLevel world) {
        level = world;
        listener = world.players().getFirst();
        world.setDayTime(2500);
        move(5);
        add(5,-4);
        add(45,-4);
    }

    @Override Probe step(int t) {
        tick = t;
        switch(t) {
            case 0 -> begin("first",t);
            case 240 -> { begin("second",t); move(45); }
            case 480 -> { begin("again",t); move(5); }
            case 700 -> begin("row",t);
            case 900 -> begin("block",t);
            case 1180 -> {
                begin("wet",t);
                var pos = new BlockPos(-4,-60,-4);
                level.setBlock(pos,mio_icif_blocks.SOLAR_DISTILLER.get().defaultBlockState(),3);
                still = (mio_icif_solar_distiller)level.getBlockEntity(pos);
                still.getWaterTank().fill(new FluidStack(Fluids.WATER,5000),EXECUTE);
                service = line(level,-7);
            }
            case 1530 -> {
                begin("precision",t);
                var pos = new BlockPos(16,-60,-4);
                level.setBlock(pos.east(),mio_icif_blocks.PATTERN_STORAGE.get().defaultBlockState(),3);
                level.setBlock(pos,mio_icif_blocks.SCANNER_ELC.get().defaultBlockState(),3);
                scanner = (mio_icif_scanner_elc)level.getBlockEntity(pos);
                input(scanner,0,new ItemStack(Items.IRON_INGOT));
            }
            case 1900 -> begin("center",t);
            case 2080 -> begin("steady",t);
            case 4080 -> begin("late",t);
        }
        if (t>=700 && t<800 && t%20==0) add(6+(t-700)/20,-4);
        if (t>=900 && t<1080 && t%10==0) {
            int n=(t-900)/10;
            add(5+n%6,-5-n/6);
        }
        if (t>=1180 && t<=1320) move(5-(t-1180)*10./140);
        if (t>=1530 && t<=1740) move(-5+(t-1530)*.1);
        if (t>=1900 && t<=2060) move(16-(t-1900)*10./160);
        int active=0, iron=0;
        for (var oven:ovens) {
            if (t>=0) supply(oven,6);
            int count=oven.getOutputItem().getCount();
            if (count+oven.getInputItem().getCount()!=64 || oven.isRemoved()) invalid=true;
            iron+=count;
            if(oven.isWorking()) active++;
        }
        if (scanner!=null) supply(scanner,256);
        int water=0, distilled=0, pipe=0;
        if (service!=null) {
            fed+=service.feed(16,false);
            if (t>=1800) used+=service.draw(16);
            water=service.store();
            pipe=service.pipe.getFluidAmount();
            distilled=still.getDistilledTank().getFluidAmount();
            if (fed!=water+pipe+used || distilled+still.getWaterTank().getFluidAmount()!=5000) invalid=true;
        }
        var p = new Probe(t,x,ovens.size(),active,iron,water,distilled,scanner==null?0:scanner.getProgress(),
            fed,used,pipe,invalid);
        if (t%5==0) LOG.info("[memory] trace={}",p);
        return p;
    }

    @Override void verify(String phase,Probe p,String diag,Map<String,Float> voices) {
        check(!p.invalid,"balance "+p.tick);
        var live = new java.util.TreeMap<String,String>();
        for (var s : Minecraft.getInstance().getSoundManager().soundEngine.instanceToChannel.keySet()) {
            String path=s.getLocation().getPath();
            if (s.getVolume()>.005f && path.startsWith("machine.loop.") && s.getSound()!=null)
                live.put(path.substring(13),s.getSound().getLocation().getPath());
        }
        String furnace = live.getOrDefault("electric_furnace","");
        LOG.info("[memory] live={} at={}",live,phase);
        if (phase.equals("first")) a=furnace;
        if (phase.equals("second")) b=furnace;
        if (phase.equals("again")) check(a.startsWith("machine/memory/") && b.startsWith("machine/memory/")
            && !a.equals(b) && a.equals(furnace),"identity "+a+" "+b+" "+furnace);
        if (phase.equals("wet")) check(p.distilled>0 && live.containsKey("pipe_flow"),"liquid");
        if (phase.equals("precision")) check(p.scan>0 && live.containsKey("scanner"),"scan");
        if (p.tick>=2080) check(p.active==25 && p.iron>0 && p.scan>0 && p.distilled>0,"continuous "+p.tick);
    }
}
