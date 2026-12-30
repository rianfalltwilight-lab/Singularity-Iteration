// SPDX-License-Identifier: Apache-2.0
package sitest.content;

import com.miophas.singularity_iteration.common.block.environment.fluid.mio_icif_fluids;
import com.miophas.singularity_iteration.common.block.transformer.mio_icif_block_transformer;
import com.miophas.singularity_iteration.common.blockentity.build.mio_icif_tank_entity;
import com.miophas.singularity_iteration.common.blockentity.generator.mio_icif_diesel_generator;
import com.miophas.singularity_iteration.common.blockentity.producer.mio_icif_barrel_entity;
import com.miophas.singularity_iteration.common.blockentity.producer.mio_icif_fluid_distributor_elc;
import com.miophas.singularity_iteration.common.blockentity.producer.mio_icif_fluid_regulator_elc;
import com.miophas.singularity_iteration.common.blockentity.producer.mio_icif_item_buffer_elc;
import com.miophas.singularity_iteration.common.blockentity.producer.mio_icif_item_distributor_elc;
import com.miophas.singularity_iteration.common.blockentity.producer.mio_icif_pattern_storage;
import com.miophas.singularity_iteration.common.blockentity.producer.mio_icif_sorter_elc;
import com.miophas.singularity_iteration.common.blockentity.producer.mio_icif_weighted_fluid_distributor_elc;
import com.miophas.singularity_iteration.common.machine.processing.AdvancedMaceratorBlockEntity;
import com.miophas.singularity_iteration.common.machine.processing.WorkshopActivity;
import com.miophas.singularity_iteration.common.registry.mio_icif_blocks;
import com.miophas.singularity_iteration.core.platform.neoforge.energy.IndependentTransformerBlockEntity;
import com.miophas.singularity_iteration.core.runtime.uu.UuScanResult;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.Container;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(ContentTestMod.ID)
@PrefixGameTestTemplate(false)
public final class WorkshopGridTruthGameTests {
    private WorkshopGridTruthGameTests() {}

    private static BlockEntity lateListener(GameTestHelper h, BlockEntity be, String key) {
        var registries = h.getLevel().registryAccess();
        var state = be.getBlockState();
        var mirror = ((EntityBlock) state.getBlock()).newBlockEntity(be.getBlockPos(), state);
        h.assertTrue(!be.saveCustomOnly(registries).contains(key), "observer data entered the save: " + key);
        mirror.handleUpdateTag(be.getUpdateTag(registries), registries);
        return mirror;
    }

    @GameTest(template = "empty", timeoutTicks = 50)
    public static void allSixStepUpFlagsAreSilentWithoutFlow(GameTestHelper h) {
        var tiers = List.of(mio_icif_blocks.TRANSFORMER_LV_MV.get(), mio_icif_blocks.TRANSFORMER_MV_HV.get(),
            mio_icif_blocks.TRANSFORMER_HV_EV.get(), mio_icif_blocks.TRANSFORMER_EV_SC.get(),
            mio_icif_blocks.TRANSFORMER_IV_LUV.get(), mio_icif_blocks.TRANSFORMER_LUV_ZPMV.get());
        for (int i = 0; i < tiers.size(); i++) {
            var at = new BlockPos(1 + i % 3 * 2, 2, 1 + i / 3 * 2);
            h.setBlock(at, tiers.get(i).defaultBlockState());
            ((IndependentTransformerBlockEntity) h.getBlockEntity(at)).setSavedMode(0);
        }
        h.runAfterDelay(23, () -> {
            for (int i = 0; i < tiers.size(); i++) {
                var at = new BlockPos(1 + i % 3 * 2, 2, 1 + i / 3 * 2);
                var transformer = (IndependentTransformerBlockEntity) h.getBlockEntity(at);
                h.assertTrue(h.getBlockState(at).getValue(mio_icif_block_transformer.ACTIVE)
                    && transformer.throughputRatio() == 0, "step-up mode simulated load at " + at);
            }
            h.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 190)
    public static void stepDownFollowsTheFeederAndStopsAfterDisconnection(GameTestHelper h) {
        var source = new BlockPos(1, 2, 3);
        var cable = mio_icif_blocks.SUPERCONDUCTING_CABLE.get().defaultBlockState();
        h.setBlock(source, mio_icif_blocks.DIESEL_GENERATOR.get().defaultBlockState());
        h.setBlock(source.east(2), mio_icif_blocks.TRANSFORMER_MV_HV.get().defaultBlockState()
            .setValue(mio_icif_block_transformer.FACING, Direction.WEST));
        h.setBlock(source.east(3), cable);
        h.setBlock(source.east(4), mio_icif_blocks.POWDER_ADVANCED_ELC.get().defaultBlockState());
        var diesel = (mio_icif_diesel_generator) h.getBlockEntity(source);
        var transformer = (IndependentTransformerBlockEntity) h.getBlockEntity(source.east(2));
        var mill = (AdvancedMaceratorBlockEntity) h.getBlockEntity(source.east(4));
        diesel.getFuelTank().fill(new FluidStack(mio_icif_fluids.DIESELOIL.get(), 1000), IFluidHandler.FluidAction.EXECUTE);
        mill.getItemHandler().insertItem(AdvancedMaceratorBlockEntity.INPUT_SLOT, new ItemStack(Items.BLAZE_ROD), false);
        boolean[] observed = {false};
        h.onEachTick(() -> {
            if (observed[0] || transformer.throughputRatio() == 0) return;
            var mirror = (IndependentTransformerBlockEntity) lateListener(h, transformer, "si_throughput");
            h.assertTrue(!transformer.stepUpNow() && mirror.throughputRatio() == transformer.throughputRatio()
                && mirror.throughputRatio() <= 1, "incorrect loaded step-down reading");
            observed[0] = true;
        });
        h.runAfterDelay(50, () -> {
            h.assertTrue(!observed[0], "disconnected feeder moved energy");
            h.setBlock(source.east(), cable);
        });
        h.runAfterDelay(110, () -> {
            h.assertTrue(observed[0] && mill.getEnergyStorage().getAmount() > 0, "missing load on real feeder");
            h.setBlock(source.east(), Blocks.AIR);
            h.setBlock(source.east(3), Blocks.AIR);
        });
        h.runAfterDelay(150, () -> {
            h.assertTrue(transformer.throughputRatio() == 0, "load stayed on after disconnection");
            h.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 80)
    public static void logisticsNeedsSuccessfulItemTransfers(GameTestHelper h) {
        var a = new BlockPos(1, 2, 1);
        var b = a.east(2);
        var c = a.east(4);
        h.setBlock(a, mio_icif_blocks.SORTER_ELC.get().defaultBlockState());
        h.setBlock(b, mio_icif_blocks.ITEM_DISTRIBUTOR_ELC.get().defaultBlockState());
        h.setBlock(c, mio_icif_blocks.ITEM_BUFFER_ELC.get().defaultBlockState());
        mio_icif_sorter_elc sorter = h.getBlockEntity(a);
        mio_icif_item_distributor_elc distributor = h.getBlockEntity(b);
        mio_icif_item_buffer_elc buffer = h.getBlockEntity(c);
        var machines = List.<WorkshopActivity.Source>of(sorter, distributor, buffer);
        sorter.getEnergyStorageInternal().setStored(1000);
        sorter.getItemHandler().insertItem(mio_icif_sorter_elc.BUFFER_SLOT_START, new ItemStack(Items.DIRT), false);
        distributor.setPriority(List.of(Direction.DOWN));
        distributor.getItemHandler().insertItem(0, new ItemStack(Items.STONE), false);
        buffer.getItemHandler().setStackInSlot(mio_icif_item_buffer_elc.UPGRADE_SLOT_1, new ItemStack(
            BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath("mio_icif", "upgrade/pulling_upgrade"))));
        h.runAfterDelay(12, () -> {
            for (var machine : machines) h.assertTrue(machine.acousticActivity() == 0, "blocked servo: " + machine);
            for (var loc : List.of(a, b, c)) h.setBlock(loc.below(), Blocks.BARREL);
            ((Container) h.getBlockEntity(c.below())).setItem(0, new ItemStack(Items.COAL));
        });
        h.runAfterDelay(19, () -> {
            h.assertTrue(((Container) h.getBlockEntity(a.below())).countItem(Items.DIRT) == 1
                && ((Container) h.getBlockEntity(b.below())).countItem(Items.STONE) == 1
                && buffer.getItemHandler().getStackInSlot(0).is(Items.COAL), "unexpected transfer destination");
            for (var machine : machines) {
                var mirror = (WorkshopActivity.Source) lateListener(h, (BlockEntity) machine, "si_activity");
                h.assertTrue(machine.acousticActivity() == 1 && mirror.acousticActivity() == 1, "missed move: " + machine);
            }
        });
        h.runAfterDelay(45, () -> {
            for (var machine : machines) h.assertTrue(machine.acousticActivity() == 0, "stuck servo: " + machine);
            h.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 75)
    public static void valvesFollowAcceptedFluidAndNotTheConcentrateLamp(GameTestHelper h) {
        var a = new BlockPos(1, 2, 3);
        var b = a.east(2);
        var c = a.east(4);
        h.setBlock(a, mio_icif_blocks.FLUID_DISTRIBUTOR_ELC.get().defaultBlockState());
        h.setBlock(b, mio_icif_blocks.WEIGHTED_FLUID_DISTRIBUTOR_ELC.get().defaultBlockState());
        h.setBlock(c, mio_icif_blocks.FLUID_REGULATOR_ELC.get().defaultBlockState());
        mio_icif_fluid_distributor_elc plain = h.getBlockEntity(a);
        mio_icif_weighted_fluid_distributor_elc weighted = h.getBlockEntity(b);
        mio_icif_fluid_regulator_elc regulator = h.getBlockEntity(c);
        var valves = List.<WorkshopActivity.Source>of(plain, weighted, regulator);
        var targets = List.of(a.relative(plain.getFacing()), b.below(), c.relative(regulator.getFacing()));
        plain.setActive(true);
        weighted.setPriority(List.of(Direction.DOWN));
        regulator.setOutputmb(500);
        regulator.setMode(1);
        regulator.getEnergyStorageInternal().setStored(1000);
        for (var tank : List.of(plain.getFluidTank(), weighted.getFluidTank(), regulator.getFluidTank()))
            tank.setFluid(new FluidStack(Fluids.WATER, 1000));
        h.runAfterDelay(12, () -> {
            h.assertTrue(plain.isActive(), "missing concentrate mode");
            for (var valve : valves) h.assertTrue(valve.acousticActivity() == 0, "blocked valve: " + valve);
            for (var at : targets) h.setBlock(at, mio_icif_blocks.BRONZE_TANK.get().defaultBlockState());
        });
        h.runAfterDelay(19, () -> {
            for (var at : targets) {
                mio_icif_tank_entity tank = h.getBlockEntity(at);
                h.assertTrue(tank.getFluidTank().getFluidAmount() == 1000, "unexpected transfer at " + at);
            }
            for (var valve : valves) {
                var mirror = (WorkshopActivity.Source) lateListener(h, (BlockEntity) valve, "si_activity");
                h.assertTrue(mirror.acousticActivity() == 1, "missed water transfer: " + valve);
            }
        });
        h.runAfterDelay(45, () -> {
            h.assertTrue(plain.isActive(), "concentrate mode was changed");
            for (var valve : valves) h.assertTrue(valve.acousticActivity() == 0, "empty valve: " + valve);
            h.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 60)
    public static void tappingAndCompletionStopFermentation(GameTestHelper h) {
        var at = new BlockPos(2, 2, 2);
        h.setBlock(at, mio_icif_blocks.BARREL.get().defaultBlockState());
        mio_icif_barrel_entity barrel = h.getBlockEntity(at);
        barrel.type = mio_icif_barrel_entity.TYPE_RUM;
        barrel.boozeAmount = 1;
        h.runAfterDelay(5, () -> {
            var mirror = (mio_icif_barrel_entity) lateListener(h, barrel, "si_activity");
            h.assertTrue(barrel.age > 0 && mirror.acousticActivity() == 1, "fermenting barrel was silent");
            barrel.treetapSide = 2;
        });
        h.runAfterDelay(12, () -> {
            h.assertTrue(barrel.acousticActivity() == 0 && barrel.getBrewProgressPercent() < 100, "tap did not pause brewing");
            barrel.treetapSide = 0;
        });
        h.runAfterDelay(15, () -> h.assertTrue(barrel.acousticActivity() == 1, "brew did not resume"));
        h.runAfterDelay(32, () -> {
            h.assertTrue(barrel.getBrewProgressPercent() == 100 && barrel.acousticActivity() == 0, "finished rum bubbling");
            h.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 60)
    public static void patternWritesIgnoreDuplicatesAndNavigation(GameTestHelper h) {
        var at = new BlockPos(2, 2, 2);
        h.setBlock(at, mio_icif_blocks.PATTERN_STORAGE.get().defaultBlockState());
        mio_icif_pattern_storage storage = h.getBlockEntity(at);
        var gold = new UuScanResult(new ItemStack(Items.GOLD_INGOT), .5, 844_800L);
        h.assertTrue(storage.storePattern(gold) && storage.storePattern(gold), "gold rejected");
        h.assertTrue(storage.storePattern(new UuScanResult(new ItemStack(Items.IRON_INGOT), .5, 844_800L)), "iron rejected");
        storage.nextPattern();
        h.runAfterDelay(10, () -> {
            var mirror = (mio_icif_pattern_storage) lateListener(h, storage, "si_pattern_writes");
            h.assertTrue(storage.acousticOperations() == 2 && mirror.acousticOperations() == 2, "wrong write count");
            storage.clear();
            storage.clear();
        });
        h.runAfterDelay(20, () -> {
            h.assertTrue(storage.acousticOperations() == 3, "empty clear was audible");
            h.succeed();
        });
    }
}
