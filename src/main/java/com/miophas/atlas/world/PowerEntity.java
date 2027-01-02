// SPDX-License-Identifier: Apache-2.0
package com.miophas.atlas.world;

import com.miophas.atlas.Atlas;
import com.miophas.singularity_iteration.core.api.energy.EnergyPacketPolicy;
import com.miophas.singularity_iteration.core.api.energy.EnergyPortPolicy;
import com.miophas.singularity_iteration.core.api.energy.facility.PortMode;
import com.miophas.singularity_iteration.core.api.energy.grid.DispatchClass;
import com.miophas.singularity_iteration.core.api.energy.grid.IGridDispatch;
import com.miophas.singularity_iteration.core.api.energy.storage.CableTier;
import com.miophas.singularity_iteration.core.prefab.facility.FacilityPortBlockEntity;
import com.miophas.singularity_iteration.core.prefab.state.StateIO;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

/** A port of a building. It takes any voltage; what it gives, the building decides. Which way it works the player may change. */
public class PowerEntity extends FacilityPortBlockEntity implements IGridDispatch {
    private boolean byHand; /** The building that has set it last. */ CoreEntity core;
    public PowerEntity(BlockPos p, BlockState s) { this(Atlas.POWER_ENTITY.get(), p, s, PortMode.IN, 2_048, 1, Specs.SITE_TAKE); }
    protected PowerEntity(BlockEntityType<?> t, BlockPos p, BlockState s, PortMode mode, long packet, int count, long take) { super(t, p, s, mode, CableTier.MAX, new EnergyPacketPolicy(packet, count, true), take); }

    @Override public DispatchClass dispatchClass() { return DispatchClass.DISPATCHABLE; }
    @Override protected EnergyPortPolicy faces(PortMode mode) { int front = 1 << getBlockState().getValue(ModuleBlock.SIDE); boolean gen = !(getBlockState().getBlock() instanceof PowerBlock b) || !b.battery; return switch (mode) { case CLOSED -> new EnergyPortPolicy(0, 0, gen); case IN -> new EnergyPortPolicy(63, 0, gen); case OUT -> new EnergyPortPolicy(0, 63, gen); case BOTH -> new EnergyPortPolicy(63 ^ front, front, gen); }; }
    /** The next way, chosen by a player; the building does not change it back. */
    public void turn() { if (core != null && !core.isRemoved() && core.turned(this)) return; byHand = true; setPortMode(PortMode.values()[(portMode().ordinal() + 1) % PortMode.values().length]); }
    /** What the building wants. */
    void set(PortMode mode, long packet, long give, long take) { if (!byHand) setPortMode(mode); int n = (int) Math.clamp(give <= 0 ? 0 : Math.ceilDiv(give, packet), 0, EnergyPacketPolicy.MAX_PACKETS_PER_ROUND); setOutput(new EnergyPacketPolicy(packet, n, true)); if (inputLimit() != take) setInputLimit(take); }
    /** The number of its line in a switchyard, from 1; 0: none. */
    int line() { return core == null || core.isRemoved() ? 0 : core.line(this); }
    boolean byHand() { return byHand; } void byHand(boolean on) { byHand = on; }

    @Override public void onLoad() { super.onLoad(); if (level instanceof ServerLevel l) Cores.add(l, this); }
    @Override public void setRemoved() { if (level instanceof ServerLevel l) Cores.remove(l, this); super.setRemoved(); }
    @Override public void clearRemoved() { super.clearRemoved(); if (level instanceof ServerLevel l) Cores.add(l, this); }
    @Override protected void state(StateIO s) { super.state(s); byHand = s.opt("by_hand", byHand, false); }
}
