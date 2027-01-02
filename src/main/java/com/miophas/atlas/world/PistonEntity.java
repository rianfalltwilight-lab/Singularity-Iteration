// SPDX-License-Identifier: Apache-2.0
package com.miophas.atlas.world;

import com.miophas.atlas.Atlas;
import com.miophas.atlas.engine.plant.PistonPlant;
import com.miophas.atlas.engine.plant.Site;
import com.miophas.atlas.net.Net;
import com.miophas.singularity_iteration.core.api.MioIcifAPI;
import com.miophas.singularity_iteration.core.api.energy.facility.EnergyFacility;
import com.miophas.singularity_iteration.core.api.energy.facility.FacilitySpec;
import com.miophas.singularity_iteration.core.api.energy.facility.PortMode;
import com.miophas.singularity_iteration.core.prefab.state.StateIO;
import java.util.HashMap;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.items.ItemStackHandler;

/** The generator is its own port and the owner of its own small account. */
public final class PistonEntity extends PowerEntity {
    public static final long HOLDS = 10_000;
    public final ItemStackHandler slot = new ItemStackHandler(1) { @Override public boolean isItemValid(int i, ItemStack s) { return Fuels.of(s) > 0; } @Override protected void onContentsChanged(int i) { setChanged(); } };
    private final PistonPlant plant = new PistonPlant(); private double heat; private UUID account; private EnergyFacility own; private boolean unloading; private int clock; private float[] sent = new float[0];
    public Net.Pulse pulse; public Object scene;
    public PistonEntity(BlockPos p, BlockState s) { super(Atlas.PISTON_ENTITY.get(), p, s, PortMode.OUT, 128, 1, 0); }

    void tick() {
        if (!(level instanceof ServerLevel l)) return; if (own == null) { own = MioIcifAPI.instance().getEnergyFacilities().claim(this, account, FacilitySpec.of(Atlas.id("piston"), HOLDS)); account = own.id(); own.connect(this); setChanged(); }
        plant.step(new Site() {
            @Override public long stored() { return own.stored(); } @Override public long capacity() { return own.capacity(); } @Override public long consume(long eu) { return own.consume(worldPosition, eu, false); } @Override public long generate(long eu) { return own.generate(worldPosition, eu, false); }
            @Override public long delivered() { return (long) own.lastTick().delivered(); } @Override public boolean wantsMore() { return own.wantsMore(); } @Override public boolean zone(String id) { return true; } @Override public double give(String s, double n) { return 0; }
            @Override public double take(String s, double n) { if (heat < n) { double v = Fuels.of(slot.getStackInSlot(0)); if (v > 0) { slot.extractItem(0, 1, false); heat += v; } } double got = Math.min(heat, n); heat -= got; if (got > 0) setChanged(); return got; }
        });
        if (++clock % 5 == 0) { var v = new float[plant.channels().size()]; plant.read(v); boolean moved = v.length != sent.length || clock % 100 == 0; for (int i = 0; i < v.length && !moved; i++) moved = Math.abs(v[i] - sent[i]) > 1e-3f; if (moved) { sent = v; Net.near(l, worldPosition, new Net.Pulse(worldPosition, 0, 0, (byte) 0, 0, 1, 1, v, Long.MIN_VALUE)); } }
    }
    void toggle() { plant.order(!plant.ordered()); setChanged(); }
    void say(Player who) { var s = slot.getStackInSlot(0); who.displayClientMessage(PistonBlock.status(!plant.ordered() ? "off" : plant.output() > 0 ? "run" : heat < 48 && s.isEmpty() ? "empty" : "full", String.format("%,d", own == null ? 0 : own.stored()), s.getCount(), (int) PistonPlant.POWER), true); }
    public void hear(Net.Pulse p) { pulse = p; }
    @Override public void onChunkUnloaded() { unloading = true; super.onChunkUnloaded(); } @Override public void onLoad() { unloading = false; super.onLoad(); }
    @Override public void setRemoved() { if (level instanceof ServerLevel && own != null && !unloading) own.release(); own = null; super.setRemoved(); }
    @Override protected void state(StateIO s) {
        super.state(s); if (s.receiving() || s.sending()) return; account = s.opt("account", account); heat = s.io("heat", heat);
        s.part("plant", () -> { var t = new CompoundTag(); var m = new HashMap<String, Double>(); plant.save(m); m.forEach(t::putDouble); return t; }, t -> { var m = new HashMap<String, Double>(); for (var k : t.getAllKeys()) m.put(k, t.getDouble(k)); plant.load(m); });
        s.part("slot", () -> slot.serializeNBT(s.registries()), t -> slot.deserializeNBT(s.registries(), t));
    }
}
