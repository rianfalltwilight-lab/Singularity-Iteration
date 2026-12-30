// SPDX-License-Identifier: Apache-2.0
package sitest.content;

import static com.miophas.singularity_iteration.common.Singularity_Iteration.MOD_ID;
import com.google.gson.Gson;
import com.mojang.logging.LogUtils;
import java.util.TreeMap;
import java.util.TreeSet;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(ContentTestMod.ID)
@PrefixGameTestTemplate(false)
public final class WorkshopRegistryGameTests {
    private WorkshopRegistryGameTests() {}

    private static String path(ResourceLocation id) {
        return MOD_ID.equals(id.getNamespace()) ? id.getPath() : id.toString();
    }

    /** Audit live registrations without placing or constructing machines. Some pipes belong to several types. */
    @GameTest(template = "empty")
    public static void workshopRegistryCoversEveryKnownBlockEntityBinding(GameTestHelper h) throws Exception {
        var byPath = new TreeMap<String, TreeSet<String>>();
        int types = 0;
        for (var type : BuiltInRegistries.BLOCK_ENTITY_TYPE) {
            var id = BuiltInRegistries.BLOCK_ENTITY_TYPE.getKey(type);
            if (id == null || !MOD_ID.equals(id.getNamespace())) continue;
            types++;
            for (var block : type.getValidBlocks()) {
                var key = BuiltInRegistries.BLOCK.getKey(block);
                h.assertTrue(key != null && BuiltInRegistries.BLOCK.get(key) == block
                    && type.isValid(block.defaultBlockState()), "invalid block binding " + id + " -> " + key);
                byPath.computeIfAbsent(path(key), ignored -> new TreeSet<>()).add(id.getPath());
            }
        }
        LogUtils.getLogger().info("[workshop_registry] types={} paths={} byPath={}",
            types, byPath.size(), new Gson().toJson(byPath));

        // The checked-in registry snapshot is a minimum. New bindings still appear in the live audit above.
        net.minecraft.nbt.CompoundTag known;
        try (var stream = WorkshopRegistryGameTests.class.getClassLoader().getResourceAsStream("golden/registries.snbt")) {
            if (stream == null) throw new IllegalStateException("Missing registry snapshot");
            known = net.minecraft.nbt.TagParser.parseTag(new String(stream.readAllBytes(),
                java.nio.charset.StandardCharsets.UTF_8)).getCompound("block_entities");
        }
        h.assertTrue(!known.isEmpty() && !byPath.isEmpty(), "missing registry snapshot or empty live registry");
        var missing = new TreeSet<String>();
        for (String type : known.getAllKeys()) {
            for (String entry : known.getString(type).split(" ")) {
                if (entry.isEmpty()) continue;
                var owners = byPath.get(path(ResourceLocation.parse(entry)));
                if (owners == null || !owners.contains(type)) missing.add(entry + " -> " + type);
            }
        }
        h.assertTrue(missing.isEmpty(), "missing block entity bindings " + missing);
        h.succeed();
    }
}
