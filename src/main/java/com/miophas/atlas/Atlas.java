// SPDX-License-Identifier: Apache-2.0
package com.miophas.atlas;

import com.miophas.atlas.engine.build.Good;
import com.miophas.atlas.engine.geom.Kind;
import com.miophas.atlas.engine.works.Works;
import com.miophas.atlas.net.Net;
import com.miophas.atlas.world.Transmute;
import com.miophas.atlas.world.CoreBlock;
import com.miophas.atlas.world.CoreEntity;
import com.miophas.atlas.world.CoreMenu;
import com.miophas.atlas.world.ModuleBlock;
import com.miophas.atlas.world.PistonBlock;
import com.miophas.atlas.world.PistonEntity;
import com.miophas.atlas.world.PortBlock;
import com.miophas.atlas.world.PowerBlock;
import com.miophas.atlas.world.PowerEntity;
import com.miophas.singularity_iteration.core.api.energy.EnergyNodeProfile;
import com.miophas.singularity_iteration.core.api.energy.EnergyNodeRegistry;
import com.miophas.singularity_iteration.core.platform.neoforge.CoreCapabilityRegistration;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.common.extensions.IMenuTypeExtension;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/** PROJECT ATLAS: large machines that are built of whole blocks, and that unfold out of them when they run. */
@Mod(Atlas.ID)
public final class Atlas {
    public static final String ID = "si_atlas";
    public static ResourceLocation id(String path) { return ResourceLocation.fromNamespaceAndPath(ID, path); }
    /** Ground that a site may take away when its owner has allowed it. */
    public static final TagKey<Block> NATURAL = TagKey.create(Registries.BLOCK, id("natural"));

    private static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(ID); private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(ID);
    private static final DeferredRegister<BlockEntityType<?>> ENTITIES = DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, ID); private static final DeferredRegister<MenuType<?>> MENUS = DeferredRegister.create(Registries.MENU, ID); private static final DeferredRegister<CreativeModeTab> TABS = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, ID);

    private static final Map<Kind, DeferredBlock<? extends ModuleBlock>> MODULES = new EnumMap<>(Kind.class); private static final List<DeferredItem<?>> SHOWN = new ArrayList<>(); private static final List<DeferredBlock<CoreBlock>> CORES = new ArrayList<>(); private static final Map<Good, DeferredItem<Item>> GOODS = new EnumMap<>(Good.class);
    public static final DeferredBlock<PowerBlock> BATTERY;
    static {
        for (var w : Works.ALL) if (!w.id().equals("piston")) { var b = BLOCKS.register(w.id() + "_core", () -> new CoreBlock(w)); CORES.add(b); SHOWN.add(ITEMS.register(w.id() + "_core", () -> w.id().equals("nereus") ? new com.miophas.atlas.world.Afloat(b.get(), new Item.Properties().stacksTo(1)) : new BlockItem(b.get(), new Item.Properties().stacksTo(1)))); }
        for (var k : Kind.ALL) { DeferredBlock<? extends ModuleBlock> b = BLOCKS.register(k.id(), () -> switch (k) { case POWER -> new PowerBlock(false); case PORT -> new PortBlock(); case PISTON -> new PistonBlock(); default -> ModuleBlock.of(k); }); MODULES.put(k, b); SHOWN.add(ITEMS.registerSimpleBlockItem(k.id(), b)); }
        BATTERY = BLOCKS.register("power_battery", () -> new PowerBlock(true));
        for (var g : Good.values()) { var i = ITEMS.registerSimpleItem(g.id()); GOODS.put(g, i); SHOWN.add(i); }
    }
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<CoreEntity>> CORE_ENTITY = ENTITIES.register("core", () -> BlockEntityType.Builder.of(CoreEntity::new, CORES.stream().map(DeferredBlock::get).toArray(Block[]::new)).build(null));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<PowerEntity>> POWER_ENTITY = ENTITIES.register("power", () -> BlockEntityType.Builder.of(PowerEntity::new, module(Kind.POWER), BATTERY.get()).build(null));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<PortBlock.Entity>> PORT_ENTITY = ENTITIES.register("port", () -> BlockEntityType.Builder.of(PortBlock.Entity::new, module(Kind.PORT)).build(null));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<PistonEntity>> PISTON_ENTITY = ENTITIES.register("piston", () -> BlockEntityType.Builder.of(PistonEntity::new, module(Kind.PISTON)).build(null));
    public static final DeferredHolder<MenuType<?>, MenuType<CoreMenu>> CORE_MENU = MENUS.register("core", () -> IMenuTypeExtension.create(CoreMenu::open));
    public static final DeferredHolder<CreativeModeTab, CreativeModeTab> TAB = TABS.register("atlas", () -> CreativeModeTab.builder().title(Component.translatable("si_atlas.tab")).icon(() -> new ItemStack(module(Kind.DRIVE))).displayItems((p, out) -> SHOWN.forEach(i -> out.accept(i.get()))).build());

    private static final DeferredRegister<net.minecraft.world.item.crafting.RecipeType<?>> RECIPES = DeferredRegister.create(Registries.RECIPE_TYPE, ID); private static final DeferredRegister<net.minecraft.world.item.crafting.RecipeSerializer<?>> READERS = DeferredRegister.create(Registries.RECIPE_SERIALIZER, ID);
    public static final DeferredHolder<net.minecraft.world.item.crafting.RecipeType<?>, net.minecraft.world.item.crafting.RecipeType<Transmute>> TRANSMUTE = RECIPES.register("transmute", () -> net.minecraft.world.item.crafting.RecipeType.simple(id("transmute")));
    public static final DeferredHolder<net.minecraft.world.item.crafting.RecipeSerializer<?>, Transmute.Serializer> TRANSMUTE_READER = READERS.register("transmute", Transmute.Serializer::new);

    public static ModuleBlock module(Kind k) { return MODULES.get(k).get(); }
    public static PowerBlock power(boolean battery) { return battery ? BATTERY.get() : (PowerBlock) module(Kind.POWER); }
    public static List<DeferredBlock<CoreBlock>> cores() { return CORES; }

    public Atlas(IEventBus bus) {
        EnergyNodeRegistry.register(id("power"), EnergyNodeProfile.generator(2_048)); EnergyNodeRegistry.register(id("power_battery"), EnergyNodeProfile.storage(2_048)); EnergyNodeRegistry.register(id("piston"), EnergyNodeProfile.generator(128));
        // the lattice view came with 0.1.11.482; an older main mod simply has none
        try { Class.forName("com.miophas.singularity_iteration.core.api.lattice.LatticeRegistry", false, getClass().getClassLoader()); Class.forName("com.miophas.atlas.lattice.Sight").getMethod("begin").invoke(null); }
        catch (ClassNotFoundException e) { com.mojang.logging.LogUtils.getLogger().debug("No lattice view in this version of the main mod"); } catch (ReflectiveOperationException | LinkageError e) { com.mojang.logging.LogUtils.getLogger().warn("The lattice view could not be told about Atlas", e); }
        BLOCKS.register(bus); ITEMS.register(bus); ENTITIES.register(bus); MENUS.register(bus); TABS.register(bus); RECIPES.register(bus); READERS.register(bus); bus.addListener(Net::register); com.miophas.atlas.world.Cores.begin();
        bus.addListener((RegisterCapabilitiesEvent e) -> {
            CoreCapabilityRegistration.registerComponent(e, POWER_ENTITY.get()); CoreCapabilityRegistration.registerComponent(e, PISTON_ENTITY.get());
            e.registerBlockEntity(Capabilities.ItemHandler.BLOCK, PISTON_ENTITY.get(), (t, side) -> t.slot); e.registerBlockEntity(Capabilities.ItemHandler.BLOCK, CORE_ENTITY.get(), (t, side) -> t.store);
            e.registerBlockEntity(Capabilities.ItemHandler.BLOCK, PORT_ENTITY.get(), (t, side) -> t.items); e.registerBlockEntity(Capabilities.FluidHandler.BLOCK, PORT_ENTITY.get(), (t, side) -> t.fluids);
        });
    }
}
