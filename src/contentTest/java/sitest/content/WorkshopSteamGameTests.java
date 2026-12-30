// SPDX-License-Identifier: Apache-2.0
package sitest.content;

import static net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction.EXECUTE;
import com.miophas.singularity_iteration.common.block.environment.fluid.mio_icif_fluids;
import com.miophas.singularity_iteration.common.blockentity.fusion.FusionControllerBlockEntity;
import com.miophas.singularity_iteration.common.blockentity.generator.mio_icif_steam_turbine;
import com.miophas.singularity_iteration.common.blockentity.producer.mio_icif_condenser;
import com.miophas.singularity_iteration.common.blockentity.reactor.mio_icif_steam_reactor;
import com.miophas.singularity_iteration.common.item.reactor.mio_icif_reactors;
import com.miophas.singularity_iteration.common.reactor.ReactorInventory;
import com.miophas.singularity_iteration.common.registry.mio_icif_blocks;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(ContentTestMod.ID)
@PrefixGameTestTemplate(false)
public final class WorkshopSteamGameTests {
    private WorkshopSteamGameTests() {}

    @GameTest(template = "empty", timeoutTicks = 70)
    public static void turbineFollowsActualExhaustAcrossCondenserAndSupplyChanges(GameTestHelper h) {
        var at = new BlockPos(2, 2, 2);
        h.setBlock(at, mio_icif_blocks.STEAM_TURBINE.get().defaultBlockState());
        var turbine = (mio_icif_steam_turbine) h.getBlockEntity(at);
        var signal = turbine.acousticSteam();
        var tank = turbine.getFuelTank();
        var steam = mio_icif_fluids.STEAM.get();
        h.assertTrue(tank.fill(new FluidStack(steam, 16000), EXECUTE) == 16000, "steam rejected");
        int[] before = new int[1];
        h.runAfterDelay(12, () -> {
            h.assertTrue(turbine.getEnergyStorage().getAmount() > 0 && turbine.getLastVented() > 0, "no generation");
            h.assertTrue(signal.active() && signal.flow() == turbine.getLastVented() && signal.vent() == 1,
                "open exhaust lost the actual burn");
            var registries = h.getLevel().registryAccess();
            var tag = turbine.getUpdateTag(registries);
            h.assertTrue(!tag.contains("si_engine") && !turbine.saveCustomOnly(registries).contains("si_exhaust"),
                "turbine emitted combustion data or persisted its observer");
            var listener = new mio_icif_steam_turbine(turbine.getBlockPos(), turbine.getBlockState());
            listener.handleUpdateTag(tag.copy(), registries);
            h.assertTrue(listener.acousticSteam().vented() == signal.flow(), "stale exhaust on chunk entry");
            tag.remove("si_exhaust");
            listener.handleUpdateTag(tag, registries);
            h.assertTrue(!listener.acousticSteam().known(), "legacy chunk retained exhaust");
            before[0] = tank.getFluidAmount();
            h.setBlock(at.east(), mio_icif_blocks.CONDENSER.get().defaultBlockState());
        });
        h.runAfterDelay(26, () -> {
            var condenser = (mio_icif_condenser) h.getBlockEntity(at.east());
            long received = condenser.getSteamTank().getFluidAmount() + condenser.getReservedSteam();
            h.assertTrue(received > 0 && received == before[0] - tank.getFluidAmount(), "exhaust mass changed");
            h.assertTrue(signal.active() && signal.vented() == 0 && signal.condensed() == turbine.getLastCondensed(),
                "condenser not reflected in exhaust");
            tank.drain(16000, EXECUTE);
        });
        h.runAfterDelay(36, () -> {
            h.assertTrue(signal.known() && !signal.active() && signal.flow() == 0, "steam persisted after cutoff");
            tank.fill(new FluidStack(steam, 2000), EXECUTE);
        });
        h.runAfterDelay(46, () -> {
            h.assertTrue(signal.active() && signal.condensed() > 0 && signal.vented() == 0, "no restart");
            h.succeed();
        });
    }

    /** A real 200 mB/t cycle. The water handoff is a one-tick gap, a full output is a sustained stop. */
    @GameTest(template = "empty", timeoutTicks = 115)
    public static void condenserReportsPaidSteamAcrossHandoffBlockageAndRestart(GameTestHelper h) {
        var at = new BlockPos(2, 2, 2);
        h.setBlock(at, mio_icif_blocks.CONDENSER.get().defaultBlockState());
        var machine = (mio_icif_condenser) h.getBlockEntity(at);
        var signal = machine.acousticCondensation();
        var steam = machine.getSteamTank();
        var water = machine.getDistilledTank();
        var power = machine.getEnergyStorage();
        var input = mio_icif_fluids.STEAM.get();
        var vent = new ItemStack(mio_icif_reactors.VENT.get());
        h.assertTrue(machine.getItemHandler().insertItem(mio_icif_condenser.VENT_SLOT_1, vent, false).isEmpty(),
            "heat vent rejected");
        h.assertTrue(water.fill(new FluidStack(mio_icif_fluids.DISTILLEDWATER.get(), 9900), EXECUTE) == 9900
            && steam.fill(new FluidStack(input, 10000), EXECUTE) == 10000, "tank setup failed");
        h.runAfterDelay(8, () -> {
            h.assertTrue(steam.getFluidAmount() == 10000 && machine.getReservedSteam() == 0 && !signal.active(),
                "unpowered vent sounded like condensation");
            power.generateEnergy(200, false);
        });
        h.runAfterDelay(22, () -> {
            h.assertTrue(signal.active() && signal.rate() == 200 && signal.load() > 0
                && machine.getReservedSteam() == 10000 - steam.getFluidAmount(), "wrong paid steam rate");
            var registries = h.getLevel().registryAccess();
            var tag = machine.getUpdateTag(registries);
            var listener = new mio_icif_condenser(machine.getBlockPos(), machine.getBlockState());
            listener.handleUpdateTag(tag.copy(), registries);
            h.assertTrue(listener.acousticCondensation().rate() == 200
                && !machine.saveCustomOnly(registries).contains("si_condensation"), "observer snapshot or persistence");
            tag.remove("si_condensation");
            listener.handleUpdateTag(tag, registries);
            h.assertTrue(!listener.acousticCondensation().known(), "legacy update retained a stale rate");
            h.assertTrue(steam.fill(new FluidStack(input, 2000), EXECUTE) == 2000, "second batch rejected");
        });
        boolean[] delivered = {false};
        for (int t = 55; t <= 63; t++) {
            h.runAfterDelay(t, () -> {
                if (delivered[0] || water.getFluidAmount() != 10000) return;
                delivered[0] = true;
                h.assertTrue(machine.getReservedSteam() == 0 && signal.active() && signal.rate() > 0,
                    "one-tick water handoff broke the sound");
            });
        }
        h.runAfterDelay(76, () -> {
            h.assertTrue(delivered[0] && steam.getFluidAmount() == 2000 && power.getAmount() == 100,
                "blocked condenser lost steam or consumed extra power");
            h.assertTrue(signal.known() && !signal.active() && signal.rate() == 0, "full output kept sounding");
            h.assertTrue(machine.getFluidPort().drain(100, EXECUTE).getAmount() == 100, "outlet stayed blocked");
        });
        h.runAfterDelay(83, () -> h.assertTrue(signal.active() && signal.rate() > 0
            && machine.getReservedSteam() > 0, "draining the outlet did not restart condensation"));
        h.runAfterDelay(104, () -> {
            h.assertTrue(steam.isEmpty() && machine.getReservedSteam() == 2000 && water.getFluidAmount() == 9900
                && power.getAmount() == 80, "second cycle mass or energy changed");
            h.assertTrue(!signal.active() && signal.load() == 0, "partial progress sounded active after starvation");
            h.succeed();
        });
    }

    /** A hot vent still boils water after fuel generation stops. Stored steam alone must not drive the sound. */
    @GameTest(template = "empty", timeoutTicks = 70)
    public static void steamReactorReportsLiveCyclesWithoutBurningFuel(GameTestHelper h) {
        var at = new BlockPos(2, 2, 2);
        h.setBlock(at, mio_icif_blocks.STEAM_REACTOR.get().defaultBlockState());
        var reactor = (mio_icif_steam_reactor) h.getBlockEntity(at);
        var vent = new ItemStack(mio_icif_reactors.STEAM_VENT.get());
        var part = ReactorInventory.read(vent);
        var warm = ReactorInventory.write(vent, part, part.withStored(900), false);
        h.assertTrue(reactor.getReactorItemHandler().insertItem(0, warm, false).isEmpty(), "vent rejected");
        h.assertTrue(reactor.waterTank().fill(new FluidStack(Fluids.WATER, 1000), EXECUTE) == 1000, "water rejected");
        var signal = reactor.acousticSteam();
        h.runAfterDelay(27, () -> {
            h.assertTrue(!reactor.isRunning() && reactor.fluidOutputRate() > 0, "hot vent did not boil water");
            h.assertTrue(signal.active() && signal.flow() == reactor.fluidOutputRate()
                && signal.flow() == reactor.steamTank().getFluidAmount(), "wrong cycle reading");
            var registries = h.getLevel().registryAccess();
            var listener = new mio_icif_steam_reactor(reactor.getBlockPos(), reactor.getBlockState());
            listener.handleUpdateTag(reactor.getUpdateTag(registries), registries);
            h.assertTrue(listener.acousticSteam().flow() == signal.flow(), "late listener missed residual steam");
            h.assertTrue(!reactor.saveCustomOnly(registries).contains("si_steam_cycle"), "cycle observer persisted");
            reactor.waterTank().drain(1000, EXECUTE);
        });
        h.runAfterDelay(47, () -> {
            h.assertTrue(!reactor.steamTank().isEmpty() && signal.known() && !signal.active() && signal.flow() == 0,
                "old steam sounded like new production");
            h.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 40)
    public static void unformedFusionControllerSharesItsExistingPlasmaSnapshot(GameTestHelper h) {
        var at = new BlockPos(2, 2, 2);
        h.setBlock(at, mio_icif_blocks.FUSION_CONTROLLER.get().defaultBlockState());
        h.runAfterDelay(12, () -> {
            var controller = (FusionControllerBlockEntity) h.getBlockEntity(at);
            var registries = h.getLevel().registryAccess();
            var tag = controller.getUpdateTag(registries);
            h.assertTrue(tag.contains("Fx") && !controller.saveCustomOnly(registries).contains("Fx"),
                "expected sync-only plasma snapshot");
            var listener = new FusionControllerBlockEntity(controller.getBlockPos(), controller.getBlockState());
            listener.handleUpdateTag(tag, registries);
            h.assertTrue(!listener.fx().plasma() && listener.fx().equals(controller.fx()), "phantom plasma");
            h.succeed();
        });
    }
}
