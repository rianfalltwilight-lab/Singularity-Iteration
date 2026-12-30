// SPDX-License-Identifier: Apache-2.0
package sitest.content;

import static com.miophas.singularity_iteration.common.processing.ProcessStatus.*;

import com.miophas.singularity_iteration.common.blockentity.producer.mio_icif_metal_former;
import com.miophas.singularity_iteration.common.blockentity.producer.mio_icif_metal_former_advanced;
import com.miophas.singularity_iteration.common.item.resource.mio_icif_resources;
import com.miophas.singularity_iteration.common.machine.processing.AdvancedCompressorBlockEntity;
import com.miophas.singularity_iteration.common.machine.processing.CompressorBlockEntity;
import com.miophas.singularity_iteration.common.machine.processing.MaceratorBlockEntity;
import com.miophas.singularity_iteration.common.registry.mio_icif_blocks;
import com.miophas.singularity_iteration.core.api.machine.IMachineAPI.MetalFormerMode;
import com.miophas.singularity_iteration.core.prefab.blockentity.AbstractProcessingMachineBlockEntity;
import java.util.function.IntSupplier;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.items.IItemHandlerModifiable;

/** Real server tickers and inventories. The fixture never sets progress, status, pressure or acoustic data. */
@GameTestHolder(ContentTestMod.ID)
@PrefixGameTestTemplate(false)
public final class WorkshopDiagnosisGameTests {
    private WorkshopDiagnosisGameTests() {}

    private record Rig(AbstractProcessingMachineBlockEntity machine, int in, int out,
                       IntSupplier status, IntSupplier events) {
        int trips() { return events.getAsInt(); }
        long eu() { return machine.getEnergyStorage().getAmount(); }
        ItemStack input() { return machine.getItemHandler().getStackInSlot(in); }
        ItemStack output() { return machine.getItemHandler().getStackInSlot(out); }
        void put(int slot, ItemStack stack) {
            ((IItemHandlerModifiable) machine.getItemHandler()).setStackInSlot(slot, stack);
        }
        void charge(GameTestHelper h, long amount) {
            h.assertTrue(machine.getEnergyStorage().generateEnergy(amount, false) == amount, "charge rejected");
        }
        void running(GameTestHelper h) {
            h.assertTrue(machine.isWorking() && machine.getProgress() > 0 && trips() == 0,
                "expected paid work before interruption at " + machine.getBlockPos());
        }
        void finished(GameTestHelper h, ItemStack expected, int n) {
            h.assertTrue(input().isEmpty() && ItemStack.matches(output(), expected) && !machine.isWorking()
                && eu() == 0 && trips() == n, "bad final state " + machine.getBlockPos() + " input=" + input()
                + " output=" + output() + " EU=" + eu() + " events=" + trips());
        }
    }

    private static Rig place(GameTestHelper h, int x, Block block) {
        var pos = new BlockPos(x, 2, 2);
        h.setBlock(pos, block.defaultBlockState());
        return switch (h.getBlockEntity(pos)) {
            case mio_icif_metal_former m -> new Rig(m, mio_icif_metal_former.INPUT_SLOT,
                mio_icif_metal_former.OUTPUT_SLOT, m::processStatus, m::acousticTripCount);
            case mio_icif_metal_former_advanced m -> {
                var slots = mio_icif_metal_former_advanced.getOrCreateLayout();
                yield new Rig(m, slots.getInputSlots()[0], slots.getOutputSlots()[0], m::processStatus, m::acousticTripCount);
            }
            case MaceratorBlockEntity m -> new Rig(m, m.inputSlot(), m.outputSlot(), m::processStatus, m::acousticTripCount);
            case CompressorBlockEntity m -> new Rig(m, m.inputSlot(), m.outputSlot(), m::processStatus, m::acousticTripCount);
            case AdvancedCompressorBlockEntity m -> new Rig(m, m.inputSlot(), m.outputSlot(), m::processStatus, m::acousticTripCount);
            default -> throw new AssertionError("unexpected machine");
        };
    }

    private static ItemStack wires(int count) { return new ItemStack(mio_icif_blocks.WIRE_MV.get().asItem(), count); }

    private static void mode(Rig r, MetalFormerMode mode) {
        if (r.machine instanceof mio_icif_metal_former m)
            m.setMode(mio_icif_metal_former.MetalFormerMode.valueOf(mode.name()));
        else ((mio_icif_metal_former_advanced) r.machine).setMode(mode);
    }

    private static Rig former(GameTestHelper h, int x, boolean fast, MetalFormerMode mode) {
        var r = place(h, x, fast ? mio_icif_blocks.METAL_FORMER_ADVANCED.get() : mio_icif_blocks.METAL_FORMER.get());
        mode(r, mode);
        r.put(r.in, mode == MetalFormerMode.CUTTING ? new ItemStack(mio_icif_resources.COPPER_PLATE.get())
            : new ItemStack(Items.COPPER_INGOT));
        return r;
    }

    private static void obstruct(GameTestHelper h, Rig r, ItemStack obstruction, int take) {
        long[] before = new long[2];
        h.runAfterDelay(12, () -> {
            r.running(h);
            before[0] = r.machine.getProgress();
            before[1] = r.eu();
            r.put(r.out, obstruction.copy());
        });
        h.runAfterDelay(15, () -> h.assertTrue(!r.machine.isWorking() && r.status.getAsInt() == OUTPUT_FULL
            && r.trips() == 0, "output trip before confirmation"));
        h.runAfterDelay(23, () -> h.assertTrue(r.trips() == 1, "no trip for continuous blockage"));
        h.runAfterDelay(35, () -> {
            h.assertTrue(r.trips() == 1 && r.machine.getProgress() == before[0] && r.eu() == before[1]
                && ItemStack.matches(r.output(), obstruction), "blocked recipe changed or announced twice");
            var removed = r.machine.getItemHandler().extractItem(r.out, take, false);
            h.assertTrue(removed.getCount() == take, "wrong obstructing stack");
        });
    }

    private static void cutAtBoundary(GameTestHelper h, boolean fast) {
        var r = former(h, 2, fast, MetalFormerMode.CUTTING);
        h.assertTrue(wires(1).getMaxStackSize() == 64, "fixture requires a 64-count MV wire stack");
        r.put(r.out, wires(61));
        r.charge(h, fast ? 1000 : 2000);
        // Three wires fit at 61. While cutting, put one more in. Remove just one to resume.
        obstruct(h, r, wires(62), 1);
        if (fast) {
            h.runAfterDelay(36, () -> r.charge(h, 500));
            h.runAfterDelay(46, () -> r.charge(h, 500));
        }
        h.runAfterDelay(fast ? 83 : 240, () -> { r.finished(h, wires(64), 1); h.succeed(); });
    }

    @GameTest(template = "empty", timeoutTicks = 100)
    public static void advancedCutterNeedsThreeFreeSpaces(GameTestHelper h) { cutAtBoundary(h, true); }

    @GameTest(template = "empty", timeoutTicks = 260)
    public static void basicCutterNeedsThreeFreeSpaces(GameTestHelper h) { cutAtBoundary(h, false); }

    @GameTest(template = "empty", timeoutTicks = 270)
    public static void rollingAndExtrusionRecoverOnBothTiers(GameTestHelper h) {
        for (int i = 0; i < 4; i++) {
            boolean fast = (i & 1) != 0;
            boolean roll = i < 2;
            var r = former(h, 1 + 2 * i, fast, roll ? MetalFormerMode.ROLLING : MetalFormerMode.EXTRUDING);
            r.charge(h, fast ? 600 : 120);
            h.runAfterDelay(9, () -> r.running(h));
            h.runAfterDelay(30, () -> {
                h.assertTrue(!r.machine.isWorking() && r.status.getAsInt() == NO_POWER && r.eu() == 0
                    && r.machine.getProgress() == 12 && r.trips() == 1, "expected one trip after 12 work steps");
                r.charge(h, fast ? 800 : 1880);
            });
            if (fast) h.runAfterDelay(43, () -> r.charge(h, 600));
            h.runAfterDelay(245, () -> r.finished(h,
                roll ? new ItemStack(mio_icif_resources.COPPER_PLATE.get()) : wires(3), 1));
        }
        h.runAfterDelay(250, h::succeed);
    }

    @GameTest(template = "empty", timeoutTicks = 100)
    public static void controlsAndShortStopsAreQuiet(GameTestHelper h) {
        var changed = former(h, 1, true, MetalFormerMode.CUTTING);
        var manual = former(h, 3, false, MetalFormerMode.CUTTING);
        var brief = former(h, 5, true, MetalFormerMode.CUTTING);
        var removed = former(h, 7, false, MetalFormerMode.ROLLING);
        for (var r : new Rig[]{changed, manual, brief, removed}) r.charge(h, 1000);
        h.runAfterDelay(12, () -> {
            for (var r : new Rig[]{changed, manual, brief, removed}) r.running(h);
            mode(changed, MetalFormerMode.EXTRUDING); // Copper plates cannot be extruded.
            manual.machine.setRemotelyDisabled(true);
            manual.put(manual.out, wires(64));
            brief.put(brief.out, wires(62));
            removed.put(removed.in, ItemStack.EMPTY);
        });
        h.runAfterDelay(15, () -> {
            h.assertTrue(!brief.machine.isWorking() && brief.status.getAsInt() == OUTPUT_FULL, "short jam missed");
            brief.machine.getItemHandler().extractItem(brief.out, 64, false);
            brief.charge(h, 500);
        });
        h.runAfterDelay(25, () -> brief.charge(h, 500));
        h.runAfterDelay(78, () -> {
            h.assertTrue(changed.status.getAsInt() == NO_RECIPE && changed.trips() == 0, "mode switch sounded a trip");
            h.assertTrue(!manual.machine.isWorking() && manual.trips() == 0, "remote stop sounded a trip");
            h.assertTrue(removed.status.getAsInt() == NO_INPUT && removed.trips() == 0, "empty input sounded a trip");
            brief.finished(h, wires(3), 0);
            h.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 60)
    public static void switchingProductsDoesNotCarryThePreviousRun(GameTestHelper h) {
        for (boolean fast : new boolean[]{false, true}) {
            var r = former(h, fast ? 3 : 1, fast, MetalFormerMode.ROLLING);
            r.put(r.out, new ItemStack(mio_icif_resources.COPPER_PLATE.get()));
            r.charge(h, 1000);
            h.runAfterDelay(12, () -> {
                r.running(h);
                // A valid new recipe, but the old plate in the output slot prevents the first extrusion.
                mode(r, MetalFormerMode.EXTRUDING);
            });
            h.runAfterDelay(32, () -> h.assertTrue(r.status.getAsInt() == OUTPUT_FULL && !r.machine.isWorking()
                && r.machine.getProgress() == 0 && r.trips() == 0, "previous mode armed a new recipe"));
        }
        var cold = former(h, 5, true, MetalFormerMode.CUTTING);
        cold.charge(h, 200); // Four work ticks cannot arm a trip.
        h.runAfterDelay(35, () -> {
            h.assertTrue(cold.machine.getProgress() == 4 && cold.status.getAsInt() == NO_POWER && cold.trips() == 0,
                "short startup incorrectly armed a trip");
            h.succeed();
        });
    }

    private static Rig processing(GameTestHelper h, int x, boolean mill) {
        var r = place(h, x, mill ? mio_icif_blocks.POWDER_ELC.get() : mio_icif_blocks.COMPRESSOR_ELC.get());
        r.put(r.in, mill ? new ItemStack(Items.BLAZE_ROD) : new ItemStack(Items.SAND, 4));
        return r;
    }

    private static void checkBoth(GameTestHelper h, Rig mill, Rig press) {
        h.runAfterDelay(345, () -> {
            mill.finished(h, new ItemStack(Items.BLAZE_POWDER, 5), 1);
            press.finished(h, new ItemStack(Items.SANDSTONE), 1);
            h.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 370)
    public static void millAndPressRecoverFromLowPower(GameTestHelper h) {
        var mill = processing(h, 1, true);
        var press = processing(h, 3, false);
        mill.charge(h, 24);
        press.charge(h, 60);
        h.runAfterDelay(9, () -> { mill.running(h); press.running(h); });
        h.runAfterDelay(35, () -> {
            for (var r : new Rig[]{mill, press}) {
                h.assertTrue(!r.machine.isWorking() && r.status.getAsInt() == NO_POWER && r.eu() == 0
                    && r.machine.getProgress() == 12 && r.trips() == 1, "unexpected power trip at " + r.machine.getBlockPos());
            }
            mill.charge(h, 576);
            press.charge(h, 440);
        });
        checkBoth(h, mill, press);
    }

    @GameTest(template = "empty", timeoutTicks = 370)
    public static void millAndPressRecoverFromOutputBlockage(GameTestHelper h) {
        var mill = processing(h, 1, true);
        var press = processing(h, 3, false);
        mill.charge(h, 600);
        press.charge(h, 500);
        obstruct(h, mill, new ItemStack(Items.BLAZE_POWDER, 60), 60);
        obstruct(h, press, new ItemStack(Items.SANDSTONE, 64), 64);
        checkBoth(h, mill, press);
    }

    @GameTest(template = "empty", timeoutTicks = 60)
    public static void missingFourthSandIsNotAnOutputTrip(GameTestHelper h) {
        var press = processing(h, 2, false);
        press.charge(h, 500);
        h.runAfterDelay(12, () -> {
            press.running(h);
            press.put(press.in, new ItemStack(Items.SAND, 3));
        });
        h.runAfterDelay(35, () -> {
            h.assertTrue(!press.machine.isWorking() && press.input().getCount() == 3 && press.output().isEmpty()
                && press.status.getAsInt() != OUTPUT_FULL && press.trips() == 0, "partial input misclassified as blockage");
            h.succeed();
        });
    }

    private static Rig hydraulic(GameTestHelper h, int strokes) {
        var r = place(h, 2, mio_icif_blocks.COMPRESSOR_ADVANCED_ELC.get());
        r.put(r.in, new ItemStack(Items.SAND, 4 * strokes));
        return r;
    }

    @GameTest(template = "empty", timeoutTicks = 100)
    public static void hydraulicStrokeResumesAfterOutputClears(GameTestHelper h) {
        var press = hydraulic(h, 1);
        press.charge(h, 500);
        obstruct(h, press, new ItemStack(Items.SANDSTONE, 64), 64);
        h.runAfterDelay(75, () -> { press.finished(h, new ItemStack(Items.SANDSTONE), 1); h.succeed(); });
    }

    @GameTest(template = "empty", timeoutTicks = 150)
    public static void slowChargeThenUnpoweredHydraulicStrokeIsQuiet(GameTestHelper h) {
        var press = hydraulic(h, 2);
        press.charge(h, 100);
        for (int i = 1; i <= 4; i++) {
            int expected = 100 * i;
            h.runAfterDelay(10 + 10 * i, () -> {
                h.assertTrue(press.status.getAsInt() == CHARGING && press.eu() == expected
                    && press.machine.getProgress() == 0 && press.trips() == 0, "charging sounded or consumed work");
                press.charge(h, expected == 400 ? 200 : 100);
            });
        }
        // No input power during the first stroke. 600 EU covers one stroke but not two.
        h.runAfterDelay(62, () -> {
            press.running(h);
            h.assertTrue(press.eu() > 100 && press.eu() < 600, "stroke did not draw on the accumulator");
        });
        h.runAfterDelay(90, () -> {
            h.assertTrue(press.status.getAsInt() == CHARGING && press.eu() == 100 && press.trips() == 0
                && press.machine.getProgress() == 0 && press.input().getCount() == 4
                && ItemStack.matches(press.output(), new ItemStack(Items.SANDSTONE)), "invalid wait between strokes");
            press.charge(h, 400);
        });
        h.runAfterDelay(130, () -> { press.finished(h, new ItemStack(Items.SANDSTONE, 2), 0); h.succeed(); });
    }

    @GameTest(template = "empty", timeoutTicks = 105)
    public static void emptyAccumulatorBetweenHydraulicStrokesIsQuiet(GameTestHelper h) {
        var press = hydraulic(h, 2);
        press.charge(h, 500);
        h.runAfterDelay(12, () -> press.running(h));
        h.runAfterDelay(45, () -> {
            // The first stroke spent its full budget. The next one has never started.
            h.assertTrue(press.eu() == 0 && press.machine.getProgress() == 0 && !press.machine.isWorking()
                && ItemStack.matches(press.input(), new ItemStack(Items.SAND, 4))
                && ItemStack.matches(press.output(), new ItemStack(Items.SANDSTONE)), "expected one paid stroke");
            h.assertTrue(press.trips() == 0, "an empty accumulator between strokes sounded a power trip");
            press.charge(h, 500);
        });
        h.runAfterDelay(85, () -> { press.finished(h, new ItemStack(Items.SANDSTONE, 2), 0); h.succeed(); });
    }
}
