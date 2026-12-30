// SPDX-License-Identifier: Apache-2.0
package sitest.content;

import com.miophas.singularity_iteration.common.block.environment.fluid.mio_icif_fluids;
import com.miophas.singularity_iteration.common.block.transformer.mio_icif_block_transformer;
import com.miophas.singularity_iteration.common.blockentity.generator.mio_icif_diesel_generator;
import com.miophas.singularity_iteration.common.machine.processing.AdvancedMaceratorBlockEntity;
import com.miophas.singularity_iteration.common.registry.mio_icif_blocks;
import com.miophas.singularity_iteration.core.platform.neoforge.energy.IndependentTransformerBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(ContentTestMod.ID)
@PrefixGameTestTemplate(false)
public final class GridAcousticsGameTests {
    private GridAcousticsGameTests() {}

    /** Only fuel, one rod and the missing cable are supplied. Both electrical stores start empty. */
    @GameTest(template = "empty", timeoutTicks = 320)
    public static void cycloneRequiresTheDieselFeeder(GameTestHelper h) {
        var source = new BlockPos(1, 2, 3);
        var cable = mio_icif_blocks.SUPERCONDUCTING_CABLE.get().defaultBlockState();
        h.setBlock(source, mio_icif_blocks.DIESEL_GENERATOR.get().defaultBlockState());
        h.setBlock(source.east(2), mio_icif_blocks.TRANSFORMER_MV_HV.get().defaultBlockState()
            .setValue(mio_icif_block_transformer.FACING, Direction.WEST));
        h.setBlock(source.east(3), cable);
        h.setBlock(source.east(4), mio_icif_blocks.POWDER_ADVANCED_ELC.get().defaultBlockState());
        var diesel = (mio_icif_diesel_generator)h.getBlockEntity(source);
        var transformer = (IndependentTransformerBlockEntity)h.getBlockEntity(source.east(2));
        var mill = (AdvancedMaceratorBlockEntity)h.getBlockEntity(source.east(4));
        diesel.getFuelTank().fill(new FluidStack(mio_icif_fluids.DIESELOIL.get(), 1000), IFluidHandler.FluidAction.EXECUTE);
        var remainder = mill.getItemHandler().insertItem(AdvancedMaceratorBlockEntity.INPUT_SLOT,
            new ItemStack(Items.BLAZE_ROD), false);
        h.assertTrue(remainder.isEmpty(), "cyclone rejected the rod");
        h.runAfterDelay(50, () -> {
            h.assertTrue(diesel.getEngine().lastOutput() > 0 && diesel.getEnergyStorage().getAmount() > 0,
                "diesel must already be generating before the circuit closes");
            h.assertTrue(transformer.storedEnergy() == 0 && mill.getEnergyStorage().getAmount() == 0
                && mill.getRotorSpeed() == 0 && mill.getInputItem().is(Items.BLAZE_ROD) && mill.getOutputItem().isEmpty(),
                "disconnected feeder powered the mill");
            h.setBlock(source.east(), cable);
        });
        h.runAfterDelay(270, () -> {
            var powder = mill.getOutputItem();
            h.assertTrue(!transformer.stepUpNow() && mill.getEnergyStorage().getAmount() > 0,
                "no step-down supply after closing the feeder");
            h.assertTrue(mill.getInputItem().isEmpty() && powder.is(Items.BLAZE_POWDER) && powder.getCount() == 5,
                "one rod must yield five blaze powder after connection, got " + powder);
            h.succeed();
        });
    }
}
