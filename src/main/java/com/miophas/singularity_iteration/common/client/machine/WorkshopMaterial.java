// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.machine;

import java.util.Locale;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.FenceBlock;
import net.minecraft.world.level.block.FenceGateBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Mix controls, not measured construction coefficients. Detail and bed are amplitude multipliers
 * relative to the original stone wall. Absorption affects reflections on the listener's side only.
 */
enum WorkshopMaterial {
    // Broad spectral controls relative to stone (bass/body/mid), then presence and air transmission.
    // A game mix model, not measured acoustic coefficients. Absorption affects the room only.
    //                bass  body   mid   presence  air  absorption
    OPEN(             1.00, 1.00, 1.00, 1.00, 1.00, .00),
    REINFORCED(        .72,  .61,  .55,  .41,  .16, .045),
    ALLOY_GLASS(       .83,  .80,  .74,  .61,  .32, .055),
    FOAM_WALL(         .93,  .94,  .85,  .52,  .26, .43),
    WET_FOAM(         1.21, 1.26, 1.35,  .74,  .55, .68),
    WOOL(             1.08, 1.13,  .82,  .43,  .13, .86),
    GLASS(            1.07, 1.14, 1.22,  .83,  .66, .065),
    CONCRETE(          .92,  .90,  .88,  .61,  .32, .085),
    METAL(             .98, 1.08,  .93,  .72,  .36, .04),
    DOOR(             1.15, 1.18, 1.22,  .79,  .65, .21),
    FENCE(            1.18, 1.25, 1.35,  .92,  .88, .16),
    WOOD(             1.10, 1.18, 1.25,  .73,  .59, .28),
    STONE(            1.00, 1.00, 1.00,  .65,  .40, .10),
    DEEPSLATE(         .91,  .85,  .80,  .55,  .29, .08),
    OBSIDIAN(          .70,  .62,  .51,  .38,  .18, .05),
    GRANULAR(         1.01,  .92,  .94,  .54,  .27, .48),
    EARTH(            1.03, 1.01, 1.05,  .60,  .33, .36),
    LEAVES(           1.19, 1.27, 1.47,  .88,  .76, .47),
    COPPER(           1.01, 1.15,  .98,  .78,  .43, .06),
    FABRIC(           1.16, 1.21, 1.19,  .64,  .41, .63);

    private final String key = name().toLowerCase(Locale.ROOT);
    private final double body, detail, presence, bed, hf, absorption;

    WorkshopMaterial(double bed, double body, double detail, double presence, double hf, double absorption) {
        this.body = body;
        this.presence = presence;
        this.detail = detail;
        this.bed = bed;
        this.hf = hf;
        this.absorption = absorption;
    }

    String key() { return key; }
    double body() { return body; }
    double presence() { return presence; }
    double detail() { return detail; }
    double bed() { return bed; }
    double hf() { return hf; }
    double absorption() { return absorption; }

    // Optional data-pack overrides, in declaration order. Resolve tag membership afresh after reloads.
    private record Rule(WorkshopMaterial material, TagKey<Block> tag) {
        private static final Rule[] RULES = java.util.Arrays.stream(WorkshopMaterial.values())
            .map(m -> new Rule(m, TagKey.create(Registries.BLOCK,
                ResourceLocation.fromNamespaceAndPath("mio_icif", "acoustics/" + m.key))))
            .toArray(Rule[]::new);
    }

    static WorkshopMaterial at(ClientLevel level, BlockPos p) {
        var chunk = level.getChunkSource().getChunk(p.getX() >> 4, p.getZ() >> 4, false);
        if (chunk == null) return OPEN;
        BlockState state = chunk.getBlockState(p);
        if (state.isAir()) return OPEN;
        for (var rule : Rule.RULES) if (state.is(rule.tag)) return rule.material;
        Block block = state.getBlock();
        var material = specialty(BuiltInRegistries.BLOCK.getKey(block));
        if (material != null) return material; // Includes non-colliding wet construction foam.
        if (block instanceof DoorBlock || block instanceof TrapDoorBlock)
            return state.getSoundType(level, p, null) == SoundType.METAL ? METAL : DOOR;
        if (block instanceof FenceBlock || block instanceof FenceGateBlock) return FENCE;
        if (state.getCollisionShape(level, p).isEmpty()) return OPEN;
        if (state.is(BlockTags.LEAVES)) return LEAVES;
        if (state.is(BlockTags.WOOL_CARPETS)) return FABRIC;
        if (state.is(BlockTags.SAND)) return GRANULAR;
        if (state.is(BlockTags.DIRT)) return EARTH;
        if (state.is(BlockTags.WOOL)) return WOOL;
        if (state.is(BlockTags.LOGS) || state.is(BlockTags.PLANKS)) return WOOD;
        var sound = state.getSoundType(level, p, null);
        if (sound == SoundType.WOOD || sound == SoundType.BAMBOO_WOOD || sound == SoundType.CHERRY_WOOD
            || sound == SoundType.NETHER_WOOD) return WOOD;
        if (sound == SoundType.WOOL) return WOOL;
        if (sound == SoundType.GLASS) return GLASS;
        if (sound == SoundType.COPPER) return COPPER;
        if (sound == SoundType.METAL) return METAL;
        if (sound == SoundType.SAND || sound == SoundType.GRAVEL) return GRANULAR;
        if (sound == SoundType.DEEPSLATE || sound == SoundType.DEEPSLATE_BRICKS || sound == SoundType.DEEPSLATE_TILES) return DEEPSLATE;
        return STONE;
    }

    /** Resolve exact SI names before using their base material sounds or camouflage appearance. */
    static WorkshopMaterial specialty(ResourceLocation id) {
        String path = id.getPath();
        if (id.getNamespace().equals("mio_icif")) {
            return switch (path) {
                case "build/block_construction_wall" -> REINFORCED;
                case "build/block_alloy_glass" -> ALLOY_GLASS;
                case "build/block_cf_wall" -> FOAM_WALL;
                case "build/block_construction_foam" -> WET_FOAM;
                default -> null;
            };
        }
        if (id.getNamespace().equals("minecraft")) {
            if (path.equals("obsidian") || path.equals("crying_obsidian")) return OBSIDIAN;
            if (path.equals("iron_door") || path.equals("iron_trapdoor")) return METAL;
            if (path.endsWith("_concrete")) return CONCRETE;
            if (path.equals("iron_bars")) return FENCE;
        }
        return null;
    }
}
