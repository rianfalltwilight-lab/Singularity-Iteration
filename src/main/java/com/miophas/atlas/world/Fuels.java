// SPDX-License-Identifier: Apache-2.0
package com.miophas.atlas.world;

import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.material.Fluid;
import net.neoforged.neoforge.fluids.FluidStack;

/** What fuels are worth in EU in a plain generator of the main mod. Liquids go by the common tags, so those of other mods count as well. */
public final class Fuels {
    private record Liquid(TagKey<Fluid> tag, double eu) { }
    private static final Liquid[] LIQUIDS = {of("diesel", 192), of("biodiesel", 192), of("fuel", 192), of("gasoline", 192), of("ethanol", 192), of("bioethanol", 192), of("biogas", 48), of("crude_oil", 24), of("biomass", 12)};
    private Fuels() { }
    private static Liquid of(String tag, double eu) { return new Liquid(TagKey.create(Registries.FLUID, ResourceLocation.fromNamespaceAndPath("c", tag)), eu); }
    /** EU for a millibucket, or 0. */
    public static double of(FluidStack s) { if (!s.isEmpty()) for (var l : LIQUIDS) if (s.is(l.tag)) return l.eu; return 0; }
    /** EU for one item: a piece of coal gives 4,000 as ever. */
    public static double of(ItemStack s) { return s.isEmpty() || s.hasCraftingRemainingItem() ? 0 : Math.max(0, s.getBurnTime(RecipeType.SMELTING)) * 2.5; }
}
