// SPDX-License-Identifier: Apache-2.0
package sitest.content;

import com.miophas.singularity_iteration.common.machine.processing.AdvancedMaceratorBlockEntity;
import com.miophas.singularity_iteration.common.processing.ProcessStatus;
import com.miophas.singularity_iteration.common.registry.mio_icif_blocks;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.items.IItemHandlerModifiable;

@GameTestHolder(ContentTestMod.ID)
@PrefixGameTestTemplate(false)
public final class CycloneDiagnosisGameTests {
    private CycloneDiagnosisGameTests() {}

    private static AdvancedMaceratorBlockEntity start(GameTestHelper h, long energy) {
        var position = new BlockPos(2, 2, 2);
        h.setBlock(position, mio_icif_blocks.POWDER_ADVANCED_ELC.get().defaultBlockState());
        var mill = (AdvancedMaceratorBlockEntity)h.getBlockEntity(position);
        mill.setHoldSpeed(false);
        h.assertTrue(mill.getEnergyStorage().generateEnergy(energy, false) == energy, "initial charge rejected");
        var remainder = mill.getItemHandler().insertItem(AdvancedMaceratorBlockEntity.INPUT_SLOT,
            new ItemStack(Items.BLAZE_ROD), false);
        h.assertTrue(remainder.isEmpty(), "rod rejected");
        return mill;
    }

    private static void running(GameTestHelper h, AdvancedMaceratorBlockEntity mill) {
        h.assertTrue(mill.isWorking() && mill.getProgress() > 0 && mill.getRotorSpeed() > 0
            && mill.acousticTripCount() == 0, "the machine must have started grinding before interruption");
    }

    private static void obstruct(AdvancedMaceratorBlockEntity mill) {
        // Four free spaces cannot accommodate a five-powder result.
        ((IItemHandlerModifiable)mill.getItemHandler()).setStackInSlot(AdvancedMaceratorBlockEntity.OUTPUT_SLOT,
            new ItemStack(Items.BLAZE_POWDER, 60));
    }

    private static void completed(GameTestHelper h, AdvancedMaceratorBlockEntity mill, int events) {
        h.assertTrue(mill.getInputItem().isEmpty() && mill.getOutputItem().is(Items.BLAZE_POWDER)
            && mill.getOutputItem().getCount() == 5 && !mill.isWorking(), "one rod must yield exactly five powder");
        h.assertTrue(mill.acousticTripCount() == events, "unexpected trip count " + mill.acousticTripCount());
        h.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 320)
    public static void depletedCycloneReportsOnceThenResumes(GameTestHelper h) {
        var mill = start(h, 120);
        h.runAfterDelay(40, () -> running(h, mill));
        h.runAfterDelay(90, () -> {
            h.assertTrue(mill.processStatus() == ProcessStatus.NO_POWER && mill.getEnergyStorage().getAmount() == 0
                && mill.getProgress() == 10 && !mill.isWorking() && mill.getRotorSpeed() > 0,
                "ten paid work steps should leave the rotor coasting without power");
            h.assertTrue(mill.acousticTripCount() == 1, "missing power trip");
        });
        h.runAfterDelay(125, () -> {
            h.assertTrue(mill.acousticTripCount() == 1 && mill.getOutputItem().isEmpty(), "repeat power trip or free output");
            mill.getEnergyStorage().generateEnergy(360, false);
        });
        h.runAfterDelay(290, () -> completed(h, mill, 1));
    }

    @GameTest(template = "empty", timeoutTicks = 310)
    public static void partialOutputStackBlocksTheNextBatch(GameTestHelper h) {
        var mill = start(h, 600);
        long[] before = new long[2];
        h.runAfterDelay(50, () -> {
            running(h, mill);
            before[0] = mill.getProgress();
            before[1] = mill.getEnergyStorage().getAmount();
            obstruct(mill);
        });
        h.runAfterDelay(53, () -> h.assertTrue(mill.acousticTripCount() == 0 && !mill.isWorking(),
            "blocked for less than the confirmation window"));
        h.runAfterDelay(60, () -> h.assertTrue(mill.processStatus() == ProcessStatus.OUTPUT_FULL
            && mill.acousticTripCount() == 1, "missing output trip"));
        h.runAfterDelay(100, () -> {
            h.assertTrue(mill.acousticTripCount() == 1 && mill.getInputItem().is(Items.BLAZE_ROD)
                && mill.getProgress() == before[0] && mill.getEnergyStorage().getAmount() == before[1],
                "obstruction repeated a trip, advanced the recipe or drained EU");
            var removed = mill.getItemHandler().extractItem(AdvancedMaceratorBlockEntity.OUTPUT_SLOT, 64, false);
            h.assertTrue(removed.getCount() == 60, "obstruction changed before removal");
        });
        h.runAfterDelay(275, () -> completed(h, mill, 1));
    }

    @GameTest(template = "empty", timeoutTicks = 245)
    public static void shortObstructionThenEmptyHeldRotorIsQuiet(GameTestHelper h) {
        var mill = start(h, 740);
        h.runAfterDelay(45, () -> {
            running(h, mill);
            obstruct(mill);
        });
        h.runAfterDelay(48, () -> {
            h.assertTrue(mill.processStatus() == ProcessStatus.OUTPUT_FULL && !mill.isWorking(), "short obstruction missed");
            mill.getItemHandler().extractItem(AdvancedMaceratorBlockEntity.OUTPUT_SLOT, 64, false);
            mill.setHoldSpeed(true);
        });
        h.runAfterDelay(210, () -> {
            h.assertTrue(mill.isHolding() && mill.processStatus() == ProcessStatus.NO_INPUT, "expected powered idle rotor");
            completed(h, mill, 0);
        });
    }

    @GameTest(template = "empty", timeoutTicks = 120)
    public static void remoteShutdownMasksAnObstructedOutlet(GameTestHelper h) {
        var mill = start(h, 600);
        h.runAfterDelay(50, () -> {
            running(h, mill);
            mill.setRemotelyDisabled(true);
            obstruct(mill);
        });
        h.runAfterDelay(90, () -> {
            h.assertTrue(mill.isRemotelyDisabled() && !mill.isWorking() && mill.acousticTripCount() == 0,
                "intentional remote stop reported as an output trip");
            h.succeed();
        });
    }
}
