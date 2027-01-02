// SPDX-License-Identifier: Apache-2.0
package com.miophas.atlas.client;

import com.miophas.atlas.engine.works.Argus;
import com.miophas.atlas.world.CoreEntity;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.Vec3;

/** What a building sounds like. All sounds are those of the main mod; each follows one number of the plant, so a rotor that runs down is heard to run down. */
final class Voices {
    /** {@code low}, {@code high}: the pitch at rest and at full. */
    private record Voice(String sound, String channel, float volume, float low, float high) { }
    private static final Map<String, List<Voice>> ALL = new java.util.HashMap<>(Map.of(
        "array", List.of(new Voice("machine.steam.rotor", "spin", 0.9f, 0.5f, 1.25f), new Voice("machine.power.winding", "level", 0.35f, 0.8f, 1)),
        "combine", List.of(new Voice("machine.steam.rotor", "gas", 1.3f, 0.5f, 1.15f), new Voice("machine.steam.rotor", "steam", 0.9f, 0.5f, 0.9f), new Voice("machine.steam.rotor", "gas2", 1.3f, 0.5f, 1.12f), new Voice("machine.boiler.fire", "flame", 1, 0.8f, 1), new Voice("machine.power.alternator", "load", 0.6f, 0.9f, 1)),
        "garden", List.of(new Voice("machine.steam.rotor", "spin", 1, 0.5f, 1.05f), new Voice("machine.boiler.water", "heat", 0.5f, 0.8f, 1)),
        "pillar", List.of(new Voice("machine.power.winding", "lift", 1, 0.7f, 1), new Voice("machine.power.induction", "fall", 1, 0.7f, 1)),
        "prometheus", List.of(new Voice("machine.drill.deep", "turn", 1.4f, 0.6f, 0.95f), new Voice("machine.drill.motor", "drive", 0.8f, 0.7f, 1), new Voice("machine.pump.motor", "pump", 0.6f, 0.7f, 0.9f)),
        "daedalus", List.of(new Voice("machine.workshop.belt", "belt", 0.9f, 0.8f, 1), new Voice("machine.workshop.spindle", "busy0", 0.5f, 0.9f, 1.05f), new Voice("machine.workshop.plasma", "busy3", 0.5f, 0.9f, 1.05f)),
        "hyperion", List.of(new Voice("machine.fusion.magnet", "field", 1.3f, 0.7f, 1.25f), new Voice("machine.power.transfer", "power", 0.9f, 0.7f, 1.1f), new Voice("machine.steam.rotor", "wheel", 0.5f, 0.5f, 0.8f), new Voice("machine.reactor.pump", "heat", 0.6f, 0.7f, 0.9f)),
        "helios", List.of(new Voice("machine.fusion.magnet", "field", 1.5f, 0.6f, 1), new Voice("machine.fusion.plasma", "radius", 2.5f, 0.5f, 0.8f), new Voice("machine.steam.rotor", "hall0", 1.2f, 0.5f, 1), new Voice("machine.power.transfer", "charge", 1.2f, 0.6f, 1.2f), new Voice("machine.reactor.pump", "basin", 0.8f, 0.7f, 0.9f))));
    static {
        ALL.put("vulcan", List.of(new Voice("machine.steam.rotor", "spin", 1, 0.5f, 1), new Voice("machine.boiler.water", "flow", 0.8f, 0.6f, 0.9f), new Voice("machine.reactor.pump", "fan", 0.5f, 0.6f, 0.8f)));
        ALL.put("hermes", List.of(new Voice("machine.fusion.magnet", "field", 1.3f, 0.7f, 1.35f), new Voice("machine.workshop.belt", "move", 0.9f, 0.7f, 0.9f), new Voice("machine.steam.rotor", "wheel", 0.5f, 0.5f, 0.9f)));
        ALL.put("argus", List.of(new Voice("machine.power.induction", "load", 1, 0.7f, 1), new Voice("machine.power.transfer", "load", 0.5f, 0.6f, 0.9f)));
        ALL.put("volta", List.of(new Voice("machine.power.winding", "lift", 0.8f, 0.7f, 1), new Voice("machine.power.induction", "fall", 0.8f, 0.7f, 1), new Voice("machine.reactor.pump", "heat", 0.5f, 0.6f, 0.8f)));
        ALL.put("achelous", List.of(new Voice("machine.power.water", "gate", 1.6f, 0.5f, 0.8f), new Voice("machine.power.water", "drain", 1, 0.6f, 0.9f)));
        ALL.put("alpheus", List.of(new Voice("machine.steam.rotor", "spin0", 1.1f, 0.4f, 0.8f), new Voice("machine.power.water", "jet0", 1.3f, 0.7f, 1.1f), new Voice("machine.steam.rotor", "spin2", 0.8f, 0.4f, 0.78f), new Voice("machine.power.alternator", "spin0", 0.5f, 0.7f, 0.9f)));
        ALL.put("nereus", List.of(new Voice("machine.steam.rotor", "turn", 1, 0.35f, 0.6f), new Voice("machine.power.water", "waves", 0.8f, 0.6f, 0.9f), new Voice("machine.pump.motor", "tower", 0.5f, 0.7f, 0.9f), new Voice("machine.boiler.water", "wash0", 0.6f, 0.9f, 1.1f)));
        ALL.put("tethys", List.of(new Voice("machine.pump.motor", "lift", 1, 0.6f, 0.9f), new Voice("machine.steam.rotor", "fall", 1, 0.5f, 0.8f), new Voice("machine.power.water", "low", 0.5f, 0.8f, 0.8f)));
    }

    private final Scene scene; private final List<Loop> playing = new ArrayList<>(); private int clock; private byte way = -1; private String phase = ""; private long site = Long.MIN_VALUE; private float flash = Float.NaN;
    Voices(Scene s) { scene = s; }
    private static SoundEvent event(String name) { return BuiltInRegistries.SOUND_EVENT.getOptional(ResourceLocation.fromNamespaceAndPath("mio_icif", name)).orElse(null); }
    /** The nearest place of the building to the listener: who stands in it hears it at full. */
    private Vec3 near() { var p = Minecraft.getInstance().player; var b = scene.inner; if (p == null) return b.getCenter(); var e = p.getEyePosition(); return new Vec3(Math.clamp(e.x, b.minX, b.maxX), Math.clamp(e.y, b.minY, b.maxY), Math.clamp(e.z, b.minZ, b.maxZ)); }
    private void once(String name, float volume, float pitch, Vec3 at) { var s = event(name); if (s != null) Minecraft.getInstance().getSoundManager().play(new SimpleSoundInstance(s, SoundSource.BLOCKS, volume, pitch, RandomSource.create(), at.x, at.y, at.z)); }

    void tick() {
        var p = scene.core.pulse; if (p == null) return; var mc = Minecraft.getInstance(); if (mc.player == null) return;
        // the ignition is heard as far as it is seen, also by who looks away; what was before this player came is not news
        float f = scene.sent("flash"); if (f < flash - 20 && f < 3) once("progress.fusion_ignition", 6, 0.7f, near()); flash = f; boolean far = near().distanceToSqr(mc.player.getEyePosition()) > 64 * 64;
        if (++clock % 10 == 0 && !far) for (var v : ALL.getOrDefault(scene.core.work.id(), List.of())) { if (scene.part(v.channel) < 0.02 || playing.stream().anyMatch(l -> l.voice == v && !l.isStopped())) continue; var s = event(v.sound); if (s == null) continue; var l = new Loop(s, v); playing.add(l); mc.getSoundManager().play(l); }
        playing.removeIf(Loop::isStopped); if (far) return; if (way >= 0 && p.way() != way) { if (p.way() == 1) once("power.warm", 2, 0.8f, near()); if (p.way() == 3) once("power.fold", 2, 0.8f, near()); } way = p.way();
        // a capsule leaves
        if (scene.core.work.id().equals("hermes")) { int s = (int) scene.sent("phase"); if (s == 4 && state == 3) once("armory.launch", 3, 0.6f, near()); state = s; }
        // a breaker: the blow when its arms meet, the crack when they part under load; no more than one of each in a tick
        if (scene.core.work.id().equals("argus")) { int on = 0, cut = 0; for (int i = 0; i < Argus.lines(scene.core.layout()); i++) { if (scene.sent("arm" + i) >= 1) on |= 1 << i; if (scene.sent("spark" + i) > 0.05) cut |= 1 << i; } var spots = scene.entry.drawing().spots("port"); int a = on & ~closed, b = cut & ~sparks; if (way >= 0 && a != 0 && known) once("armory.latch", 1.8f, 0.5f, at(spots.get(Integer.numberOfTrailingZeros(a)))); if (b != 0 && known) once("machine.workshop.plasma", 1.6f, 1.4f, at(spots.get(Integer.numberOfTrailingZeros(b)))); closed = on; sparks = cut; known = true; }
        steam(mc.level); // locks that catch, one after the other, while the machine unfolds
        if (p.way() == 2 && p.to() != 0 && clock % 14 == 0) once("armory.latch", 1.4f, 0.55f + 0.1f * (clock / 14 % 3), near());
        if (p.site() != site) { if (p.site() != Long.MIN_VALUE && clock % 3 == 0) once("blueprint.place", 0.5f, 0.9f + 0.2f * (float) Math.random(), scene.drone()); site = p.site(); }
    }
    private int closed, sparks; private boolean known; private Vec3 at(com.miophas.atlas.engine.geom.Drawing.Spot q) { var v = scene.turn.transformPosition(q.x(), q.y(), q.z(), new org.joml.Vector3f()); var o = scene.core.getBlockPos(); return new Vec3(o.getX() + v.x, o.getY() + v.y, o.getZ() + v.z); }
    private int state; private final java.util.Random chance = new java.util.Random();
    /** White steam out of a cooling tower, as much as the machine makes. */
    private void steam(net.minecraft.client.multiplayer.ClientLevel l) {
        double much = scene.part("steam"); if (l == null || much < 0.05 || !scene.core.work.id().equals("vulcan")) return; for (var q : scene.entry.drawing().spots) if (q.kind().equals("steam")) for (int i = 0; i < 2; i++) if (chance.nextDouble() < much) { var at = scene.turn.transformPosition(q.x() + (chance.nextFloat() - 0.5f) * 6, q.y(), q.z() + (chance.nextFloat() - 0.5f) * 6, new org.joml.Vector3f()); var o = scene.core.getBlockPos(); l.addAlwaysVisibleParticle(net.minecraft.core.particles.ParticleTypes.CLOUD, true, o.getX() + at.x, o.getY() + at.y, o.getZ() + at.z, 0.02, 0.25 + 0.15 * chance.nextDouble(), 0); }
    }
    void stop() { playing.forEach(Loop::end); playing.clear(); }

    private final class Loop extends AbstractTickableSoundInstance {
        final Voice voice; private float now;
        Loop(SoundEvent s, Voice v) { super(s, SoundSource.BLOCKS, RandomSource.create()); voice = v; looping = true; delay = 0; attenuation = SoundInstance.Attenuation.LINEAR; volume = 0.001f; tick(); }
        void end() { stop(); }
        @Override public boolean canStartSilent() { return true; }
        @Override public void tick() { float to = (float) scene.part(voice.channel); now += (to - now) * 0.15f; if (now < 0.01f && to < 0.01f || scene.closed()) { stop(); return; } volume = voice.volume * (0.25f + 0.75f * now) * Math.min(1, now * 8); pitch = voice.low + (voice.high - voice.low) * now; var at = near(); x = at.x; y = at.y; z = at.z; }
    }
}
