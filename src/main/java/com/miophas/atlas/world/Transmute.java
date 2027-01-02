// SPDX-License-Identifier: Apache-2.0
package com.miophas.atlas.world;

import com.miophas.atlas.Atlas;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.Comparator;
import java.util.List;
import net.minecraft.core.HolderLookup;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.minecraft.world.level.Level;

/**
 * What a fast beam makes of a target. Heavy nuclei that are hit lose a few protons and neutrons and are then another element; the neutrons that come off are
 * caught by others. {@code eu}: the energy of the beam for one piece. Packs may add their own: type {@code si_atlas:transmute}.
 */
public record Transmute(Ingredient from, ItemStack to, long eu) implements Recipe<SingleRecipeInput> {
    private static final MapCodec<Transmute> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(Ingredient.CODEC_NONEMPTY.fieldOf("ingredient").forGetter(Transmute::from), ItemStack.STRICT_CODEC.fieldOf("result").forGetter(Transmute::to), Codec.LONG.validate(n -> n > 0 ? com.mojang.serialization.DataResult.success(n) : com.mojang.serialization.DataResult.error(() -> "eu must be more than 0")).fieldOf("eu").forGetter(Transmute::eu)).apply(i, Transmute::new));
    private static final StreamCodec<RegistryFriendlyByteBuf, Transmute> STREAM = StreamCodec.composite(Ingredient.CONTENTS_STREAM_CODEC, Transmute::from, ItemStack.STREAM_CODEC, Transmute::to, ByteBufCodecs.VAR_LONG, Transmute::eu, Transmute::new);
    public static final class Serializer implements RecipeSerializer<Transmute> { @Override public MapCodec<Transmute> codec() { return CODEC; } @Override public StreamCodec<RegistryFriendlyByteBuf, Transmute> streamCodec() { return STREAM; } }

    /** All of them, always in the same order. */
    public static List<RecipeHolder<Transmute>> all(RecipeManager m) { return m.getAllRecipesFor(Atlas.TRANSMUTE.get()).stream().filter(r -> !r.value().from.hasNoItems() && !r.value().to.isEmpty()).sorted(Comparator.comparing(r -> r.id().toString())).toList(); }
    /** Whether its target is itself made by another one. Such a thing is only used when a player asks for it: who makes gold wants to keep it. */
    public boolean follows(List<RecipeHolder<Transmute>> all) { return all.stream().anyMatch(r -> r.value() != this && from.test(r.value().to)); }

    @Override public boolean matches(SingleRecipeInput in, Level l) { return from.test(in.item()); }
    @Override public ItemStack assemble(SingleRecipeInput in, HolderLookup.Provider p) { return to.copy(); }
    @Override public boolean canCraftInDimensions(int w, int h) { return true; }
    @Override public ItemStack getResultItem(HolderLookup.Provider p) { return to; }
    @Override public net.minecraft.core.NonNullList<Ingredient> getIngredients() { return net.minecraft.core.NonNullList.of(Ingredient.EMPTY, from); }
    /** It does not belong into the recipe book of a player. */
    @Override public boolean isSpecial() { return true; }
    @Override public RecipeSerializer<?> getSerializer() { return Atlas.TRANSMUTE_READER.get(); }
    @Override public RecipeType<?> getType() { return Atlas.TRANSMUTE.get(); }
}
