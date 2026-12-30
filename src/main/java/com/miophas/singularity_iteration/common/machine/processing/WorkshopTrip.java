// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.machine.processing;

import com.miophas.singularity_iteration.common.processing.ProcessStatus;
import net.minecraft.world.level.block.entity.BlockEntity;

/** A transient contactor or chute event, never a persistent machine fault or a saved property. */
public final class WorkshopTrip {
    private final byte kind;
    private static final int ARM = 8, CONFIRM = 5, COOLDOWN = 60;
    private int running, waiting, candidate, count;
    private long next = Long.MIN_VALUE, last = Long.MIN_VALUE;
    private long received;

    public WorkshopTrip(byte kind) { this.kind = kind; }
    public int count() { return count; }
    public boolean checking() { return running == ARM || waiting > 0; }
    public void disarm() { running = waiting = 0; }

    public void tick(BlockEntity machine, boolean working, int status) {
        if (machine.getLevel() == null || machine.getLevel().isClientSide()) return;
        long event = observe(machine.getLevel().getGameTime(), working, status);
        if (event != 0) WorkshopSignal.publish(machine, kind, event);
    }

    // The status lookup is only needed for the first few ticks after leaving sustained work.
    long observe(long now, boolean working, int status) {
        if (now != last + 1) {
            if (now <= last) next = Long.MIN_VALUE;
            running = waiting = 0;
        }
        last = now;
        if (working) {
            waiting = 0;
            running = Math.min(ARM, running + 1);
            return 0;
        }
        if (running == ARM && now >= next && (status == ProcessStatus.OUTPUT_FULL || status == ProcessStatus.NO_POWER)) {
            candidate = status;
            waiting = CONFIRM;
        }
        running = 0;
        if (waiting == 0) return 0;
        if (candidate != status) { waiting = 0; return 0; }
        if (--waiting > 0) return 0;
        next = now + COOLDOWN;
        // The low byte is the process status. The rest distinguishes successive trips.
        return (Integer.toUnsignedLong(++count) << 8) | candidate;
    }

    public void receive(WorkshopSignalPacket packet) {
        long value = packet.sample();
        int reason = (int)(value & 255);
        if (packet.kind() == kind && value > 255 && value > received
                && (reason == ProcessStatus.NO_POWER || reason == ProcessStatus.OUTPUT_FULL)) received = value;
    }

    public long received() { return received; }
}
