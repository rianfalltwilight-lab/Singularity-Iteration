package sitest.content;

import com.miophas.singularity_iteration.common.machine.MachineDefinition;
import com.miophas.singularity_iteration.common.machine.StandardMachines;
import com.miophas.singularity_iteration.core.prefab.blockentity.AbstractProcessingMachineBlockEntity;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.IItemHandlerModifiable;
import net.neoforged.neoforge.items.ItemStackHandler;

/** Automation inserts are decided by the slot contents first; the answers stay those of the full check. */
@GameTestHolder(ContentTestMod.ID)
@PrefixGameTestTemplate(false)
public final class AutomationInsertGameTests {
    private AutomationInsertGameTests() {}

    private static ItemStack named(ItemStack stack) {
        stack.set(DataComponents.CUSTOM_NAME, Component.literal("other"));
        return stack;
    }

    /** Every slot of every standard machine, with every content, against the rules written out one after the other. */
    @GameTest(template = "empty", timeoutTicks = 40)
    public static void theFastPathAnswersLikeTheFullCheck(GameTestHelper h) {
        List<ItemStack> offered = List.of(new ItemStack(Items.RAW_IRON, 16), named(new ItemStack(Items.RAW_IRON, 16)),
            new ItemStack(Items.COBBLESTONE, 64), new ItemStack(Items.REDSTONE, 8), new ItemStack(Items.WATER_BUCKET), new ItemStack(Items.DIRT));
        List<ItemStack> held = new ArrayList<>(List.of(ItemStack.EMPTY));
        for (ItemStack stack : offered) {
            held.add(stack.copyWithCount(1));
            held.add(stack.copyWithCount(stack.getMaxStackSize()));
        }
        List<String> wrong = new ArrayList<>();
        int taken = 0;
        BlockPos at = new BlockPos(1, 2, 1);
        for (MachineDefinition<?> d : StandardMachines.ALL) {
            h.setBlock(at, BuiltInRegistries.BLOCK.get(ResourceLocation.fromNamespaceAndPath("mio_icif", d.id())));
            BlockEntity placed = h.getBlockEntity(at);
            if (!(placed instanceof AbstractProcessingMachineBlockEntity be) || !(be.getItemHandler() instanceof IItemHandlerModifiable items)) continue;
            IItemHandler side = h.getLevel().getCapability(Capabilities.ItemHandler.BLOCK, h.absolutePos(at), Direction.UP);
            if (side == null || side.getSlots() != items.getSlots()) continue;
            for (int slot = 0; slot < items.getSlots(); slot++) {
                for (ItemStack content : held) {
                    items.setStackInSlot(slot, content.copy());
                    for (ItemStack stack : offered) {
                        int limit = Math.min(items.getSlotLimit(slot), stack.getMaxStackSize());
                        var plain = new ItemStackHandler(1) {
                            @Override public int getSlotLimit(int ignored) { return limit; }
                        };
                        plain.setStackInSlot(0, content.copy());
                        boolean allowed = be.canPlaceItemThroughFace(slot, stack, Direction.UP) && items.isItemValid(slot, stack);
                        ItemStack expected = allowed ? plain.insertItem(0, stack, true) : stack;
                        ItemStack actual = side.insertItem(slot, stack, true);
                        if (!ItemStack.matches(expected, actual)) wrong.add(d.id() + " slot " + slot + " holding " + content + " offered " + stack
                            + ": left " + actual + ", expected " + expected);
                        if (actual.getCount() < stack.getCount()) taken++;
                    }
                }
                items.setStackInSlot(slot, ItemStack.EMPTY);
            }
            h.setBlock(at, net.minecraft.world.level.block.Blocks.AIR);
        }
        h.assertTrue(wrong.isEmpty(), wrong.size() + " wrong, first: " + (wrong.isEmpty() ? "" : wrong.getFirst()));
        h.assertTrue(taken > 0, "no machine took anything, so the test shows nothing");
        h.succeed();
    }
}
