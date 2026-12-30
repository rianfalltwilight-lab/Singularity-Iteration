// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.machine.processing;

import com.miophas.singularity_iteration.core.prefab.state.StateIO;
import com.miophas.singularity_iteration.core.runtime.sync.ClientSyncThrottle;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;

/**
 * A rotor trajectory for observers without an open menu. Only the server runs the machine.
 * One long carries the server game tick, speed in 1/4000ths and two mode bits. The server's
 * normal acceleration and coast rates are exact multiples of the quantisation step.
 */
final class CycloneAcousticState {
    private static final String KEY = "si_rotor";
    private static final long ABSENT = -1;
    private static final int REST = 0, GRIND = 1, HOLD = 2, COAST = 3;
    private static final int SCALE = 4000;
    private long sample = ABSENT;
    private static final String MATERIAL = "si_grain";
    private int material;
    int material() { return material; }
    private boolean pending;

    private static int mode(double speed, boolean grinding, boolean holding) {
        return grinding ? GRIND : holding ? HOLD : speed > 0 ? COAST : REST;
    }

    private static long pack(long now, double speed, int mode) {
        return (now << 14) | (Math.round(Math.clamp(speed, 0, 1) * SCALE) << 2) | mode;
    }

    boolean known() { return sample != ABSENT; }
    boolean grinding() { return known() && (sample & 3) == GRIND; }
    boolean holding() { return known() && (sample & 3) == HOLD; }

    double speedAt(long now) {
        if (!known()) return 0;
        long ticks = Math.max(0, now - (sample >>> 14));
        double speed = ((sample >>> 2) & 4095) / (double) SCALE;
        return switch ((int) (sample & 3)) {
            case GRIND -> Math.min(1, speed + ticks * AdvancedMaceratorBlockEntity.SPIN_UP_PER_TICK);
            case HOLD -> speed;
            case COAST -> Math.max(0, speed - ticks * AdvancedMaceratorBlockEntity.COAST_PER_TICK);
            default -> 0;
        };
    }

    /** A mode edge, a new tile, or a correction after ticking paused. Always flush the last edge. */
    boolean due(long now, double speed, boolean grinding, boolean holding) {
        return due(now, speed, grinding, holding, 0);
    }

    boolean due(long now, double speed, boolean grinding, boolean holding, int grain) {
        if (!grinding) grain = 0;
        if (grain != material) pending = true;
        int mode = mode(speed, grinding, holding);
        long elapsed = now - (sample >>> 14);
        if (!known() || elapsed < 0 || (sample & 3) != mode || Math.abs(speedAt(now) - speed) > .001)
            pending = true;
        if (!pending || (known() && elapsed >= 0 && elapsed < ClientSyncThrottle.MIN_INTERVAL_TICKS)) return false;
        sample = pack(now, speed, mode);
        material = grain;
        pending = false;
        return true;
    }

    /** A new observer needs the current value even in the middle of a coalescing window. */
    void state(StateIO s, long now, double speed, boolean grinding, boolean holding) {
        state(s, now, speed, grinding, holding, 0);
    }

    void state(StateIO s, long now, double speed, boolean grinding, boolean holding, int grain) {
        if (s.sending()) {
            s.io(KEY, pack(now, speed, mode(speed, grinding, holding)), StateIO.SYNC_ONLY);
            if (grinding && grain != 0) s.tag().putByte(MATERIAL, (byte)grain);
        }
        else if (s.receiving()) read(s.tag());
    }

    CompoundTag delta() {
        var tag = new CompoundTag();
        tag.putLong(KEY, sample);
        if (material != 0) tag.putByte(MATERIAL, (byte)material);
        return tag;
    }

    private void read(CompoundTag tag) {
        sample = tag.contains(KEY, Tag.TAG_LONG) ? tag.getLong(KEY) : ABSENT;
        if (((sample >>> 2) & 4095) > SCALE) sample = ABSENT;
        material = grinding() ? Byte.toUnsignedInt(tag.getByte(MATERIAL)) : 0;
    }

    boolean receiveDelta(CompoundTag tag) {
        if (tag.size() != (tag.contains(MATERIAL, Tag.TAG_BYTE) ? 2 : 1) || !tag.contains(KEY)) return false;
        read(tag);
        return true;
    }
}
