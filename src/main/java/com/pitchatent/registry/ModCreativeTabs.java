package com.pitchatent.registry;

import com.pitchatent.PitchATentMod;
import com.pitchatent.item.CanvasTarpItem;
import com.pitchatent.item.GroundsheetItem;
import com.pitchatent.item.SleepingBagItem;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.RegistryObject;

public final class ModCreativeTabs {
    public static final DeferredRegister<CreativeModeTab> CREATIVE_MODE_TABS =
            DeferredRegister.create(Registries.CREATIVE_MODE_TAB, PitchATentMod.MOD_ID);

    public static final RegistryObject<CreativeModeTab> PITCHATENT_TAB = CREATIVE_MODE_TABS.register("pitchatent_tab",
            () -> CreativeModeTab.builder()
                    .withTabsBefore(CreativeModeTabs.TOOLS_AND_UTILITIES)
                    .title(Component.translatable("itemGroup." + PitchATentMod.MOD_ID))
                    .icon(() -> ModItems.CAMPING_HAMMER.get().getDefaultInstance())
                    .displayItems((parameters, output) -> {
                        output.accept(ModItems.CAMPING_MANUAL.get());
                        output.accept(ModItems.CAMPING_HAMMER.get());
                        output.accept(ModItems.STONE_CAMPING_HAMMER.get());
                        output.accept(ModItems.IRON_CAMPING_HAMMER.get());
                        output.accept(ModItems.GOLDEN_CAMPING_HAMMER.get());
                        output.accept(ModItems.DIAMOND_CAMPING_HAMMER.get());
                        output.accept(ModItems.TENT_STAKE.get());
                        output.accept(ModItems.TENT_POLE.get());
                        output.accept(ModItems.CANVAS_TARP.get());
                        for (DyeColor color : DyeColor.values()) {
                            output.accept(CanvasTarpItem.setColor(new ItemStack(ModItems.CANVAS_TARP.get()), color));
                        }
                        output.accept(ModItems.GROUNDSHEET.get());
                        for (DyeColor color : DyeColor.values()) {
                            output.accept(GroundsheetItem.setColor(new ItemStack(ModItems.GROUNDSHEET.get()), color));
                        }
                        output.accept(ModItems.SLEEPING_BAG.get());
                        for (DyeColor color : DyeColor.values()) {
                            output.accept(SleepingBagItem.setColor(new ItemStack(ModItems.SLEEPING_BAG.get()), color));
                        }
                        output.accept(ModItems.INSULATED_SLEEPING_BAG.get());
                        for (DyeColor color : DyeColor.values()) {
                            output.accept(SleepingBagItem.setColor(new ItemStack(ModItems.INSULATED_SLEEPING_BAG.get()), color));
                        }
                    })
                    .build());

    private ModCreativeTabs() {
    }
}
