package com.pitchatent.registry;

import com.pitchatent.PitchATentMod;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.CreativeModeTabs;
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
                        output.accept(ModItems.CAMPING_HAMMER.get());
                        output.accept(ModItems.TENT_STAKE.get());
                        output.accept(ModItems.TENT_POLE.get());
                        output.accept(ModItems.CANVAS_TARP.get());
                    })
                    .build());

    private ModCreativeTabs() {
    }
}
