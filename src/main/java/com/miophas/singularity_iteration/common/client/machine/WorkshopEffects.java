// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.machine;

import static org.lwjgl.openal.AL10.*;
import static org.lwjgl.openal.EXTEfx.*;

import com.miophas.singularity_iteration.common.client.suit.FcsClientConfig;
import com.miophas.singularity_iteration.common.mixin.client.WorkshopChannelAccessor;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.neoforged.fml.ModList;
import org.lwjgl.openal.AL;
import org.lwjgl.openal.AL11;
import org.lwjgl.openal.ALC10;
import org.slf4j.LoggerFactory;

/**
 * Listener return plus up to two remote rooms. At most two sends per voice. Audio callbacks receive
 * immutable snapshots and never inspect chunks or player state. Source handles are owned by Minecraft.
 */
public final class WorkshopEffects {
    private static final boolean DISABLE = Boolean.getBoolean("si.acoustics.noEfx");
    private static final boolean EXTERNAL = ModList.get().isLoaded("sound_physics_remastered");
    private static volatile String status = EXTERNAL ? "external" : "off";
    private static volatile int updates;
    private static long context;
    private static int effect, slot, direct, send;
    private static boolean failed;
    private static final Room[] last = new Room[WorkshopRemote.LIMIT + 1];
    private static final int[] buses = new int[last.length];
    private static volatile int sends;
    static boolean roomsEnabled() { return !EXTERNAL && !DISABLE && FcsClientConfig.maceratorEffects(); }
    private static Room snapshot(WorkshopRoom room) {
        return new Room((float)room.decay(), (float)room.damping(),
            (float)room.reflectionDelay(), (float)room.diffusion());
    }

    private WorkshopEffects() {}

    private record Room(float decay, float damping, float delay, float diffusion) {}

    static boolean external() { return EXTERNAL; }
    static String describe() { return " efx=" + status + " fxUpdates=" + updates + " sends=" + sends; }

    static void apply(Minecraft mc, SoundInstance voice, WorkshopRoom room, WorkshopPath path,
                      WorkshopRemote.Entry remote, float amount, boolean bed) {
        if (EXTERNAL || DISABLE) return;
        boolean enabled = FcsClientConfig.maceratorEffects();
        var handle = mc.getSoundManager().soundEngine.instanceToChannel.get(voice);
        if (handle == null) return;
        Room snapshot = snapshot(room);
        int bus = remote == null || bed ? 0 : remote.slot;
        Room origin = bus == 0 ? null : snapshot(remote.room);
        float returnGain = bus == 0 ? 0 : (float)Math.min(.85, amount * remote.send(path));
        // A neighbouring sealed machine room must not excite the listener's room like a local source.
        // Keep the send low in treated rooms even when they have the same dimensions as a metal hall.
        float wet = (float)(amount * (1 + .65 * room.height()) * room.wet() * room.enclosure() * (1 - .65 * room.damping())
            * (1 - .80 * path.blocked()));
        float hf = (float)(bed ? .82 + .18 * path.hf() : path.hf());
        handle.execute(channel -> {
            if (!((Object)channel instanceof WorkshopChannelAccessor access)) return;
            process(access.si$workshopSource(), snapshot, hf, wet, enabled, bus, origin, returnGain);
        });
    }

    private static void process(int source, Room room, float hf, float wet, boolean enabled,
                                int bus, Room origin, float returnGain) {
        try {
            long now = ALC10.alcGetCurrentContext();
            if (now == 0) return;
            if (now != context) {
                forget();
                context = now;
            }
            if (failed) return;
            if (slot == 0) {
                if (!enabled) return;
                if (!AL.getCapabilities().ALC_EXT_EFX ||
                    ALC10.alcGetInteger(ALC10.alcGetContextsDevice(now), ALC_MAX_AUXILIARY_SENDS) < 1) {
                    failed = true;
                    status = "unsupported";
                    return;
                }
                effect = alGenEffects();
                alEffecti(effect, AL_EFFECT_TYPE, AL_EFFECT_REVERB);
                slot = alGenAuxiliaryEffectSlots();
                buses[0] = slot;
                sends = Math.min(2, ALC10.alcGetInteger(ALC10.alcGetContextsDevice(now), ALC_MAX_AUXILIARY_SENDS));
                direct = alGenFilters();
                send = alGenFilters();
                alFilteri(direct, AL_FILTER_TYPE, AL_FILTER_LOWPASS);
                alFilteri(send, AL_FILTER_TYPE, AL_FILTER_LOWPASS);
                alAuxiliaryEffectSloti(slot, AL_EFFECTSLOT_AUXILIARY_SEND_AUTO, AL_FALSE);
                check();
            }
            if (!enabled) {
                alSourcei(source, AL_DIRECT_FILTER, 0);
                AL11.alSource3i(source, AL_AUXILIARY_SEND_FILTER, 0, 0, 0);
                if (sends > 1) AL11.alSource3i(source, AL_AUXILIARY_SEND_FILTER, 0, 1, 0);
                status = "off";
                return;
            }
            // EFX copies the filter properties when attached. No filter allocations per machine or tick.
            alFilterf(direct, AL_LOWPASS_GAINHF, hf);
            alSourcei(source, AL_DIRECT_FILTER, hf >= .999f ? 0 : direct);
            // One-send devices retain the stronger return. With two sends both rooms ring independently.
            if (sends == 1 && returnGain > wet) route(source, 0, bus, origin, hf, returnGain);
            else route(source, 0, 0, room, hf, wet);
            if (sends > 1) route(source, 1, bus, origin, hf, returnGain);
            check();
            status = "on";
            updates++;
        } catch (RuntimeException | LinkageError ex) {
            failed = true;
            status = "fallback";
            LoggerFactory.getLogger("mio_icif/acoustics").warn("Workshop EFX unavailable, keeping layer mix", ex);
        }
    }

    private static void route(int source, int channel, int index, Room room, float hf, float gain) {
        if (room == null || gain <= .001f) {
            AL11.alSource3i(source, AL_AUXILIARY_SEND_FILTER, 0, channel, 0);
            return;
        }
        if (buses[index] == 0) {
            buses[index] = alGenAuxiliaryEffectSlots();
            alAuxiliaryEffectSloti(buses[index], AL_EFFECTSLOT_AUXILIARY_SEND_AUTO, AL_FALSE);
        }
        // OpenAL copies the effect state into the slot on assignment.
        if (!room.equals(last[index])) {
            float space = Math.clamp((room.decay - .2f) / 1.8f, 0f, 1f);
            alEffectf(effect, AL_REVERB_DECAY_TIME, room.decay);
            alEffectf(effect, AL_REVERB_DECAY_HFRATIO, 1.04f - .79f * room.damping);
            alEffectf(effect, AL_REVERB_GAIN, .86f);
            alEffectf(effect, AL_REVERB_GAINHF, 1f - .8f * room.damping);
            alEffectf(effect, AL_REVERB_REFLECTIONS_GAIN, .72f);
            alEffectf(effect, AL_REVERB_REFLECTIONS_DELAY, room.delay);
            alEffectf(effect, AL_REVERB_DIFFUSION, room.diffusion);
            alEffectf(effect, AL_REVERB_LATE_REVERB_GAIN, 1.52f);
            alEffectf(effect, AL_REVERB_LATE_REVERB_DELAY, .012f + .024f * space);
            alAuxiliaryEffectSloti(buses[index], AL_EFFECTSLOT_EFFECT, effect);
            last[index] = room;
        }
        alFilterf(send, AL_LOWPASS_GAIN, gain);
        alFilterf(send, AL_LOWPASS_GAINHF, hf);
        AL11.alSource3i(source, AL_AUXILIARY_SEND_FILTER, buses[index], channel, send);
    }

    private static void check() {
        int error = alGetError();
        if (error != AL_NO_ERROR) throw new IllegalStateException("OpenAL EFX " + error);
    }

    /** Called by Library only after it has released its sources, before it destroys their context. */
    public static void release() {
        try {
            if (context == 0 || ALC10.alcGetCurrentContext() != context) return;
            for (int bus : buses) if (bus != 0) alDeleteAuxiliaryEffectSlots(bus);
            if (effect != 0) alDeleteEffects(effect);
            if (send != 0) alDeleteFilters(send);
            if (direct != 0) alDeleteFilters(direct);
        } catch (RuntimeException | LinkageError ex) {
            LoggerFactory.getLogger("mio_icif/acoustics").debug("Device already closed", ex);
        } finally {
            forget();
        }
    }

    private static void forget() {
        context = 0;
        effect = slot = direct = send = updates = 0;
        failed = false;
        sends = 0;
        java.util.Arrays.fill(buses, 0);
        java.util.Arrays.fill(last, null);
        status = EXTERNAL ? "external" : "off";
    }
}
