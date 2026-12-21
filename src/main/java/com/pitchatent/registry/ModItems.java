package com.pitchatent.registry;

import com.pitchatent.PitchATentMod;
import com.pitchatent.item.CampingHammerItem;
import com.pitchatent.item.CanvasTarpItem;
import com.pitchatent.item.TentPoleItem;
import com.pitchatent.item.TentStakeItem;
import net.minecraft.world.item.Item;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public final class ModItems {
    public static final DeferredRegister<Item> ITEMS =
            DeferredRegister.create(ForgeRegistries.ITEMS, PitchATentMod.MOD_ID);

    public static final RegistryObject<Item> CAMPING_HAMMER = ITEMS.register("camping_hammer",
            () -> new CampingHammerItem(new Item.Properties().stacksTo(1)));

    public static final RegistryObject<Item> TENT_STAKE = ITEMS.register("tent_stake",
            () -> new TentStakeItem(new Item.Properties().stacksTo(16)));

    public static final RegistryObject<Item> TENT_POLE = ITEMS.register("tent_pole",
            () -> new TentPoleItem(new Item.Properties().stacksTo(16)));

    public static final RegistryObject<Item> CANVAS_TARP = ITEMS.register("canvas_tarp",
            () -> new CanvasTarpItem(new Item.Properties().stacksTo(16)));

    private ModItems() {
    }
}
