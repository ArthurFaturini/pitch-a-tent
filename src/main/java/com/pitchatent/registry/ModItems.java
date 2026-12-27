package com.pitchatent.registry;

import com.pitchatent.PitchATentMod;
import com.pitchatent.item.CampingHammerItem;
import com.pitchatent.item.CampingManualItem;
import com.pitchatent.item.CanvasTarpItem;
import com.pitchatent.item.GroundsheetItem;
import com.pitchatent.item.HammerTier;
import com.pitchatent.item.SleepingBagItem;
import com.pitchatent.item.TentPoleItem;
import com.pitchatent.item.TentStakeItem;
import com.pitchatent.sleepingbag.SleepingBagTier;
import net.minecraft.world.item.Item;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public final class ModItems {
    public static final DeferredRegister<Item> ITEMS =
            DeferredRegister.create(ForgeRegistries.ITEMS, PitchATentMod.MOD_ID);

    // Keeps original v1.0 registry ID "camping_hammer" for the Wood tier to preserve existing saves
    public static final RegistryObject<Item> CAMPING_HAMMER = ITEMS.register("camping_hammer",
            () -> new CampingHammerItem(HammerTier.WOOD, new Item.Properties().durability(HammerTier.WOOD.getDefaultDurability())));

    public static final RegistryObject<Item> STONE_CAMPING_HAMMER = ITEMS.register("stone_camping_hammer",
            () -> new CampingHammerItem(HammerTier.STONE, new Item.Properties().durability(HammerTier.STONE.getDefaultDurability())));

    public static final RegistryObject<Item> IRON_CAMPING_HAMMER = ITEMS.register("iron_camping_hammer",
            () -> new CampingHammerItem(HammerTier.IRON, new Item.Properties().durability(HammerTier.IRON.getDefaultDurability())));

    public static final RegistryObject<Item> GOLDEN_CAMPING_HAMMER = ITEMS.register("golden_camping_hammer",
            () -> new CampingHammerItem(HammerTier.GOLD, new Item.Properties().durability(HammerTier.GOLD.getDefaultDurability())));

    public static final RegistryObject<Item> DIAMOND_CAMPING_HAMMER = ITEMS.register("diamond_camping_hammer",
            () -> new CampingHammerItem(HammerTier.DIAMOND, new Item.Properties().durability(HammerTier.DIAMOND.getDefaultDurability())));

    public static final RegistryObject<Item> TENT_STAKE = ITEMS.register("tent_stake",
            () -> new TentStakeItem(new Item.Properties().stacksTo(16)));

    public static final RegistryObject<Item> TENT_POLE = ITEMS.register("tent_pole",
            () -> new TentPoleItem(new Item.Properties().stacksTo(16)));

    public static final RegistryObject<Item> CANVAS_TARP = ITEMS.register("canvas_tarp",
            () -> new CanvasTarpItem(new Item.Properties().stacksTo(16)));

    public static final RegistryObject<Item> GROUNDSHEET = ITEMS.register("groundsheet",
            () -> new GroundsheetItem(new Item.Properties().stacksTo(16)));

    public static final RegistryObject<Item> SLEEPING_BAG = ITEMS.register("sleeping_bag",
            () -> new SleepingBagItem(ModBlocks.SLEEPING_BAG.get(), SleepingBagTier.BASIC, new Item.Properties().stacksTo(1)));

    public static final RegistryObject<Item> INSULATED_SLEEPING_BAG = ITEMS.register("insulated_sleeping_bag",
            () -> new SleepingBagItem(ModBlocks.INSULATED_SLEEPING_BAG.get(), SleepingBagTier.INSULATED, new Item.Properties().stacksTo(1)));

    public static final RegistryObject<Item> CAMPING_MANUAL = ITEMS.register("camping_manual",
            () -> new CampingManualItem(new Item.Properties().stacksTo(1)));

    private ModItems() {
    }
}
