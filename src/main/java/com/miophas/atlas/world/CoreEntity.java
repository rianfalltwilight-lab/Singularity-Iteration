// SPDX-License-Identifier: Apache-2.0
package com.miophas.atlas.world;

import com.miophas.atlas.Atlas;
import com.miophas.atlas.engine.build.Job;
import com.miophas.atlas.engine.geom.Kind;
import com.miophas.atlas.engine.geom.LongMap;
import com.miophas.atlas.engine.plan.Plan;
import com.miophas.atlas.engine.plan.Planner;
import com.miophas.atlas.engine.plant.FactoryPlant;
import com.miophas.atlas.engine.plant.Plant;
import com.miophas.atlas.engine.works.Work;
import com.miophas.atlas.net.Net;
import com.miophas.singularity_iteration.core.api.energy.facility.EnergyFacility;
import com.miophas.singularity_iteration.core.api.energy.facility.FacilitySpec;
import com.miophas.singularity_iteration.core.api.energy.facility.PortMode;
import com.miophas.singularity_iteration.core.api.multiblock.mega.MegaPlan;
import com.miophas.singularity_iteration.core.api.multiblock.mega.MegaSite;
import com.miophas.singularity_iteration.core.prefab.facility.FacilityControllerBlockEntity;
import com.miophas.singularity_iteration.core.prefab.state.StateIO;
import com.mojang.authlib.GameProfile;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.templates.FluidTank;
import net.neoforged.neoforge.items.IItemHandler;

/**
 * A building: its account, its site, its machine and its store. The engine does the thinking ({@link Plant}, {@link Job}); this class gives it
 * the world and tells others about it. What can be seen of a running machine is a handful of numbers, sent a few times a second.
 */
public final class CoreEntity extends FacilityControllerBlockEntity implements MenuProvider {
    /** Seconds in a tick. */
    private static final double DT = 0.05;
    /** How the blocks stand that make way for the machine. */
    private enum Way { SHUT, OPENING, OPEN, SHUTTING }
    /** Ticks between the word that a machine will open and the first block that makes way: by then its parts are in the picture. */
    private static final int WAIT = 8;
    private static final GameProfile NOBODY = new GameProfile(UUID.nameUUIDFromBytes("si_atlas:site".getBytes()), "[Atlas]");
    private static final ResourceKey<net.minecraft.world.level.storage.loot.LootTable> ORE = ResourceKey.create(Registries.LOOT_TABLE, Atlas.id("deep_ore"));
    public static final int TANK = 128_000;

    public final Work work; /** Only a freight station has one. */ final @org.jetbrains.annotations.Nullable Desk desk; /** Only a switchyard has them. */ final @org.jetbrains.annotations.Nullable Bays bays; /** Only the three works of water have it. */ final @org.jetbrains.annotations.Nullable Waters waters; private int layout; private Plans.Entry entry; private Plant plant; private Job job;
    public final Store store; private final FluidTank fuel = new FluidTank(TANK, s -> Fuels.of(s) > 0) { @Override protected void onContentsChanged() { setChanged(); } }, water = new FluidTank(TANK, s -> s.is(net.minecraft.tags.FluidTags.WATER)) { @Override protected void onContentsChanged() { setChanged(); } };
    /** What the country gives: heat of the rock, EU of brooks and rain. -1: nobody has looked yet. */ private double rock = -1, brook = -1, rain;
    private double open, heat, ore; private Way way = Way.SHUT, shown = Way.SHUT; private int cursor, clock, packet = -1; private boolean stands, sky = true, settled; private GameProfile owner = NOBODY; private CompoundTag savedJob; private final List<Map.Entry<String, Long>> savedOrders = new ArrayList<>();
    /** A block of an older size that has to go, and what was paid for it. */ private record Left(BlockPos at, Kind kind, int good, int amount) { }
    private final ArrayList<Left> leftovers = new ArrayList<>(); private long planned; private String told = ""; private float[] sent = new float[0]; private double fed; private long gates;

    public CoreEntity(BlockPos p, BlockState s) {
        super(Atlas.CORE_ENTITY.get(), p, s); work = ((CoreBlock) s.getBlock()).work; store = new Store(4_096, this::setChanged); desk = work.id().equals("hermes") ? new Desk(this) : null; bays = work.id().equals("argus") ? new Bays(this) : null; waters = List.of("achelous", "alpheus", "nereus").contains(work.id()) ? new Waters(this) : null; take(0);
    }
    private void take(int l) { layout = Math.clamp(l, 0, work.layouts().size() - 1); entry = Plans.of(work, layout); plant = work.plant(layout); job = new Job(entry.sheet()); store.limit(spec().holds()); if (plant instanceof FactoryPlant f) f.store = store; if (bays != null) bays.place(); gates = 0; }

    public Plans.Entry entry() { return entry; } public int layout() { return layout; } public Plant plant() { return plant; } public Job job() { return job; } public Specs spec() { return Specs.of(work.id(), layout); } GameProfile owner() { return owner; } void owner(GameProfile p) { owner = p; setChanged(); }
    Rotation turn() { return rotation(); }
    /** A player turns a port by hand. In a switchyard that turns its line, and the breaker opens first. True: this was done here. */
    boolean turned(PowerEntity p) { int i = bays == null || !stands || !(level instanceof ServerLevel l) ? -1 : bays.line(p.getBlockPos()); if (i < 0) return false; bays.order((ServerLevel) level, Bays.order(i, 0, 0)); setChanged(); return true; }
    /** The number of the line behind a port, from 1; 0: it has none. */
    int line(PowerEntity p) { return bays == null ? 0 : bays.line(p.getBlockPos()) + 1; }
    /** From the drawing to the world. */
    public BlockPos place(int x, int y, int z) { var h = entry.home(); return worldPosition.offset(new BlockPos(x - h.getX(), y - h.getY(), z - h.getZ()).rotate(rotation())); }
    private BlockPos world(BlockPos seen) { return worldPosition.offset(seen.rotate(rotation())); }
    boolean covers(BlockPos p) { var s = site(); if (s != null) return s.contains(p); return false; }
    /** Whether its blocks may stand open now. */
    boolean armed() { return way != Way.SHUT; }
    IItemHandler goods() { return store; } IFluidHandler fluids() { return work.id().equals("helios") ? water : waters != null ? waters.heavy : fuel; }
    /** What the ports push out by themselves: ore from the drill. A factory keeps its goods until somebody takes them. */
    boolean pushes() { return work.id().equals("prometheus") || work.id().equals("hyperion") || work.id().equals("nereus"); } /** A tank whose content they push out too. */ @org.jetbrains.annotations.Nullable FluidTank spills() { return waters == null || waters.heavy.isEmpty() ? null : waters.heavy; } /** Whether a hole at this place fills with water. */ boolean wet(BlockPos p) { return waters != null && waters.wet(p); } boolean product(String item) { return work.id().equals("nereus") ? item.equals(Waters.LITHIUM) : work.id().equals("hyperion") ? products.contains(item) : !item.startsWith(Atlas.ID + ":"); }

    // ---- the beam
    /** What the player wants from the beam, by the name of the recipe; empty: whatever target lies here. {@code beam}: energy that has hit the target and has not yet made a whole piece. */
    private String aim = ""; private double beam; private net.minecraft.world.item.crafting.RecipeHolder<Transmute> hits; private String target = ""; private java.util.Set<String> products = java.util.Set.of(); private int aimed = -1;
    private void aim(ServerLevel level) {
        if (aimed == store.version() && clock % 100 != 0) return; aimed = store.version(); hits = null; target = ""; var all = Transmute.all(level.getRecipeManager()); var keep = all.stream().filter(r -> r.id().toString().equals(aim)).findFirst().orElse(null); var out = new java.util.HashSet<String>();
        for (var r : all) { if (keep == null || !keep.value().from().test(r.value().to())) out.add(Store.key(r.value().to().getItem())); if (hits != null || keep != null && r != keep || keep == null && r.value().follows(all)) continue; for (var k : store.all().keySet()) if (r.value().from().test(new ItemStack(Store.item(k)))) { hits = r; target = k; break; } } products = out;
    }
    /** The beam meets the target: {@code eu} of it are used, or none when there is nothing to hit or no room for what comes of it. */
    private double hit(ServerLevel level, double eu) {
        aim(level); if (hits == null) return 0; var r = hits.value(); int n = r.to().getCount(); if (store.limit() - store.total() < n - 1) return 0; beam += eu;
        while (beam >= r.eu() && store.limit() - store.total() >= n - 1 && store.remove(target, 1) == 1) { store.add(Store.key(r.to().getItem()), n); beam -= r.eu(); } return eu;
    }

    @Override protected FacilitySpec facilitySpec() { return FacilitySpec.of(Atlas.id(work.id()), Specs.SITE); }
    @Override protected MegaPlan plan() { return entry.plan(); }

    // ---- one tick
    @Override protected void work(ServerLevel level, EnergyFacility facility, MegaSite site) {
        clock++; if (desk != null) desk.tick(level); if (waters != null) waters.tick(); var ground = new WorldGround(this, level);
        if (savedJob != null) { job.load(read(savedJob)); savedJob = null; } if (!settled) { settled = true; cursor = 0; if (way == Way.OPEN) way = Way.OPENING; if (!savedOrders.isEmpty() && plant instanceof FactoryPlant f) { for (var o : savedOrders) { var p = plan(level, o.getKey(), o.getValue()); if (p.ready()) f.shop.add(p); } savedOrders.clear(); } }
        boolean whole = true, sure = true; for (var z : site.zones()) if (!site.plan().zone(z.id()).optional()) { whole &= z.stands() || z.active(); sure &= z.active() || !z.stands(); } if (clock % 20 == 1) { facility.setCapacity(whole ? spec().capacity() : Specs.SITE); facility.setReserve(whole ? Specs.reserve(work.id(), spec()) : 0); ports(level, facility); sky = level.dimensionType().hasSkyLight() && level.canSeeSky(world(new BlockPos(0, entry.hi().getY() + 1, 0))); }
        if (whole != stands) { stands = whole; if (getBlockState().getValue(CoreBlock.STANDS) != whole) level.setBlock(worldPosition, getBlockState().setValue(CoreBlock.STANDS, whole), Block.UPDATE_CLIENTS); setChanged(); }
        // a machine that stands open is not built on; it folds first
        if (!leftovers.isEmpty()) { sweep(level, ground); setChanged(); }
        else if (way == Way.SHUT || way == Way.OPEN && job.mode() != Job.Mode.REMOVE) { var m = job.mode(); job.step(ground); if (m != Job.Mode.REST && m != Job.Mode.DONE) setChanged(); } else if (job.mode() == Job.Mode.REMOVE) plant.order(false);
        // while a part of the building is not loaded, or has not been looked at again after loading, nobody knows whether the machine may run: it stands still, and nothing is switched off for that
        if (sure) { if (bays != null) bays.tick(level, facility, clock); plant.step(new Here(level, facility, site)); if (waters != null) waters.after(level); unfold(level, whole); long g = gates(); if (g != gates) { gates = g; ports(level, facility); } } else if (waters != null) waters.away(level); tell(level);
        if (plant.opens() || open > 0) setChanged();
    }
    /** Takes away what an older size had and this one has not. Its worth counts for the new one as soon as it is gone, and only if it was still there. */
    private void sweep(ServerLevel level, WorldGround ground) {
        for (int i = leftovers.size() - 1, n = 64; i >= 0 && n > 0; i--) { var q = leftovers.get(i); if (!level.isLoaded(q.at)) continue; n--; leftovers.remove(i); if (level.getBlockState(q.at).getBlock() instanceof ModuleBlock m && m.kind == q.kind && ground.clear(q.at)) job.refund(q.good, q.amount); }
    }
    private void unfold(ServerLevel level, boolean whole) {
        double most = work.unfold(layout); if (most <= 0) return; boolean want = plant.opens() && (whole || open > 0) && job.mode() != Job.Mode.REMOVE || plant.opens() && open > 0;
        switch (way) {
            case SHUT -> { if (want && whole) { way = Way.OPENING; cursor = -WAIT; } }
            case OPENING -> { if (swing(level, true)) way = Way.OPEN; }
            case OPEN -> { open = Math.clamp(open + (want ? DT : -DT), 0, most); if (!want && open <= 0) { way = Way.SHUTTING; cursor = 0; } }
            case SHUTTING -> { if (swing(level, false)) way = Way.SHUT; }
        }
    }
    /** Lets the blocks make way, or brings them back, some in each tick. True when all are done. */
    private boolean swing(ServerLevel level, boolean to) { if (cursor < 0) { cursor++; return false; } for (int n = 0; n < 768 && cursor < entry.opens().size(); n++) swing(level, world(entry.opens().get(cursor++)), to); return cursor >= entry.opens().size(); }
    private static void swing(ServerLevel level, BlockPos p, boolean to) { if (!level.isLoaded(p)) return; var s = level.getBlockState(p); if (s.getBlock() instanceof ModuleBlock && s.getValue(ModuleBlock.OPEN) != to) level.setBlock(p, s.setValue(ModuleBlock.OPEN, to), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE); }

    /** Which ports the machine lets energy through, one bit for each. */
    private long gates() { long m = 0; for (int i = 0; i < Math.min(64, entry.powers().size()); i++) if (plant.gate(i)) m |= 1L << i; return plant.hungry() ? ~m : m; }
    /** Takes all energy ports that stand in the building or beside the core into the account, and sets them. */
    private void ports(ServerLevel level, EnergyFacility f) {
        var spec = spec(); long v = packet < 0 ? spec.packet() : voltage(packet); var mine = new ArrayList<PowerEntity>(); for (var p : Cores.ports(level)) if (!(p instanceof PistonEntity) && !p.isRemoved() && (covers(p.getBlockPos()) || p.getBlockPos().distManhattan(worldPosition) == 1 && !(Cores.at(level, p.getBlockPos()) instanceof CoreEntity c && c != this && c.covers(p.getBlockPos())))) mine.add(p);
        for (var p : mine) {
            var b = (PowerBlock) p.getBlockState().getBlock(); if (b.battery != spec.store()) { var s = Atlas.power(spec.store()).defaultBlockState().setValue(ModuleBlock.SIDE, p.getBlockState().getValue(ModuleBlock.SIDE)); level.setBlock(p.getBlockPos(), s, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE); continue; }
            if (p.facility() != f) f.connect(p); int i = entry.powers().indexOf(p.getBlockPos().subtract(worldPosition).rotate(back())); p.core = this; int line = bays == null || !stands ? -1 : bays.line(p.getBlockPos()); if (line >= 0) { bays.set(p, line); continue; } boolean gives = spec.give() > 0, takes = spec.take() > 0, hungry = plant.hungry();
            var mode = !stands || i < 0 || hungry ? PortMode.IN : !plant.gate(i) ? PortMode.CLOSED : spec.store() ? PortMode.BOTH : gives && takes ? i % 3 == 0 ? PortMode.IN : PortMode.OUT : gives ? PortMode.OUT : PortMode.IN; p.set(mode, v, stands ? spec.give() : 0, stands ? Math.max(spec.take(), i < 0 || hungry ? Specs.SITE_TAKE : 0) : Specs.SITE_TAKE);
        }
    }
    private Rotation back() { return switch (rotation()) { case CLOCKWISE_90 -> Rotation.COUNTERCLOCKWISE_90; case COUNTERCLOCKWISE_90 -> Rotation.CLOCKWISE_90; default -> rotation(); }; }
    public static long voltage(int i) { return i >= 13 ? Integer.MAX_VALUE : 32L << 2 * i; }

    /** What the machine finds around it. */
    private final class Here implements com.miophas.atlas.engine.plant.Site {
        final ServerLevel level; final EnergyFacility f; final MegaSite site;
        Here(ServerLevel level, EnergyFacility f, MegaSite site) { this.level = level; this.f = f; this.site = site; }
        @Override public long stored() { return f.stored(); } @Override public long capacity() { return f.capacity(); }
        @Override public long consume(long eu) { return eu <= 0 ? 0 : f.consume(worldPosition, eu, false); } @Override public long generate(long eu) { return eu <= 0 ? 0 : f.generate(worldPosition, eu, false); }
        @Override public long delivered() { return (long) f.lastTick().delivered(); } @Override public boolean wantsMore() { return f.wantsMore(); }
        @Override public boolean zone(String id) { var z = site.zone(id); return z != null && (z.active() || z.stands()) && way != Way.SHUTTING; } @Override public boolean ready() { return open >= work.unfold(layout); }
        @Override public double take(String s, double n) {
            if (s.equals("water")) { heat += n; int mb = (int) Math.min(heat, water.getFluidAmount()); water.drain(mb, IFluidHandler.FluidAction.EXECUTE); double short_ = Math.max(0, heat - mb - 1); heat = Math.min(1, heat - mb); return Math.max(0, n - short_); }
            if (!s.equals("fuel")) return 0; double worth = Fuels.of(fuel.getFluid()) * spec().fuel(); if (worth <= 0 && fed < n) { double got = fed; fed = 0; return got; }
            if (fed < n) { int mb = Math.min(fuel.getFluidAmount(), (int) Math.ceil((n - fed) / worth)); fuel.drain(mb, IFluidHandler.FluidAction.EXECUTE); fed += mb * worth; } double got = Math.min(fed, n); fed -= got; return got;
        }
        @Override public double give(String s, double n) { if (s.equals("beam")) return hit(level, n); if (waters != null) return waters.give(s, n); ore += n; if (ore >= 1 && store.total() < store.limit()) { var table = level.getServer().reloadableRegistries().getLootTable(ORE); var with = new LootParams.Builder(level).create(LootContextParamSets.EMPTY); for (int i = 0; i < 64 && ore >= 1; i++, ore--) for (var t : table.getRandomItems(with)) store.add(Store.key(t.getItem()), t.getCount()); } double over = Math.max(0, ore - 64); ore = Math.min(ore, 64); return n - Math.min(n, over); }
        @Override public float[] sun() { return CoreEntity.sun(level, quarters(), 1); }
        @Override public com.miophas.atlas.engine.plant.Freight freight() { return desk; }
        @Override public com.miophas.atlas.engine.plant.Feeders feeders() { return bays; }
        @Override public double ground() { if (clock % 600 == 1 || rock < 0) { double g = Terrain.rock(level, worldPosition); rock = Double.isNaN(g) ? rock < 0 ? 0.8 : rock : g; } return rock; }
        @Override public double inflow() { if (clock % 200 == 1 || brook < 0) { var top = CoreEntity.this.place(0, entry.hi().getY() + entry.home().getY(), 0); brook = Terrain.brook(level, top); rain = Terrain.rain(level, top); } return brook + rain; }
        @Override public double stream() { return waters == null ? 0 : waters.stream(level); }
        @Override public com.miophas.atlas.engine.plant.River river() { return waters == null ? null : waters.river(level); }
        @Override public double tide() { return waters == null ? 0 : waters.tide(level); } @Override public double waves() { return waters == null ? 0 : waters.waves(level); } @Override public double sea() { return waters == null ? 1 : waters.sea(level); }
        @Override public double daylight() { return sky ? 1 - 0.85 * level.getRainLevel(1) : 0; }
    }
    public int quarters() { return CoreBlock.quarters(getBlockState().getValue(CoreBlock.FACING)); }
    /** The way to the sun in the directions of the drawing. */
    public static float[] sun(net.minecraft.world.level.Level l, int quarters, float part) { double a = l.getTimeOfDay(part) * 2 * Math.PI; float x = (float) -Math.sin(a), y = (float) Math.cos(a), z = 0; for (int i = 0; i < quarters; i++) { float t = x; x = z; z = -t; } return new float[]{x, y, z}; }

    // ---- telling others
    private void tell(ServerLevel level) {
        boolean other = way != shown; if (clock % 4 != 0 && !other) return; shown = way; var v = new float[plant.channels().size()]; plant.read(v); boolean moved = v.length != sent.length || other || clock % 40 == 0; for (int i = 0; i < v.length && !moved; i++) moved = Math.abs(v[i] - sent[i]) > 1e-4f * Math.max(1, Math.abs(v[i])); boolean turning = way == Way.OPENING || way == Way.SHUTTING || way == Way.OPEN && open < work.unfold(layout); if (!moved && !turning && job.at() < 0) return;
        sent = v; int at = job.at(); Net.near(level, worldPosition, new Net.Pulse(worldPosition, layout, (float) open, (byte) way.ordinal(), turning ? plant.opens() ? 1 : -1 : 0, zones(), asked(), v, at < 0 || job.paused() ? Long.MIN_VALUE : LongMap.key(entry.sheet().x[at], entry.sheet().y[at], entry.sheet().z[at])));
    }
    private int zones() { int m = 0, i = 0; var s = site(); if (s != null) for (var z : entry.drawing().zones) { if (s.isActive(z.id())) m |= 1 << i; i++; } return m; }
    private int asked() { int m = 0, i = 0; for (var z : entry.drawing().zones) { if (!z.optional() || job.chosen(i)) m |= 1 << i; i++; } return m; }
    /** What the window shows. */
    public CompoundTag report(ServerLevel level, int seenStore) {
        var t = new CompoundTag(); var f = facility(); if (f == null) return t; var flow = f.average(); t.putLong("stored", f.stored()); t.putLong("capacity", f.capacity()); t.putDouble("made", flow.generated()); t.putDouble("used", flow.consumed()); t.putDouble("out", flow.delivered()); t.putDouble("in", flow.received());
        t.putString("phase", plant.phase()); t.putString("holdup", plant.holdup().equals("target") && store.total() >= store.limit() || desk != null && desk.full() ? "full" : plant.holdup()); if (desk != null) desk.report(t); if (bays != null) bays.report(t); if (waters != null) waters.report(level, t); if (plant instanceof com.miophas.atlas.engine.plant.GeoPlant g) { t.putDouble("ground", rock); t.putDouble("rock", g.rock()); } if (work.id().equals("tethys")) { t.putDouble("brook", Math.max(0, brook)); t.putDouble("rain", rain); } if (work.id().equals("hyperion")) { aim(level); t.putString("aim", aim); t.putString("hits", hits == null ? "" : hits.id().toString()); t.putDouble("beam", hits == null ? 0 : Math.clamp(beam / hits.value().eu(), 0, 1)); } t.putBoolean("run", plant.ordered()); t.putBoolean("whole", stands); t.putDouble("open", work.unfold(layout) > 0 ? open / work.unfold(layout) : 1); t.putInt("layout", layout); t.putLong("volt", packet < 0 ? spec().packet() : voltage(packet)); t.putInt("ports", f.ports().size());
        if (spec().fuel() > 0) { t.putInt("tank", fuel.getFluidAmount()); t.putString("liquid", fuel.getFluid().isEmpty() ? "" : fuel.getFluid().getDescriptionId()); } if (work.id().equals("helios")) { t.putInt("tank", water.getFluidAmount()); t.putString("liquid", "block.minecraft.water"); }
        t.putString("job", job.mode().name()); t.putBoolean("paused", job.paused()); t.putDouble("done", job.progress()); t.putString("why", job.why()); var w = job.where(); if (w != null) { var p = place(w[0], w[1], w[2]); t.putIntArray("where", new int[]{p.getX(), p.getY(), p.getZ()}); }
        var s = job.survey(); if (s.complete) { t.putIntArray("survey", new int[]{s.free, s.right, s.soft, s.earth, s.foreign, s.away, s.denied}); } var zones = new ListTag(); int i = 0; var site = site(); for (var z : entry.drawing().zones) { var q = new CompoundTag(); q.putString("id", z.id()); q.putBoolean("optional", z.optional()); q.putBoolean("chosen", job.chosen(i++)); var r = site == null ? null : site.zone(z.id()); q.putDouble("good", r == null ? 0 : r.progress()); zones.add(q); } t.put("zones", zones);
        var bill = new CompoundTag(); entry.sheet().bill(z -> job.chosen(entry.drawing().zone(z))).forEach((k, n) -> bill.putLong(k.indexOf(':') < 0 ? Atlas.ID + ":" + k : k, n)); t.put("bill", bill); t.putLong("limit", store.limit()); t.putLong("total", store.total()); t.putInt("store", store.version()); if (seenStore != store.version()) t.put("goods", store.save());
        if (plant instanceof FactoryPlant q) { var l = new ListTag(); for (var o : q.shop.orders()) { var e = new CompoundTag(); e.putInt("id", o.id); e.putString("item", o.plan.item()); e.putLong("count", o.plan.count()); e.putDouble("done", o.progress()); l.add(e); } t.put("orders", l); var b = new ListTag(); for (var x : q.shop.stations) { var e = new CompoundTag(); e.putString("makes", x.makes()); e.putDouble("done", x.progress()); b.add(e); } t.put("stations", b); }
        return t;
    }
    private Plan plan(ServerLevel level, String item, long n) { return new Planner(Books.of(level), 20_000).plan(item, n, new HashMap<>(store.all())); }

    /** What a player asks for in the window. */
    public void order(ServerPlayer who, Net.Order o) {
        if (!(level instanceof ServerLevel l)) return; var m = job.mode();
        switch (o.what()) {
            case "run" -> plant.order(o.number() > 0); case "trip" -> plant.trip();
            case "look" -> job.look(); case "build" -> job.build(o.number() > 0); case "pause" -> job.pause(!job.paused()); case "repair" -> { if (m == Job.Mode.DONE) job.repair(); else job.build(false); }
            case "remove" -> { plant.order(false); job.remove(); } case "zone" -> { int z = (int) o.number(); if (z >= 0 && z < entry.sheet().sections.size()) job.choose(z, !job.chosen(z)); }
            case "volt" -> { packet = Math.clamp((int) o.number(), 0, 13); if (facility() != null) ports(l, facility()); } case "layout" -> layout(who, l, (int) o.number());
            case "take" -> { var i = Store.item(o.text()); int n = (int) Math.min(o.number(), Math.min(i.getDefaultMaxStackSize(), store.has(o.text()))); if (n > 0) { var s = new ItemStack(i, (int) store.remove(o.text(), n)); who.getInventory().add(s); if (!s.isEmpty()) store.add(o.text(), s.getCount()); } }
            case "plan", "make" -> { if (plant instanceof FactoryPlant f && l.getGameTime() - planned >= 4) { planned = l.getGameTime(); long n = Math.clamp(o.number(), 1, 1_000_000); var p = plan(l, o.text(), n); var t = new CompoundTag(); t.putString("item", o.text()); t.putLong("count", n); t.putBoolean("ready", p.ready()); t.putBoolean("large", p.tooLarge()); t.putDouble("eu", p.eu()); t.putInt("steps", p.jobs().size()); var a = new CompoundTag(); p.missing().forEach(a::putLong); t.put("missing", a); var b = new CompoundTag(); p.takes().forEach(b::putLong); t.put("takes", b); if (o.what().equals("make") && p.ready() && f.shop.orders().size() < 32) { f.shop.add(p); t.putBoolean("begun", true); } Net.to(who, new Net.Report(worldPosition, "plan", t)); } }
            case "aim" -> { if (work.id().equals("hyperion") && (o.text().isEmpty() || Transmute.all(l.getRecipeManager()).stream().anyMatch(r -> r.id().toString().equals(o.text())))) { aim = o.text(); aimed = -1; } }
            case "want" -> { if (desk != null && Store.item(o.text()) != net.minecraft.world.item.Items.AIR) desk.want(o.text(), Math.clamp(o.number(), 0, store.limit())); }
            case "line" -> { if (bays != null) { bays.order(l, o.number()); if (facility() != null) ports(l, facility()); } }
            case "cancel" -> { if (plant instanceof FactoryPlant f) f.shop.cancel((int) o.number(), store); }
            default -> { }
        }
        setChanged();
    }
    /** Another size. What stands and fits stays; what the old one had and the new one has not is taken away, and its worth goes into the new one. */
    private void layout(ServerPlayer who, ServerLevel l, int to) {
        if (to == layout || to < 0 || to >= work.layouts().size()) return; var m = job.mode(); if (way != Way.SHUT || plant.opens() || m != Job.Mode.REST && m != Job.Mode.DONE) { who.displayClientMessage(Component.translatable("si_atlas.layout.busy"), true); return; }
        if (!job.audit(new WorldGround(this, l))) { who.displayClientMessage(Component.translatable("si_atlas.layout.away"), true); return; }
        var old = entry.sheet(); var was = job; var h = entry.home(); take(to); var d = entry.home().subtract(h); int[] go = job.adopt(was, d.getX(), d.getY(), d.getZ());
        for (int i : go) leftovers.add(new Left(world(new BlockPos(old.x[i], old.y[i], old.z[i]).subtract(h)), Kind.ALL[old.what[i] & 255], old.good[i], old.amount[i])); if (job.mode() == Job.Mode.REST) job.look(); setChanged(); sent = new float[0];
    }

    public boolean whole() { return stands; } public double seconds() { return work.unfold(layout); } public double unfolded() { double m = seconds(); return m <= 0 ? stands ? 1 : 0 : open / m; } public void order(boolean on) { plant.order(on); setChanged(); }
    /** All that moves, as one box in the world. */
    public net.minecraft.world.phys.AABB moving() { return entry.opens().isEmpty() ? null : entry.opens().stream().map(p -> new net.minecraft.world.phys.AABB(world(p))).reduce(net.minecraft.world.phys.AABB::minmax).orElse(null); }

    /** A tunnel in the rock from a dam to the wheels below it. {@code done}: how much of it is bored, from the wheels on; {@code load}: how much of what it can carry runs in it. */
    public record Tunnel(BlockPos dam, BlockPos wheels, double done, double load) { }
    public @org.jetbrains.annotations.Nullable Tunnel tunnel() { return waters == null ? null : waters.tunnel(); }

    // ---- window, saving, leaving
    public void show(Player who) { if (who instanceof ServerPlayer s) { s.openMenu(this, b -> b.writeBlockPos(worldPosition)); Net.to(s, new Net.Report(worldPosition, "all", report(s.serverLevel(), -1))); } }
    @Override public Component getDisplayName() { return Component.translatable("si_atlas.name." + work.id()); }
    @Override public AbstractContainerMenu createMenu(int id, Inventory inv, Player who) { return new CoreMenu(id, inv, this); }

    private static CompoundTag write(Job.State s) { var t = new CompoundTag(); t.putString("mode", s.mode()); t.putBoolean("paused", s.paused()); t.putBoolean("earth", s.earth()); t.putInt("cells", s.cells()); t.putLongArray("paid", s.paid()); t.putLongArray("parts", s.parts()); t.putLongArray("chosen", s.chosen()); t.putLongArray("credit", s.credit()); t.putLongArray("spent", s.spent()); t.putLongArray("stood", s.stood()); t.putIntArray("front", s.front()); return t; }
    private static Job.State read(CompoundTag t) { return new Job.State(t.getString("mode").isEmpty() ? "REST" : t.getString("mode"), t.getBoolean("paused"), t.getBoolean("earth"), t.getInt("cells"), t.getLongArray("paid"), t.getLongArray("parts"), t.getLongArray("chosen"), t.getLongArray("credit"), t.getLongArray("spent"), t.getLongArray("stood"), t.getIntArray("front")); }
    @Override protected void state(StateIO s) {
        super.state(s); int l = s.io("layout", layout, StateIO.SYNC); if (s.loading() && l != layout) take(l); if (s.receiving() || s.sending()) return;
        packet = s.io("volt", packet); open = s.io("open", open); way = s.io("way", way); ore = s.io("ore", ore); beam = s.opt("beam", beam, 0.0); aim = s.opt("aim", aim, ""); heat = s.io("water_due", heat); rock = s.opt("rock", rock, -1.0); fed = s.io("fuel_due", fed); stands = s.io("stands", stands);
        String name = s.opt("owner_name", owner.getName(), NOBODY.getName()); var id = s.opt("owner", owner.getId()); if (s.loading()) { owner = id == null || id.equals(NOBODY.getId()) ? NOBODY : new GameProfile(id, name); settled = false; }
        s.part("plant", () -> { var t = new CompoundTag(); var m = new HashMap<String, Double>(); plant.save(m); m.forEach(t::putDouble); return t; }, t -> { var m = new HashMap<String, Double>(); for (var k : t.getAllKeys()) m.put(k, t.getDouble(k)); plant.load(m); });
        s.part("job", () -> savedJob != null ? savedJob : write(job.save()), t -> savedJob = t); s.tank("fuel", fuel); s.tank("water", water);
        // what lies on a work table goes into the saved store and its order begins again: nothing is lost and nothing is there twice
        s.part("goods", () -> { var t = store.save(); if (plant instanceof FactoryPlant f) for (var h : f.shop.held()) h.forEach((k, n) -> t.putLong(k, t.getLong(k) + n)); return t; }, store::load);
        s.part("orders", () -> { var t = new CompoundTag(); var a = new ListTag(); if (plant instanceof FactoryPlant f) for (var o : f.shop.orders()) { var e = new CompoundTag(); e.putString("item", o.plan.item()); e.putLong("n", o.left()); a.add(e); } for (var o : savedOrders) { var e = new CompoundTag(); e.putString("item", o.getKey()); e.putLong("n", o.getValue()); a.add(e); } t.put("all", a); return t; }, t -> { savedOrders.clear(); for (var e : t.getList("all", Tag.TAG_COMPOUND)) savedOrders.add(Map.entry(((CompoundTag) e).getString("item"), ((CompoundTag) e).getLong("n"))); });
        if (desk != null) s.part("freight", desk::save, desk::load); if (bays != null) s.part("bays", bays::save, bays::load); if (waters != null) s.part("waters", waters::save, waters::load);
        s.part("left", () -> { var t = new CompoundTag(); t.putLongArray("all", leftovers.stream().mapToLong(q -> q.at.asLong()).toArray()); t.putIntArray("worth", leftovers.stream().mapToInt(q -> q.kind.ordinal() | q.good << 8 | q.amount << 16).toArray()); return t; }, t -> { leftovers.clear(); var p = t.getLongArray("all"); var w = t.getIntArray("worth"); for (int i = 0; i < Math.min(p.length, w.length); i++) leftovers.add(new Left(BlockPos.of(p[i]), Kind.ALL[w[i] & 255], w[i] >> 8 & 255, w[i] >>> 16)); });
    }
    @Override public void onLoad() { super.onLoad(); if (level instanceof ServerLevel l) Cores.add(l, this); }
    @Override public void setRemoved() { if (level instanceof ServerLevel l) Cores.remove(l, this); if (desk != null) desk.left(); if (waters != null && level instanceof ServerLevel l) waters.away(l); if (gone != null) gone.run(); super.setRemoved(); }
    /** The core is taken away: the building closes, and the core keeps what was in its store, its tanks and its account. */
    void leave(ServerLevel l) {
        for (var p : entry.opens()) swing(l, world(p), false); way = Way.SHUT; open = 0; if (desk != null) desk.retire(); if (waters != null) waters.gone(l); var account = facility(); if (account != null) for (var p : List.copyOf(account.ports())) account.disconnect(p);
        if (savedJob != null) { job.load(read(savedJob)); savedJob = null; } var back = store.save(); job.hand().forEach((k, n) -> { var i = WorldGround.item(k); back.putLong(i, back.getLong(i) + n); }); store.load(back); var s = new ItemStack(getBlockState().getBlock()); var all = saveWithoutMetadata(l.registryAccess()); var t = new CompoundTag(); for (var k : List.of("facility", "layout", "fuel", "water", "goods", "freight", "bays", "waters")) if (all.contains(k)) t.put(k, all.get(k));
        var f = facility(); if (store.total() > 0 || !fuel.isEmpty() || !water.isEmpty() || waters != null && !waters.heavy.isEmpty() || f != null && f.stored() > 0) BlockItem.setBlockEntityData(s, getType(), t); Block.popResource(l, worldPosition, s);
    }

    // ---- on the other side: what the picture needs
    public Net.Pulse pulse; public long pulsed; public Object scene; public Runnable gone;
    public void hear(Net.Pulse p) { if (p.layout() != layout) { layout = p.layout(); entry = Plans.of(work, layout); } pulse = p; pulsed = level == null ? 0 : level.getGameTime(); if (Ticks.heard != null) Ticks.heard.accept(this); }
    void clientTick() { if (Ticks.client != null) Ticks.client.accept(this); }
    /** The client hangs its picture in here, so that no class of it is needed on a server. */
    public static final class Ticks { public static java.util.function.Consumer<CoreEntity> client, heard; private Ticks() { } }
}
