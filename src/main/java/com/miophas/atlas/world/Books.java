// SPDX-License-Identifier: Apache-2.0
package com.miophas.atlas.world;

import com.miophas.atlas.engine.plan.Recipe;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.AbstractCookingRecipe;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraft.world.item.crafting.RecipeType;

/** All recipes of the workbench and the furnace, as the factory reads them. Made again when the recipes of the server change. */
final class Books {
    private static final double TABLE = 400, HEAT = 1_000; private static RecipeManager from; private static int size; private static Map<String, List<Recipe>> all = Map.of();
    private Books() { }
    static synchronized Recipe.Book of(ServerLevel l) { var m = l.getRecipeManager(); int n = m.getRecipes().size(); if (m != from || n != size) { from = m; size = n; all = read(l, m); } var book = all; return i -> book.getOrDefault(i, List.of()); }
    private static Map<String, List<Recipe>> read(ServerLevel l, RecipeManager m) {
        var out = new HashMap<String, List<Recipe>>();
        for (RecipeHolder<CraftingRecipe> h : m.getAllRecipesFor(RecipeType.CRAFTING)) { var r = h.value(); if (!r.isSpecial()) put(out, h.id().toString(), false, r.getResultItem(l.registryAccess()), r.getIngredients(), TABLE, 20); }
        for (var h : m.getAllRecipesFor(RecipeType.SMELTING)) { AbstractCookingRecipe r = h.value(); put(out, h.id().toString(), true, r.getResultItem(l.registryAccess()), r.getIngredients(), HEAT, 40); }
        // the way that needs the fewest different things first, and packing before unpacking last
        for (var v : out.values()) v.sort(Comparator.<Recipe>comparingInt(r -> r.needs().size()).thenComparing(r -> -r.count()).thenComparing(Recipe::id)); return out;
    }
    private static void put(Map<String, List<Recipe>> out, String id, boolean heat, ItemStack makes, List<Ingredient> in, double eu, int ticks) {
        if (makes.isEmpty() || !makes.isComponentsPatchEmpty()) return; var needs = new LinkedHashMap<List<String>, Integer>(); var also = new HashMap<String, Integer>();
        for (var i : in) { if (i.isEmpty()) continue; if (!i.isSimple()) return; var any = new ArrayList<String>(); String rest = null; for (var s : i.getItems()) { any.add(Store.key(s.getItem())); if (s.hasCraftingRemainingItem()) { var left = s.getCraftingRemainingItem(); if (!left.isComponentsPatchEmpty()) return; rest = Store.key(left.getItem()); } } if (any.isEmpty()) return; if (rest != null) { if (any.size() > 1) return; also.merge(rest, 1, Integer::sum); } needs.merge(any, 1, Integer::sum); }
        if (needs.isEmpty()) return; var list = new ArrayList<Recipe.Need>(); needs.forEach((k, n) -> list.add(new Recipe.Need(k, n))); var key = Store.key(makes.getItem()); out.computeIfAbsent(key, k -> new ArrayList<>()).add(new Recipe(id, heat, key, makes.getCount(), list, also, eu, ticks));
    }
}
