// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.machine;

import com.miophas.singularity_iteration.common.Singularity_Iteration;
import com.miophas.singularity_iteration.common.client.LoopSounds;
import com.miophas.singularity_iteration.common.client.state.ClientState;
import com.miophas.singularity_iteration.common.client.machine.WorkshopMix.Layer;
import com.miophas.singularity_iteration.common.client.machine.WorkshopSource.Kind;
import com.miophas.singularity_iteration.common.processing.ProcessStatus;
import com.miophas.singularity_iteration.common.registry.mio_icif_blocks;
import com.miophas.singularity_iteration.core.platform.neoforge.CoreSounds;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.Shapes;

/** Listener and bounded source rooms and voice allocator for all audible workshop processes. */
final class WorkshopAcoustics {
    private static final Map<Layer, SoundEvent> EVENTS = new EnumMap<>(Layer.class);
    static {
        for (var layer : Layer.values()) if (layer != Layer.PROCESS) EVENTS.put(layer, SoundEvent.createVariableRangeEvent(
            ResourceLocation.fromNamespaceAndPath(Singularity_Iteration.MOD_ID, layer.path())));
    }

    private record Observation(WorkshopSource source, int ready) {}
    private record Transition(BlockPos pos, Layer layer, double distance) {}
    private record Series(Kind kind, String event) {
        Series(WorkshopSource source) { this(source.kind(), source.event()); }
    }
    private record BankId(Kind kind, String event, long serial) {
        BankId(Series series, long serial) { this(series.kind, series.event, serial); }
        // Tie-break only. Audible tuning uses physical source identity.
        long seed() { return kind == Kind.CYCLONE ? -serial : serial + kind.ordinal() * 11L + event.hashCode(); }
    }
    private static final String[] GRAINS = {"", "coal", "iron", "copper", "crystal", "dense"};
    private record Key(BankId id, Layer layer, WorkshopHorizon horizon, int grain) {
        String recording() {
            if (layer == Layer.GRIND) return grain == 0 ? layer.path() : layer.path() + "_" + GRAINS[grain];
            return layer == Layer.AMBIENT ? horizon.path : id.event;
        }
        // The resource can change without creating a new budget class.
        Object event() { return layer == Layer.PROCESS ? id.event : layer; }
    }
    private record Target(Key key, float gain, Vec3 point, double distance, double score, float pitch, WorkshopHorizon heldHorizon)
            implements WorkshopAmbience.Bed<Target>, WorkshopDistrict.Stem {
        public Object event() { return key.event(); }
        public String spectrumKey() { return key.layer == Layer.GRIND ? GRAINS[key.grain] : key.id.event; }
        public Object bank() { return key.id; }
        public Kind kind() { return key.id.kind; }
        public Layer layer() { return key.layer; }
        public WorkshopHorizon horizon() { return key.horizon; }
        public Target blend(Vec3 center, float level, float rate, WorkshopHorizon tone) {
            return new Target(new Key(key.id, key.layer, tone, key.grain), level, center, distance, score * level / gain, rate, heldHorizon);
        }
    }

    private static final class BankState {
        final WorkshopFlow flow = new WorkshopFlow();
        final WorkshopMotion motion = new WorkshopMotion();
        final WorkshopCadence cadence = new WorkshopCadence();
        BlockPos anchor;
        int shell;
        Key lastBed;
        boolean venting, ventChange;
        int nextCue, nextTrip, nextMetal, members;
        int lastCompletion = -10, lastProbe = -100;
        WorkshopPath path = WorkshopPath.CLEAR;
        WorkshopRemote.Entry remote;
        Voice cue;
        void end() { if (cue != null) cue.end(); }
    }
    private record Bank(BankId id, List<BlockPos> members) {}
    private record Active(BankId id, BlockPos anchor, Vec3 center, WorkshopMix mix, double distance)
            implements WorkshopBudget.Bank {
        public Kind kind() { return id.kind; }
    }
    private record Pending(BankState state, Transition edge, int count) {}

    private final Map<Series, WorkshopLayout> layouts = new HashMap<>();
    private final WorkshopRemote remoteRooms = new WorkshopRemote();
    private WorkshopRemote.Entry closestRoom;
    private final WorkshopRoom room = new WorkshopRoom();
    private final Map<BankId, BankState> states = new HashMap<>();
    private final Map<BlockPos, Observation> known = new HashMap<>();
    private final Map<Key, Voice> voices = new HashMap<>();
    private final List<Target> desired = new ArrayList<>();
    private final List<Target> waiting = new ArrayList<>();
    private double texture, response, flowWork, flowPeak, flowTrim;
    private Vec3 flowPoint;
    private final WorkshopDistrict district = new WorkshopDistrict();
    private final WorkshopMixer mixer = new WorkshopMixer();
    private final List<Active> active = new ArrayList<>();
    private final List<Voice> cues = new ArrayList<>(2);
    private int starts, stops, running, allocated, completions, merged, exterior;
    private int cyActive, cyWork, cyHold, cyStarts, cyStops;
    private int pressing, pumping, strokes, heating, separating, forming, engines, firing;
    private double cySpeed;
    private WorkshopPath nearest = WorkshopPath.CLEAR;
    private MaceratorMix mix = MaceratorMix.SILENCE;

    WorkshopAcoustics() {
        ClientState.onLevelEnd(this::reset);
        ClientState.onReload(this::reset);
    }

    void reset() {
        mixer.reset();
        district.reset();
        voices.values().forEach(Voice::end);
        voices.clear();
        cues.forEach(Voice::end);
        cues.clear();
        states.clear();
        layouts.clear();
        remoteRooms.clear();
        room.clear();
        known.clear();
        desired.clear();
        waiting.clear();
        active.clear();
        starts = stops = allocated = completions = merged = 0;
        cyStarts = cyStops = strokes = burstStart = burst = 0;
        clearReadings();
    }

    private void clearReadings() {
        running = cyActive = cyWork = cyHold = exterior = 0;
        pressing = pumping = heating = separating = forming = 0;
        engines = firing = 0;
        cySpeed = 0;
        texture = response = flowWork = flowPeak = 0;
        flowTrim = 1;
        flowPoint = null;
        nearest = WorkshopPath.CLEAR;
        closestRoom = null;
        mix = MaceratorMix.SILENCE;
    }

    private void observe(WorkshopSource source) {
        if (!source.active()) return;
        switch (source) {
            case WorkshopSource.Plant p -> { }
            case WorkshopSource.Action a -> { }
            case WorkshopSource.Mill m -> running++;
            case WorkshopSource.Cyclone c -> {
                cyActive++;
                cySpeed = Math.max(cySpeed, c.speed());
                if (c.grinding()) cyWork++;
                if (c.holding()) cyHold++;
            }
            case WorkshopSource.Press p -> {
                if (p.pressing()) pressing++;
                if (p.pumping()) pumping++;
            }
            case WorkshopSource.Centrifuge c -> {
                if (c.heating()) heating++;
                if (c.processing()) separating++;
            }
            case WorkshopSource.Former f -> forming++;
            case WorkshopSource.Engine e -> {
                engines++;
                if (e.output() > 0) firing++;
            }
        }
    }

    String describe(int other) {
        return String.format(Locale.ROOT,
            " | mac running=%d near=%.2f group=%.2f ambient=%.2f blocked=%.2f depth=%d portal=%d starts=%d stops=%d targets=%d banks=%d batches=%d merged=%d",
            running, mix.near(), mix.group(), mix.ambient(), nearest.blocked(), nearest.depth(),
            nearest.opening() == null ? 0 : 1, starts, stops, other + allocated, active.size(), completions, merged)
            + String.format(Locale.ROOT, " material=%s hf=%.2f room=%.2f rt=%.2f space=%s",
                nearest.material().key(), nearest.hf(), room.enclosure(), room.decay(), room.key())
            + String.format(Locale.ROOT, " fill=%.3f height=%.3f delayMs=%.2f diffusion=%.3f wet=%.3f damp=%.3f",
                room.fill(), room.height(), room.reflectionDelay()*1000, room.diffusion(), room.wet(), room.damping())
            + String.format(Locale.ROOT, " srcRt=%.2f split=%.3f srcWet=%.3f probes=%d",
                closestRoom == null ? 0 : closestRoom.room.decay(), closestRoom == null ? 0 : closestRoom.split(),
                closestRoom == null ? 0 : closestRoom.send(nearest), remoteRooms.probes())
            + String.format(Locale.ROOT, " bass=%.3f body=%.3f mid=%.3f presence=%.3f",
                nearest.bed(), nearest.body(), nearest.detail(), nearest.presence())
            + String.format(Locale.ROOT, " bends=%d detour=%.2f gap=%.3f entryX=%.2f entryZ=%.2f",
                nearest.bends(), nearest.detour(), nearest.gap(),
                nearest.opening() == null ? 0 : nearest.opening().x,
                nearest.opening() == null ? 0 : nearest.opening().z)
            + String.format(Locale.ROOT, " focus=%.3f sustained=%.3f overlap=%.3f", district.focus(), district.sustained(), district.overlap())
            + String.format(Locale.ROOT, " texture=%.4f response=%.4f", texture, response)
            + String.format(Locale.ROOT, " flowWork=%.3f flowPeak=%.3f flowTrim=%.3f", flowWork, flowPeak, flowTrim)
            + WorkshopEffects.describe()
            + String.format(Locale.ROOT, " cyActive=%d cyWork=%d cyHold=%d cySpeed=%.4f cyStarts=%d cyStops=%d",
                cyActive, cyWork, cyHold, cySpeed, cyStarts, cyStops)
            + String.format(Locale.ROOT, " pressing=%d pumping=%d strokes=%d heating=%d separating=%d forming=%d cues=%d",
                pressing, pumping, strokes, heating, separating, forming, cues.size())
            + " engines=" + engines + " firing=" + firing + " exterior=" + exterior
            + String.format(Locale.ROOT, " driveMix=%.3f processMix=%.3f bedMix=%.3f",
                mixer.factor(Layer.ROTOR), mixer.factor(Layer.GRIND), mixer.factor(Layer.AMBIENT));
    }

    private int burstStart, burst;

    /** Bound simultaneous completions, preserving the attenuation of recently probed banks. */
    SoundInstance completion(SoundInstance sound, int tick) {
        BlockPos at = BlockPos.containing(sound.getX(), sound.getY(), sound.getZ());
        Observation sample = known.get(at);
        if (sample == null) return sound;
        boolean cyclone = sample.source instanceof WorkshopSource.Cyclone;
        if (!cyclone && sample.source.kind() != Kind.MILL && !(sample.source instanceof WorkshopSource.Plant)) return null;
        var series = new Series(sample.source);
        Long id = layouts.get(series).owner(at);
        if (id == null) return cyclone ? null : sound;
        BankState state = states.get(new BankId(series, id));
        if (state == null || tick - state.lastProbe > 2 * MachineSoundManager.SCAN_INTERVAL
                || at.distToCenterSqr(Minecraft.getInstance().player.getEyePosition()) > 144) return null;
        if (tick - burstStart >= 5) { burstStart = tick; burst = 0; }
        if (burst >= 2 || tick - state.lastCompletion < 5) { merged++; return null; }
        burst++;
        state.lastCompletion = tick;
        float factor = (float)state.path.transientGain() * state.cadence.hit(tick);
        // Only the server's rate-limited completion proves that material actually left the mill.
        if (cyclone) {
            completions++;
            return new SimpleSoundInstance(EVENTS.get(Layer.DISCHARGE), SoundSource.BLOCKS,
                (state.members < 2 ? .32f : .18f) * factor, 1f, SoundInstance.createUnseededRandom(), at);
        }
        if (state.members < 2) {
            if (factor == 1) return sound;
            // PlaySoundEvent precedes SoundEngine.resolve. Accessing unresolved gain or pitch disconnects the client.
            if (sound.resolve(Minecraft.getInstance().getSoundManager()) == null) return sound;
            return new SimpleSoundInstance(CoreSounds.MACHINE_COMPLETE.get(), SoundSource.BLOCKS,
                sound.getVolume() * factor, sound.getPitch(), SoundInstance.createUnseededRandom(), at);
        }
        completions++;
        return new SimpleSoundInstance(CoreSounds.MACHINE_COMPLETE.get(), SoundSource.BLOCKS, .11f * factor, 1f,
            SoundInstance.createUnseededRandom(), at);
    }

    void plan(Minecraft mc, Map<BlockPos, WorkshopSource> seen, int tick) {
        Vec3 listener = mc.player.getEyePosition();
        clearReadings();
        known.keySet().retainAll(seen.keySet());
        var positions = new java.util.LinkedHashMap<Series, Set<BlockPos>>();
        seen.forEach((pos, sample) -> positions.computeIfAbsent(new Series(sample), k -> new HashSet<>()).add(pos));
        layouts.keySet().retainAll(positions.keySet());
        var banks = new ArrayList<Bank>();
        int linked = 0, groups = 0;
        for (var group : positions.values()) if (group.size() > 1) { linked += group.size(); groups++; }
        final int linkedCount = linked, groupCount = groups;
        positions.forEach((kind, group) -> {
            var layout = layouts.computeIfAbsent(kind, k -> new WorkshopLayout());
            var budget = WorkshopBarriers.Allowance.share(group.size(), linkedCount, groupCount);
            for (var bank : layout.update(group, mc.level, budget))
                banks.add(new Bank(new BankId(kind, bank.id()), bank.members()));
        });
        active.clear();
        var changes = new ArrayList<Pending>();
        Set<BankId> present = new HashSet<>();
        boolean audible = false;
        for (var bank : banks) {
            present.add(bank.id);
            var state = states.computeIfAbsent(bank.id, k -> new BankState());
            state.members = bank.members.size();
            Transition edge = null;
            int count = 0;
            for (BlockPos pos : bank.members) {
                WorkshopSource sample = seen.get(pos);
                observe(sample);
                if (sample.active()) count++;
                Observation old = known.get(pos);
                boolean same = old != null && old.source.kind() == sample.kind() && old.source.event().equals(sample.event());
                state.flow.add(sample, same ? old.source : null);
                boolean changed = same && old.source.active() != sample.active();
                known.put(pos, new Observation(sample, same && !changed ? old.ready : tick));
                if (!same) continue;
                Layer cue = null;
                if (sample instanceof WorkshopSource.Action a && old.source instanceof WorkshopSource.Action b && a.changed(b))
                    cue = a.layer();
                if (changed && sample instanceof WorkshopSource.Mill)
                    cue = sample.active() ? Layer.STARTUP : Layer.SHUTDOWN;
                if (sample instanceof WorkshopSource.Cyclone now && old.source instanceof WorkshopSource.Cyclone before)
                    cue = now.motionSince(before);
                if (sample instanceof WorkshopSource.Press p && p.struckSince(old.source)) cue = Layer.STROKE;
                if (tick >= state.nextMetal && sample instanceof WorkshopSource.Plant plant
                        && old.source instanceof WorkshopSource.Plant prior) cue = plant.metalSince(prior);
                Layer fault = interruption(sample, old.source);
                if (fault != null) cue = fault;
                if (cue == Layer.SHUTDOWN && tick < state.nextTrip - 25) continue;
                if (cue == null) continue;
                double d = listener.distanceTo(pos.getCenter());
                if (d < 12 && (edge == null || (isTrip(cue) == isTrip(edge.layer)
                        ? d < edge.distance : isTrip(cue)))) edge = new Transition(pos, cue, d);
            }
            state.flow.commit(count, tick);
            flowWork += state.flow.fullness() * count;
            audible |= count > 0;
            if (edge != null && (isTrip(edge.layer) ? tick >= state.nextTrip
                    : tick >= state.nextCue || (count == 0 && edge.layer != Layer.STROKE && bank.id.kind != Kind.ACTION)))
                changes.add(new Pending(state, edge, count));
        }
        states.entrySet().removeIf(e -> {
            if (present.contains(e.getKey())) return false;
            e.getValue().end();
            return true;
        });
        if (audible || !changes.isEmpty()) room.update(mc.level, listener);
        else room.clear();
        remoteRooms.begin();
        cues.removeIf(s -> !LoopSounds.playing(s));
        changes.sort(Comparator.<Pending>comparingInt(p -> isTrip(p.edge.layer) ? 0
                : p.edge.layer == Layer.EXPAND || p.edge.layer == Layer.CONTRACT ? 2 : 1)
            .thenComparingDouble(p -> p.edge.distance));
        for (Pending change : changes) {
            if (cues.size() >= 2 && !cues.contains(change.state.cue)) continue;
            transition(mc, change, tick, listener);
            if (cues.size() >= 2) break;
        }

        int dimension = mc.level.dimension().location().toString().hashCode();
        long worldTick = mc.level.getGameTime();
        for (var bank : banks) locate(bank, listener, tick, dimension, worldTick);
        active.sort(Comparator.comparingDouble(Active::distance).thenComparingLong(a -> a.id.seed()));
        desired.clear();
        var selected = WorkshopBudget.probes(active, MachineSoundManager.MAX_LOOPS, listener);
        for (int i = 0; i < selected.size(); i++) {
            Active bank = selected.get(i);
            var state = states.get(bank.id);
            var path = path(mc, listener, bank.anchor, state.path.opening());
            state.path = path;
            state.remote = remote(mc, listener, bank.anchor, path);
            if (bank.id.kind == Kind.TURBINE) {
                // Reject a single scan's pressure pulse. Freshly audible banks have no old recording to protect.
                boolean next = bank.mix.venting(state.venting);
                if (tick - state.lastProbe > MachineSoundManager.SCAN_INTERVAL || state.ventChange)
                    state.venting = next;
                state.ventChange = state.venting != next;
            }
            state.lastProbe = tick;
            var levels = bank.mix.emit(bank.distance, path, (layer, gain, pitch) -> {
                if (gain <= .008f) return;
                Vec3 point = switch (layer) {
                    case AMBIENT -> bank.center;
                    case GROUP, GRIND, SEPARATE, FAN -> path.apparent(bank.center);
                    default -> path.apparent(bank.anchor.getCenter());
                };
                offer(bank, layer, (float)(state.motion.gain(layer, gain) * path.colour(layer)), point, state.motion.pitch(layer, pitch));
            });
            if (i == 0) {
                nearest = path;
                closestRoom = state.remote;
                mix = levels;
                texture = state.motion.texture();
                response = state.motion.response();
            }
        }
        // Preserve each bank's work/idle distinction before distant voices are collapsed.
        for (int i = 0; i < desired.size(); i++) {
            var t = desired.get(i);
            var flow = states.get(t.key.id).flow;
            double distance = flowPoint == null ? 0 : flowPoint.distanceTo(t.point);
            double trim = flow.trim(t.layer(), flowPeak, distance);
            if (trim >= 1) continue;
            flowTrim = Math.min(flowTrim, trim);
            desired.set(i, new Target(t.key, (float)(t.gain * trim), t.point, t.distance, t.score * trim,
                t.pitch, t.heldHorizon));
        }
        exterior = WorkshopAmbience.fold(desired, listener);
        WorkshopBudget.rank(desired, MachineSoundManager.MAX_LOOPS, MachineSoundManager.MAX_PER_SOUND);
    }

    private void locate(Bank bank, Vec3 listener, int tick, int dimension, long worldTick) {
        var state = states.get(bank.id);
        double best = Double.POSITIVE_INFINITY;
        BlockPos chosen = null;
        var model = new WorkshopMix(bank.id.kind);
        var frame = new WorkshopMotion.Frame();
        double x = 0, y = 0, z = 0;
        // Include resting neighbours so start order and the listener's closest point cannot retune the bank.
        long origin = Long.MAX_VALUE;
        for (BlockPos p : bank.members) {
            origin = Math.min(origin, p.asLong());
            Observation obs = known.get(p);
            if (!obs.source.active() || obs.ready > tick) continue;
            model.add(obs.source);
            frame.add(WorkshopMotion.identity(dimension, p.asLong(), bank.id.kind.name(), bank.id.event), obs.source, worldTick);
            double score = Math.sqrt(p.distToCenterSqr(listener)) - (p.equals(state.anchor) ? 1 : 0);
            if (score < best) { best = score; chosen = p; }
            x += p.getX(); y += p.getY(); z += p.getZ();
        }
        state.shell = WorkshopMemory.shell(dimension, origin, bank.id.kind.name(), bank.id.event);
        state.motion.update(frame, tick);
        state.anchor = chosen;
        if (chosen == null) return;
        int n = model.count;
        Vec3 center = new Vec3(x / n + .5, y / n + .5, z / n + .5);
        active.add(new Active(bank.id, chosen, center, model, listener.distanceTo(chosen.getCenter())));
    }

    static Layer interruption(WorkshopSource sample, WorkshopSource previous) {
        return switch (sample.tripSince(previous)) {
            case ProcessStatus.NO_POWER -> sample.kind() == Kind.CYCLONE ? Layer.CONTACTOR : Layer.RELEASE;
            case ProcessStatus.OUTPUT_FULL -> switch (sample.kind()) {
                case CYCLONE -> Layer.CHUTE;
                case MILL -> Layer.BIN;
                default -> Layer.JAM;
            };
            default -> null;
        };
    }

    private static boolean isTrip(Layer layer) {
        return switch (layer) {
            case CONTACTOR, CHUTE, RELEASE, JAM, BIN -> true;
            default -> false;
        };
    }

    private void transition(Minecraft mc, Pending change, int tick, Vec3 listener) {
        var state = change.state;
        var edge = change.edge;
        if (state.cue != null) { state.cue.end(); cues.remove(state.cue); }
        var path = path(mc, listener, edge.pos, state.path.opening());
        state.path = path;
        boolean fault = isTrip(edge.layer);
        float gain = WorkshopMixer.cueGain(fault, change.count, edge.distance, path.transientGain());
        if (edge.layer == Layer.EXPAND || edge.layer == Layer.CONTRACT) gain *= .68f;
        if (fault && gain >= .06f) mixer.interrupt();
        state.cue = new Voice(edge.layer, "", path.apparent(edge.pos.getCenter()), gain, false);
        cues.add(state.cue);
        mc.getSoundManager().play(state.cue);
        WorkshopEffects.apply(mc, state.cue, room, path, remote(mc, listener, edge.pos, path), .80f, false);
        state.nextCue = tick + 10;
        switch (edge.layer) {
            case STARTUP -> {
                starts++;
                known.put(edge.pos, new Observation(known.get(edge.pos).source, tick + 34));
                state.nextCue = tick + 40;
            }
            case SHUTDOWN -> stops++;
            case EXPAND, CONTRACT -> state.nextMetal = tick + 80;
            case INDEX, CRANK -> state.nextCue = tick + 5;
            case ENGAGE -> { cyStarts++; state.nextCue = tick + 40; }
            case LATCH -> cyStops++;
            case FEED -> state.nextCue = tick + 20;
            case STROKE -> { strokes++; state.nextCue = tick + 20; }
            case CONTACTOR, CHUTE, RELEASE, JAM, BIN -> state.nextTrip = tick + 60;
            default -> throw new AssertionError(edge.layer);
        }
    }

    private void offer(Active bank, Layer layer, float gain, Vec3 point, float pitch) {
        boolean bed = layer == Layer.AMBIENT;
        var state = states.get(bank.id);
        WorkshopHorizon horizon = null;
        if (bed) horizon = state.venting ? WorkshopHorizon.VENT : WorkshopHorizon.of(bank.id.kind, bank.id.event);
        var key = new Key(bank.id, layer, horizon, layer == Layer.GRIND ? bank.mix.texture() : 0);
        double priority = state.flow.priority(gain);
        if (priority > flowPeak) {
            flowPeak = priority;
            flowPoint = point;
        }
        Key previous = bed ? state.lastBed : key;
        boolean held = previous != null && voices.containsKey(previous);
        desired.add(new Target(key, gain, point, bank.distance - (held ? .75 : 0), gain * (held ? 1.1 : 1),
            pitch, held ? previous.horizon : null));
    }

    double distance(int index) {
        return index < desired.size() ? desired.get(index).distance : Double.POSITIVE_INFINITY;
    }

    void apply(Minecraft mc, int slots, int liveSlots) {
        // Ordinary nearby machines may have claimed slots since planning. Do not simply
        // truncate the distance-ordered list and lose an entire neighbouring workshop.
        if (desired.size() > slots) WorkshopBudget.rank(desired, slots, MachineSoundManager.MAX_PER_SOUND);
        waiting.clear();
        voices.values().removeIf(s -> !LoopSounds.playing(s));
        voices.values().forEach(Voice::release);
        allocated = Math.min(slots, desired.size());
        district.observe(desired);
        for (int i = 0; i < allocated; i++) {
            Target t = desired.get(i);
            mixer.add(t.layer(), district.gain(t));
        }
        mixer.commit();
        for (int i = 0; i < allocated; i++) {
            Target target = desired.get(i);
            var voice = voices.get(target.key);
            if (voice == null) waiting.add(target);
            else configure(mc, voice, target, false);
        }
        if (voices.size() + waiting.size() > Math.min(slots, liveSlots))
            for (Voice voice : voices.values()) if (voice.target == 0) voice.quickRelease = true;
        admit(mc, Math.min(slots, liveSlots));
    }

    int liveVoices() { return voices.size(); }

    // A release tail still owns its loop slot. Only fill vacancies, without another world scan.
    void admit(Minecraft mc, int liveSlots) {
        voices.values().removeIf(Voice::isStopped);
        for (var it = waiting.iterator(); it.hasNext() && voices.size() < liveSlots; ) {
            Target target = it.next();
            // A direction change can replace both beds while other loop slots are free.
            // Count fading instances too. Let unrelated layers start during the handoff.
            int same = 0;
            Voice retiring = null;
            for (var entry : voices.entrySet()) {
                if (!entry.getKey().event().equals(target.event())) continue;
                same++;
                if (entry.getValue().target == 0) retiring = entry.getValue();
            }
            if (same >= MachineSoundManager.MAX_PER_SOUND) {
                if (retiring != null) retiring.quickRelease = true;
                continue;
            }
            it.remove();
            String recording = target.layer() == Layer.ROTOR
                ? Layer.ROTOR.path() + "_" + states.get(target.key.id).motion.casing()
                : target.key.recording();
            var voice = new Voice(target.key.layer, recording, target.point, .01f, true);
            // Pin the recording for the life of the channel, even during expansion.
            if (target.layer() == Layer.PROCESS) voice.shell = states.get(target.key.id).shell;
            voices.put(target.key, voice);
            configure(mc, voice, target, true);
        }
    }

    private void configure(Minecraft mc, Voice voice, Target target, boolean initial) {
        if (target.layer() == Layer.AMBIENT) states.get(target.key.id).lastBed = target.key;
        voice.tune(target.pitch, initial);
        voice.quickRelease = false;
        voice.point = target.point;
        voice.target = district.gain(target) * mixer.factor(target.layer());
        if (initial) mc.getSoundManager().play(voice);
        float send = switch (target.key.layer) {
            case AMBIENT -> 0;
            case NEAR, GRIND, PRESS, CUT, COMBUSTION -> .46f;
            default -> .24f;
        };
        var owner = states.get(target.key.id);
        WorkshopEffects.apply(mc, voice, room, owner.path, owner.remote, send, target.key.layer == Layer.AMBIENT);
    }

    private WorkshopRemote.Entry remote(Minecraft mc, Vec3 ears, BlockPos pos, WorkshopPath path) {
        if (!WorkshopEffects.roomsEnabled()) return null;
        double split = WorkshopRemote.separation(path, ears, pos, p -> {
            var chunk = mc.level.getChunkSource().getChunk(p.getX() >> 4, p.getZ() >> 4, false);
            return chunk != null && chunk.getBlockState(p).isCollisionShapeFullBlock(mc.level, p);
        });
        return remoteRooms.sample(pos, split, r -> r.update(mc.level, pos.getCenter().add(0, 1, 0)));
    }

    private static WorkshopPath path(Minecraft mc, Vec3 ears, BlockPos at, Vec3 previous) {
        if (WorkshopEffects.external()) return WorkshopPath.CLEAR;
        var level = mc.level;
        return WorkshopPath.trace(ears, at, pos -> {
            var chunk = level.getChunkSource().getChunk(pos.getX() >> 4, pos.getZ() >> 4, false);
            if (chunk == null) return Shapes.block();
            var state = chunk.getBlockState(pos);
            if (state.is(mio_icif_blocks.CONSTRUCTION_FOAM.get())) return null;
            return state.getCollisionShape(level, pos);
        }, pos -> WorkshopMaterial.at(level, pos), previous);
    }

    private static final class Voice extends AbstractTickableSoundInstance {
        Vec3 point;
        float target;
        float nextPitch = 1;
        boolean quickRelease;
        final boolean skyline;
        int shell = -1;

        @Override public net.minecraft.client.sounds.WeighedSoundEvents resolve(net.minecraft.client.sounds.SoundManager manager) {
            var base = super.resolve(manager);
            if (shell < 0 || base == null || sound == null) return base;
            String model = WorkshopMemory.model(getLocation().getPath());
            if (model.isEmpty()) return base;
            String original = model.equals("pipe_flow") ? "machine/workshop/pipe_flow" : "sfx_loop_" + model;
            if (!sound.getLocation().equals(ResourceLocation.fromNamespaceAndPath(Singularity_Iteration.MOD_ID, original)))
                return base;
            var options = manager.getSoundEvent(ResourceLocation.fromNamespaceAndPath(Singularity_Iteration.MOD_ID,
                "machine.memory." + model + "_" + shell));
            if (options == null) return base;
            var choice = options.getSound(random);
            if (choice == net.minecraft.client.sounds.SoundManager.EMPTY_SOUND) return base;
            // Respect packs replacing the original file at its existing path.
            var resources = Minecraft.getInstance().getResourceManager();
            var source = resources.getResource(sound.getPath());
            var variant = resources.getResource(choice.getPath());
            if (source.isPresent() && variant.isPresent()
                    && source.get().sourcePackId().equals(variant.get().sourcePackId())) sound = choice;
            return base;
        }

        int steps;
        Voice(Layer layer, String event, Vec3 p, float gain, boolean loop) {
            super(layer == Layer.PROCESS || layer == Layer.AMBIENT || layer == Layer.GRIND || layer == Layer.ROTOR
                ? SoundEvent.createVariableRangeEvent(ResourceLocation.fromNamespaceAndPath(Singularity_Iteration.MOD_ID, event))
                : EVENTS.get(layer), SoundSource.BLOCKS, RandomSource.create());
            skyline = layer == Layer.AMBIENT;
            point = p;
            x = p.x; y = p.y; z = p.z;
            volume = target = gain;
            looping = loop;
            attenuation = loop ? SoundInstance.Attenuation.NONE : SoundInstance.Attenuation.LINEAR;
        }
        void tune(float rate, boolean initial) {
            nextPitch = rate;
            if (initial) pitch = nextPitch;
            steps = pitch == nextPitch ? 0 : MachineSoundManager.SCAN_INTERVAL;
        }
        void end() { stop(); }
        void release() { target = 0; }
        @Override public void tick() {
            if (target == 0) {
                volume *= quickRelease ? .18f : .6f;
                if (volume < .004f) stop();
            } else {
                // Bridge every observer scan with a continuous ramp on the existing OpenAL voice.
                if (steps > 0) pitch += (nextPitch - pitch) / steps--;
                // Spatially merged exterior anchors move as banks enter or leave range.
                // Integrate the bed more slowly without delaying local transients or releases.
                volume += (target - volume) * (skyline ? .16f : .3f);
                double glide = skyline ? .15 : .35;
                x += (point.x - x) * glide;
                y += (point.y - y) * glide;
                z += (point.z - z) * glide;
            }
        }
    }
}
