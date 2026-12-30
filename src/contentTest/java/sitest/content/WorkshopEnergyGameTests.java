// SPDX-License-Identifier: Apache-2.0
package sitest.content;

import com.miophas.singularity_iteration.common.block.environment.fluid.mio_icif_fluids;
import com.miophas.singularity_iteration.common.blockentity.generator.mio_icif_QuantumGenerator;
import com.miophas.singularity_iteration.common.blockentity.generator.mio_icif_rt_generator;
import com.miophas.singularity_iteration.common.blockentity.huentity.hugenerator.mio_icif_fluid_heat_generator;
import com.miophas.singularity_iteration.common.blockentity.huentity.hugenerator.mio_icif_heat_source_fluid;
import com.miophas.singularity_iteration.common.blockentity.huentity.hugenerator.mio_icif_rt_heat_generator;
import com.miophas.singularity_iteration.common.blockentity.huentity.hugenerator.mio_icif_solid_heat_generator;
import com.miophas.singularity_iteration.common.blockentity.producer.mio_icif_steam_generator;
import com.miophas.singularity_iteration.common.item.resource.mio_icif_resources;
import com.miophas.singularity_iteration.common.machine.StandardMachineBlock;
import com.miophas.singularity_iteration.common.machine.processing.WorkshopActivity;
import com.miophas.singularity_iteration.common.registry.mio_icif_blocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(ContentTestMod.ID)
@PrefixGameTestTemplate(false)
public final class WorkshopEnergyGameTests {
    private WorkshopEnergyGameTests() {}

    private static <T extends BlockEntity & WorkshopActivity.Source> void check(GameTestHelper h, T be, int expected) {
        var registries = h.getLevel().registryAccess();
        var state = be.getBlockState();
        var mirror = ((EntityBlock) state.getBlock()).newBlockEntity(be.getBlockPos(), state);
        mirror.handleUpdateTag(be.getUpdateTag(registries), registries);
        h.assertTrue(be.acousticActivity() == expected
            && ((WorkshopActivity.Source) mirror).acousticActivity() == expected, "wrong activity: " + be);
        h.assertTrue(!be.saveCustomOnly(registries).contains("si_activity"), "activity entered the save");
    }

    @GameTest(template = "empty", timeoutTicks = 50)
    public static void hotBufferIsSilentWhenElectricHeatDrawStops(GameTestHelper h) {
        var at = new BlockPos(2, 2, 2);
        h.setBlock(at, mio_icif_blocks.HEAT_GENERATOR_ELC.get());
        com.miophas.singularity_iteration.common.blockentity.huentity.hugenerator.mio_icif_heat_generator_elc heater =
            h.getBlockEntity(at);
        heater.getItemHandler().insertItem(1, new ItemStack(mio_icif_resources.COIL.get()), false);
        heater.getEnergyStorageInternal().setStored(10_000);
        h.runAfterDelay(7, () -> check(h, heater, 1));
        h.runAfterDelay(22, () -> {
            h.assertTrue(heater.getHeatStored() == 10 && heater.getHeatGeneration() == 10, "coil did not fill buffer");
            check(h, heater, 0);
            heater.setHeat(0);
        });
        h.runAfterDelay(30, () -> {
            check(h, heater, 1);
            h.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 70)
    public static void generationFollowsAcceptedEuNotEnableOrFuel(GameTestHelper h) {
        var a = new BlockPos(2, 2, 2);
        var b = a.east(3);
        h.setBlock(a, mio_icif_blocks.QUANTUM_GENERATOR.get());
        h.setBlock(b, mio_icif_blocks.RT_GENERATOR.get());
        mio_icif_QuantumGenerator q = h.getBlockEntity(a);
        mio_icif_rt_generator r = h.getBlockEntity(b);
        var quantum = q.getEnergyStorage();
        var rtg = r.getEnergyStorage();
        quantum.generateEnergy(quantum.getCapacity(), false);
        rtg.generateEnergy(rtg.getCapacity(), false);
        r.getItemHandler().insertItem(0, new ItemStack(mio_icif_resources.RTG_PELLET.get()), false);
        h.runAfterDelay(8, () -> {
            h.assertTrue(q.isActive() && r.getBlockState().getValue(StandardMachineBlock.ACTIVE)
                && q.getLastGenerated() == 0 && r.getLastEu() == 0, "full generators must still be enabled");
            check(h, q, 0);
            check(h, r, 0);
            quantum.useEnergy(1, false);
            rtg.useEnergy(1, false);
        });
        h.runAfterDelay(14, () -> {
            h.assertTrue(quantum.getAmount() == quantum.getCapacity() && rtg.getAmount() == rtg.getCapacity(),
                "the one EU loads were not replenished");
            check(h, q, 1);
            check(h, r, 1);
        });
        h.runAfterDelay(34, () -> {
            check(h, q, 0);
            check(h, r, 0);
            quantum.useEnergy(quantum.getCapacity(), false);
            rtg.useEnergy(rtg.getCapacity(), false);
        });
        h.runAfterDelay(44, () -> {
            h.assertTrue(q.getLastGenerated() > 0 && r.getLastEu() > 0, "generation failed to resume");
            check(h, q, 1);
            check(h, r, 1);
            h.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 70)
    public static void heatNeedsAReceiverEvenWithThePelletLampOn(GameTestHelper h) {
        var a = new BlockPos(2, 2, 2);
        h.setBlock(a, mio_icif_blocks.RT_HEAT_GENERATOR.get().defaultBlockState()
            .setValue(BlockStateProperties.FACING, Direction.EAST));
        mio_icif_rt_heat_generator source = h.getBlockEntity(a);
        source.getItemHandler().insertItem(0, new ItemStack(mio_icif_resources.RTG_PELLET.get()), false);
        h.runAfterDelay(8, () -> {
            h.assertTrue(source.getCurrentHeatRate() > 0, "missing thermal pellet");
            check(h, source, 0);
            h.setBlock(a.east(), mio_icif_blocks.STEAM_GENERATOR.get().defaultBlockState()
                .setValue(BlockStateProperties.FACING, Direction.NORTH));
        });
        h.runAfterDelay(19, () -> {
            mio_icif_steam_generator boiler = h.getBlockEntity(a.east());
            h.assertTrue(boiler.getLastHeatInput() > 0, "the boiler did not receive heat");
            check(h, source, 1);
            h.setBlock(a.east(), Blocks.AIR);
        });
        h.runAfterDelay(43, () -> {
            check(h, source, 0);
            h.assertTrue(source.getBlockState().getValue(StandardMachineBlock.ACTIVE), "fuel lamp changed");
            h.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 90)
    public static void heatCreditsAndStoredHeatFallSilentWithoutDemand(GameTestHelper h) {
        var a = new BlockPos(2, 2, 1);
        var b = a.south(2);
        var c = b.south(2);
        h.setBlock(a, mio_icif_blocks.SOLID_HEAT_GENERATOR.get().defaultBlockState()
            .setValue(BlockStateProperties.FACING, Direction.EAST));
        h.setBlock(b, mio_icif_blocks.FLUID_HEAT_GENERATOR.get().defaultBlockState()
            .setValue(BlockStateProperties.FACING, Direction.EAST));
        h.setBlock(c, mio_icif_blocks.HEAT_SOURCE_FLUID.get().defaultBlockState()
            .setValue(BlockStateProperties.FACING, Direction.EAST));
        mio_icif_solid_heat_generator solid = h.getBlockEntity(a);
        mio_icif_fluid_heat_generator liquid = h.getBlockEntity(b);
        mio_icif_heat_source_fluid exchanger = h.getBlockEntity(c);
        solid.getItemHandler().insertItem(mio_icif_solid_heat_generator.FUEL_SLOT, new ItemStack(Items.COAL), false);
        liquid.getFuelHandler().fill(new FluidStack(mio_icif_fluids.DIESELOIL.get(), 100), IFluidHandler.FluidAction.EXECUTE);
        exchanger.getItemHandler().insertItem(mio_icif_heat_source_fluid.HEAT_CONDUCTOR_START,
            new ItemStack(mio_icif_resources.HEATCONDUCTOR.get()), false);
        exchanger.getInputTank().fill(new FluidStack(Fluids.LAVA, 100), IFluidHandler.FluidAction.EXECUTE);
        var sources = java.util.List.of(a, b, c);
        h.runAfterDelay(18, () -> {
            check(h, solid, 0);
            check(h, liquid, 0);
            check(h, exchanger, 0);
            for (var at : sources) {
                h.assertTrue(h.getBlockState(at).getValue(StandardMachineBlock.ACTIVE), "expected fuel/heat indicator");
                h.setBlock(at.east(), mio_icif_blocks.STEAM_GENERATOR.get().defaultBlockState()
                    .setValue(BlockStateProperties.FACING, Direction.NORTH));
            }
        });
        h.runAfterDelay(34, () -> {
            check(h, solid, 1);
            check(h, liquid, 1);
            check(h, exchanger, 1);
            h.assertTrue(exchanger.getOutputFluidAmount() > 1, "no new fluid exchanged");
            for (var at : sources) h.setBlock(at.east(), Blocks.AIR);
        });
        h.runAfterDelay(58, () -> {
            check(h, solid, 0);
            check(h, liquid, 0);
            check(h, exchanger, 0);
            h.succeed();
        });
    }
}
