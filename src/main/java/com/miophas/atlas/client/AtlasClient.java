// SPDX-License-Identifier: Apache-2.0
package com.miophas.atlas.client;

import com.miophas.atlas.Atlas;
import com.miophas.atlas.net.Net;
import com.miophas.atlas.world.CoreBlock;
import com.miophas.atlas.world.CoreEntity;
import com.miophas.atlas.world.Far;
import com.miophas.atlas.world.ModuleBlock;
import net.minecraft.client.renderer.block.BlockModelShaper;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.core.registries.BuiltInRegistries;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.ModelEvent;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;
import net.neoforged.neoforge.common.NeoForge;

/** All that only a player's own game needs. A server never loads it. */
@Mod(value = Atlas.ID, dist = Dist.CLIENT)
public final class AtlasClient {
    public AtlasClient(IEventBus bus) {
        bus.addListener((RegisterMenuScreensEvent e) -> e.register(Atlas.CORE_MENU.get(), CoreScreen::new));
        bus.addListener((EntityRenderersEvent.RegisterRenderers e) -> e.registerBlockEntityRenderer(Atlas.PISTON_ENTITY.get(), c -> new PistonDraw()));
        bus.addListener(AtlasClient::models); CoreEntity.Ticks.client = Scenes::seen; Far.client = Scenes::changed; Net.window = CoreScreen::hear;
        NeoForge.EVENT_BUS.addListener(Scenes::draw); NeoForge.EVENT_BUS.addListener((ClientTickEvent.Post e) -> Scenes.tick());
    }
    /** The models in the files only say how a block is held; what it looks like is worked out. */
    private static void models(ModelEvent.ModifyBakingResult e) {
        Bake.reload(e.getTextureGetter()); Scenes.reload = true; var all = e.getModels();
        for (var b : BuiltInRegistries.BLOCK) { if (!(b instanceof ModuleBlock || b instanceof CoreBlock)) continue; var id = BuiltInRegistries.BLOCK.getKey(b); var hand = all.get(ModelResourceLocation.inventory(id)); var how = hand == null ? net.minecraft.client.renderer.block.model.ItemTransforms.NO_TRANSFORMS : hand.getTransforms(); for (var s : b.getStateDefinition().getPossibleStates()) all.put(BlockModelShaper.stateToModelLocation(id, s), new ModuleModel(s, how)); if (hand != null) all.put(ModelResourceLocation.inventory(id), new ModuleModel(b.defaultBlockState(), how)); }
    }
}
