// SPDX-License-Identifier: Apache-2.0
package sitest.content;

import com.miophas.singularity_iteration.common.block.environment.fluid.mio_icif_fluids;
import com.miophas.singularity_iteration.common.machine.processing.WorkshopSignal.Governed;
import com.miophas.singularity_iteration.common.registry.mio_icif_blocks;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.block.EntityBlock;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(ContentTestMod.ID)
@PrefixGameTestTemplate(false)
public final class EngineAcousticsGameTests {
    private EngineAcousticsGameTests() {}

    /** A listener arriving between sparse packets needs a current reading. A disk save never needs it. */
    @GameTest(template = "empty", timeoutTicks = 60)
    public static void lateEngineListenersReceiveTheCurrentReading(GameTestHelper h) {
        var blocks = List.of(mio_icif_blocks.DIESEL_GENERATOR.get(), mio_icif_blocks.SEMIFLUID_GENERATOR.get(),
            mio_icif_blocks.ADVANCED_SEMIFLUID_GENERATOR.get());
        for (int i = 0; i < blocks.size(); i++) {
            var at = new BlockPos(1 + i * 2, 2, 1);
            h.setBlock(at, blocks.get(i).defaultBlockState());
            var source = (Governed)h.getBlockEntity(at);
            int filled = source.getFuelTank().fill(new FluidStack(mio_icif_fluids.DIESELOIL.get(), 1000),
                IFluidHandler.FluidAction.EXECUTE);
            h.assertTrue(filled == 1000, "fuel rejected by " + blocks.get(i));
        }
        h.runAfterDelay(27, () -> {
            var registries = h.getLevel().registryAccess();
            for (int i = 0; i < blocks.size(); i++) {
                var machine = h.getBlockEntity(new BlockPos(1 + i * 2, 2, 1));
                var source = (Governed)machine;
                var engine = source.getEngine();
                h.assertTrue(engine.lastOutput() > 0, "no generation at " + machine.getBlockPos());
                var saved = machine.saveCustomOnly(registries);
                h.assertTrue(!saved.contains("si_engine") && saved.contains("Engine"), "unexpected saved state");
                var tag = machine.getUpdateTag(registries);
                var listener = ((EntityBlock)blocks.get(i)).newBlockEntity(machine.getBlockPos(), machine.getBlockState());
                listener.handleUpdateTag(tag.copy(), registries);
                var signal = ((Governed)listener).acousticEngine();
                h.assertTrue(signal.known() && signal.output() > 0 && Math.abs(signal.rpm() - engine.rpm()) <= .5,
                    "stale initial reading for " + blocks.get(i));
                tag.remove("si_engine");
                listener.handleUpdateTag(tag, registries);
                h.assertTrue(!signal.known(), "legacy chunk retained an acoustic reading");
            }
            h.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 40)
    public static void steamTurbineDoesNotInheritCombustion(GameTestHelper h) {
        var at = new BlockPos(2, 2, 2);
        h.setBlock(at, mio_icif_blocks.STEAM_TURBINE.get().defaultBlockState());
        h.runAfterDelay(12, () -> {
            var tag = h.getBlockEntity(at).getUpdateTag(h.getLevel().registryAccess());
            h.assertTrue(!tag.contains("si_engine"), "combustion observer on a steam turbine");
            h.succeed();
        });
    }
}
