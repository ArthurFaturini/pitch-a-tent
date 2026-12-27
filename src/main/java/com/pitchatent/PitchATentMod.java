package com.pitchatent;

import com.mojang.logging.LogUtils;
import com.pitchatent.advancement.TentActionTrigger;
import com.pitchatent.compat.ThermalCompat;
import com.pitchatent.item.CanvasTarpItem;
import com.pitchatent.network.ModNetwork;
import com.pitchatent.registry.ModBlockEntities;
import com.pitchatent.registry.ModBlocks;
import com.pitchatent.registry.ModCreativeTabs;
import com.pitchatent.registry.ModCriteriaTriggers;
import com.pitchatent.registry.ModItems;
import com.pitchatent.registry.ModRecipeSerializers;
import com.pitchatent.tent.GroundsheetState;
import net.minecraft.core.cauldron.CauldronInteraction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.stats.Stats;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.LayeredCauldronBlock;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.ModLoadingContext;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.config.ModConfig;
import net.minecraftforge.fml.event.lifecycle.FMLCommonSetupEvent;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import org.slf4j.Logger;

@Mod(PitchATentMod.MOD_ID)
public class PitchATentMod {
    public static final String MOD_ID = "pitchatent";
    public static final Logger LOGGER = LogUtils.getLogger();

    @SuppressWarnings("removal")
    public PitchATentMod() {
        IEventBus modEventBus = FMLJavaModLoadingContext.get().getModEventBus();

        ModBlocks.BLOCKS.register(modEventBus);
        ModBlockEntities.BLOCK_ENTITIES.register(modEventBus);
        ModItems.ITEMS.register(modEventBus);
        ModRecipeSerializers.RECIPE_SERIALIZERS.register(modEventBus);
        ModCreativeTabs.CREATIVE_MODE_TABS.register(modEventBus);

        modEventBus.addListener(this::commonSetup);

        ModLoadingContext.get().registerConfig(ModConfig.Type.SERVER, Config.SPEC);

        ThermalCompat.init(modEventBus);
    }

    private void commonSetup(final FMLCommonSetupEvent event) {
        event.enqueueWork(() -> {
            ModCriteriaTriggers.register();
            ModNetwork.register();
            PitchATentMod.registerCauldronInteractions();
        });
    }

    private static void registerCauldronInteractions() {
        CauldronInteraction washFabric = (state, level, pos, player, hand, stack) -> {
            if (CanvasTarpItem.getColor(stack) == null) {
                return InteractionResult.PASS;
            }
            if (!level.isClientSide) {
                if (stack.getCount() == 1) {
                    GroundsheetState.washColorTag(stack.getTag());
                    if (stack.getTag() != null && stack.getTag().isEmpty()) {
                        stack.setTag(null);
                    }
                } else {
                    ItemStack washed = CanvasTarpItem.setColor(stack.copyWithCount(1), null);
                    stack.shrink(1);
                    if (!player.getInventory().add(washed) && !washed.isEmpty()) {
                        player.drop(washed, false);
                    }
                }
                player.awardStat(Stats.CLEAN_ARMOR);
                if (player instanceof ServerPlayer serverPlayer) {
                    ModCriteriaTriggers.TENT_ACTION.trigger(serverPlayer, TentActionTrigger.Action.WASH_FABRIC);
                }
                LayeredCauldronBlock.lowerFillLevel(state, level, pos);
                level.playSound(null, pos, SoundEvents.GENERIC_SPLASH, SoundSource.BLOCKS, 0.7F, 1.15F);
            }
            return InteractionResult.sidedSuccess(level.isClientSide);
        };
        CauldronInteraction.WATER.put(ModItems.CANVAS_TARP.get(), washFabric);
        CauldronInteraction.WATER.put(ModItems.GROUNDSHEET.get(), washFabric);
        CauldronInteraction.WATER.put(ModItems.SLEEPING_BAG.get(), washFabric);
        CauldronInteraction.WATER.put(ModItems.INSULATED_SLEEPING_BAG.get(), washFabric);
    }
}
