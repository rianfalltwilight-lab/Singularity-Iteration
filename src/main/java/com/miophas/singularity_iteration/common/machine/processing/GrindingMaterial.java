// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.machine.processing;

import com.miophas.singularity_iteration.common.processing.SiMaterials;
import net.minecraft.tags.TagKey;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** Low three bits encode texture, upper five quantise work in kWh/t. Zero retains the old mix. */
public final class GrindingMaterial {
    private GrindingMaterial() {}
    private static TagKey<Item> tag(String path) {
        return TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath("c", path));
    }
    private static final TagKey<Item> COAL = tag("ores/coal"), IRON = tag("ores/iron"),
        COPPER = tag("ores/copper"), QUARTZ = tag("ores/quartz"), GEM = tag("gems/quartz"),
        GLASS = tag("glass_blocks"), DIAMOND = tag("ores/diamond");

    static int describe(ItemStack input) {
        if (input.isEmpty()) return 0;
        double work = SiMaterials.workIndexOrDefault(input);
        int family = input.is(COAL) || input.is(Items.COAL) || input.is(Items.COAL_BLOCK) ? 1
            : input.is(IRON) ? 2 : input.is(COPPER) ? 3
            : input.is(QUARTZ) || input.is(GEM) || input.is(GLASS) || input.is(Items.QUARTZ_BLOCK)
                || input.is(Items.QUARTZ_BRICKS) || input.is(Items.QUARTZ_SLAB) || input.is(Items.QUARTZ_STAIRS) ? 4
            : input.is(DIAMOND) || work >= 16 ? 5 : 0;
        return encode(family, work);
    }

    static int encode(int family, double work) {
        if (!Double.isFinite(work) || work <= 0 || family < 0 || family > 5) return 0;
        int cost = (int)Math.round(Math.clamp(work, 1, 31));
        return family == 0 && cost == 13 ? 0 : cost << 3 | family;
    }

    public static int family(int code) { return valid(code) ? code & 7 : 0; }
    private static boolean valid(int code) { return code >= 8 && code <= 255 && (code & 7) <= 5; }
    public static double effort(int code) {
        return valid(code) ? Math.clamp(((code >>> 3) - 13) / 10.0, -1, 1) : 0;
    }
}
