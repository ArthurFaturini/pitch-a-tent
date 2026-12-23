package com.pitchatent.item;

import com.pitchatent.Config;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.function.Predicate;

/**
 * Defines the five Camping Hammer tiers, scaling durability, anvil repair material,
 * and single-hit drive chance for progressive stake/pole hammering.
 */
public enum HammerTier {
    WOOD("wood", 64, 0.15D, stack -> stack.is(ItemTags.PLANKS)),
    STONE("stone", 131, 0.35D, stack -> stack.is(ItemTags.STONE_TOOL_MATERIALS)),
    IRON("iron", 250, 0.60D, stack -> stack.is(Items.IRON_INGOT)),
    GOLD("gold", 48, 0.85D, stack -> stack.is(Items.GOLD_INGOT)),
    DIAMOND("diamond", 1561, 1.00D, stack -> stack.is(Items.DIAMOND));

    private final String serializedName;
    private final int defaultDurability;
    private final double defaultSingleHitChance;
    private final Predicate<ItemStack> repairMatcher;

    HammerTier(String serializedName, int defaultDurability, double defaultSingleHitChance, Predicate<ItemStack> repairMatcher) {
        this.serializedName = serializedName;
        this.defaultDurability = defaultDurability;
        this.defaultSingleHitChance = defaultSingleHitChance;
        this.repairMatcher = repairMatcher;
    }

    public String getSerializedName() {
        return this.serializedName;
    }

    public int getDefaultDurability() {
        return this.defaultDurability;
    }

    public double getDefaultSingleHitChance() {
        return this.defaultSingleHitChance;
    }

    public int getConfiguredDurability() {
        return Config.getHammerDurability(this);
    }

    public double getConfiguredSingleHitChance() {
        return Config.getHammerSingleHitChance(this);
    }

    public boolean isValidRepairItem(ItemStack candidate) {
        return this.repairMatcher.test(candidate);
    }
}
