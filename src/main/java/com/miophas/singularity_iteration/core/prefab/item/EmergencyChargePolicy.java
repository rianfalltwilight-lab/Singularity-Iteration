package com.miophas.singularity_iteration.core.prefab.item;

import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * Policy for the vanilla item that a discharge slot can use as a single-use energy source.
 *
 * <p>The default is redstone as emergency fuel. This is the same as the behavior before the migration.
 * The host can replace it during setup, so the slot and charge logic of core does not hard-code one item.
 * The settings are one immutable value, so all methods are safe to call from any thread without a lock.
 */
public final class EmergencyChargePolicy {

    public static final long DEFAULT_ENERGY_VALUE = 800L;
    public static final int DEFAULT_STACK_LIMIT = 64;

    private record Settings(Item item, long energyValue, int stackLimit) {}

    private static volatile Settings settings = defaults();

    private EmergencyChargePolicy() {}

    private static Settings defaults() {
        return new Settings(Items.REDSTONE, DEFAULT_ENERGY_VALUE, DEFAULT_STACK_LIMIT);
    }

    public static void configure(Item emergencyItem, long euPerItem, int maxStack) {
        if (emergencyItem == null) throw new IllegalArgumentException("emergency item");
        if (euPerItem <= 0 || maxStack <= 0) throw new IllegalArgumentException("emergency charge settings");
        settings = new Settings(emergencyItem, euPerItem, maxStack);
    }

    public static void reset() {
        settings = defaults();
    }

    public static boolean applies(ItemStack stack) {
        return stack != null && !stack.isEmpty() && stack.getItem() == settings.item();
    }

    public static long energyPerItem() {
        return settings.energyValue();
    }

    public static int stackLimit() {
        return settings.stackLimit();
    }

    /**
     * The discharge slot allows a larger stack size for the emergency fuel.
     * Other discharge items keep the default limit.
     */
    public static int stackLimitFor(ItemStack stack, int defaultLimit) {
        Settings current = settings;
        return stack != null && !stack.isEmpty() && stack.getItem() == current.item() ? current.stackLimit() : defaultLimit;
    }
}
