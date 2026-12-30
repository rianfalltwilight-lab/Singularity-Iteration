// SPDX-License-Identifier: Apache-2.0
package sitest.content;

import com.miophas.singularity_iteration.common.blockentity.producer.mio_icif_condenser;
import com.miophas.singularity_iteration.common.blockentity.producer.mio_icif_induction_elc;
import com.miophas.singularity_iteration.common.blockentity.producer.mio_icif_steam_generator;
import com.miophas.singularity_iteration.common.machine.StandardMachineBlock;
import com.miophas.singularity_iteration.common.machine.processing.ElectricFurnaceBlockEntity;
import com.miophas.singularity_iteration.common.registry.mio_icif_blocks;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(ContentTestMod.ID)
@PrefixGameTestTemplate(false)
public final class WorkshopThermalGameTests {
    private WorkshopThermalGameTests() {}

    @GameTest(template = "empty", timeoutTicks = 40)
    public static void furnaceStopsWhileTheLampAndChamberAreStillHot(GameTestHelper h) {
        var at = new BlockPos(2, 2, 2);
        h.setBlock(at, mio_icif_blocks.FURNACE_ELC.get().defaultBlockState());
        var furnace = (ElectricFurnaceBlockEntity) h.getBlockEntity(at);
        var registries = h.getLevel().registryAccess();
        var saved = furnace.saveWithoutMetadata(registries);
        saved.putDouble("furnace_temperature", 1080);
        saved.putLong("furnace_temperature_time", h.getLevel().getGameTime());
        furnace.loadWithComponents(saved, registries);
        furnace.getEnergyStorage().generateEnergy(240, false);
        var inventory = furnace.getItemHandler();
        h.assertTrue(inventory.insertItem(furnace.inputSlot(), new ItemStack(Items.RAW_IRON), false).isEmpty(), "ore rejected");
        var signal = furnace.acousticThermal();
        h.runAfterDelay(10, () -> {
            h.assertTrue(furnace.isWorking() && furnace.getProgress() > 0 && signal.load() == 1, "no paid smelting");
            h.assertTrue(!inventory.extractItem(furnace.inputSlot(), 1, false).isEmpty(), "ore removal failed");
        });
        h.runAfterDelay(18, () -> {
            h.assertTrue(!furnace.isWorking() && furnace.getBlockState().getValue(StandardMachineBlock.LIT),
                "expected the lamp's idle delay");
            h.assertTrue(signal.known() && signal.heat() > .8 && !signal.active(), "hot furnace still audible");
            var listener = new ElectricFurnaceBlockEntity(furnace.getBlockPos(), furnace.getBlockState());
            listener.handleUpdateTag(furnace.getUpdateTag(registries), registries);
            h.assertTrue(listener.acousticThermal().heat() == signal.heat() && !listener.acousticThermal().active(),
                "late furnace listener inherited the lamp");
            h.assertTrue(!furnace.saveCustomOnly(registries).contains("si_furnace"), "observer persisted");
            h.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 50)
    public static void inductionSeparatesPaidHoldRealWorkAndCooling(GameTestHelper h) {
        var at = new BlockPos(2, 2, 2);
        h.setBlock(at, mio_icif_blocks.INDUCTION_ELC.get().defaultBlockState());
        var furnace = (mio_icif_induction_elc) h.getBlockEntity(at);
        var registries = h.getLevel().registryAccess();
        var saved = furnace.saveWithoutMetadata(registries);
        saved.putDouble("induction_temperature", 1200);
        furnace.loadWithComponents(saved, registries);
        furnace.getEnergyStorage().generateEnergy(3000, false);
        furnace.setHeatHold(true);
        var signal = furnace.acousticThermal();
        var inventory = furnace.getItemHandler();
        int slot = mio_icif_induction_elc.INPUT_SLOT_1;
        h.runAfterDelay(9, () -> {
            h.assertTrue(!furnace.isWorking() && furnace.heaterDraw() > 0 && signal.active() && signal.load() <= .2,
                "paid heat hold misclassified");
            furnace.setHeatHold(false);
            h.assertTrue(inventory.insertItem(slot, new ItemStack(Items.RAW_IRON), false).isEmpty(), "ore rejected");
        });
        h.runAfterDelay(17, () -> {
            h.assertTrue(furnace.isWorking() && furnace.getProgress() > 0 && signal.load() > .2, "no induction melt");
            h.assertTrue(!inventory.extractItem(slot, 1, false).isEmpty(), "ore removal failed");
        });
        h.runAfterDelay(25, () -> {
            h.assertTrue(furnace.heaterDraw() == 0 && signal.heat() > .5 && !signal.active(), "cooling sounded active");
            h.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 45)
    public static void boilerUsesDeliveredSteamAndQuietsAfterHeatCutoff(GameTestHelper h) {
        var at = new BlockPos(2, 2, 2);
        h.setBlock(at, mio_icif_blocks.STEAM_GENERATOR.get().defaultBlockState());
        h.setBlock(at.east(), mio_icif_blocks.CONDENSER.get().defaultBlockState());
        var boiler = (mio_icif_steam_generator) h.getBlockEntity(at);
        var condenser = (mio_icif_condenser) h.getBlockEntity(at.east());
        var registries = h.getLevel().registryAccess();
        var saved = boiler.saveWithoutMetadata(registries);
        saved.putFloat("systemHeat", 110);
        boiler.loadWithComponents(saved, registries);
        boiler.getWaterTank().fill(new FluidStack(Fluids.WATER, 1000), IFluidHandler.FluidAction.EXECUTE);
        var signal = boiler.acousticThermal();
        for (int tick = 1; tick <= 19; tick++) {
            h.runAfterDelay(tick, () -> h.assertTrue(boiler.getHeatStorage().receiveHeat(600, false) == 600,
                "heat input rejected"));
        }
        h.runAfterDelay(8, () -> {
            h.assertTrue(boiler.getLastHeatInput() == 600 && boiler.getLastSteamOutput() == 0
                && signal.active() && signal.load() <= .2, "dry heating sounded like steam");
            boiler.setInputMB(2);
        });
        h.runAfterDelay(16, () -> {
            h.assertTrue(boiler.getLastSteamOutput() == 200 && signal.load() > .2, "missing delivered steam");
            h.assertTrue(condenser.getReservedSteam() + condenser.getSteamTank().getFluidAmount() > 0,
                "condenser received no steam");
        });
        h.runAfterDelay(28, () -> {
            h.assertTrue(boiler.getLastHeatInput() == 0 && boiler.getLastSteamOutput() == 0
                && signal.heat() > 0 && !signal.active(), "residual boiler heat sounded active");
            h.succeed();
        });
    }
}
