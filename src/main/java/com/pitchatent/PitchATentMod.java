package com.pitchatent;

import com.mojang.logging.LogUtils;
import com.pitchatent.registry.ModBlockEntities;
import com.pitchatent.registry.ModBlocks;
import com.pitchatent.registry.ModCreativeTabs;
import com.pitchatent.registry.ModItems;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.config.ModConfig;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import org.slf4j.Logger;

@Mod(PitchATentMod.MOD_ID)
public class PitchATentMod {
    public static final String MOD_ID = "pitchatent";
    public static final Logger LOGGER = LogUtils.getLogger();

    public PitchATentMod(FMLJavaModLoadingContext context) {
        IEventBus modEventBus = context.getModEventBus();

        ModBlocks.BLOCKS.register(modEventBus);
        ModBlockEntities.BLOCK_ENTITIES.register(modEventBus);
        ModItems.ITEMS.register(modEventBus);
        ModCreativeTabs.CREATIVE_MODE_TABS.register(modEventBus);

        context.registerConfig(ModConfig.Type.COMMON, Config.SPEC);
    }
}
