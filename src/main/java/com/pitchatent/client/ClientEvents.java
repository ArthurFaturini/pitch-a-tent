package com.pitchatent.client;

import com.pitchatent.PitchATentMod;
import com.pitchatent.block.ITentPartBlock;
import com.pitchatent.block.SleepingBagBlock;
import com.pitchatent.item.CanvasTarpItem;
import com.pitchatent.registry.ModBlockEntities;
import com.pitchatent.registry.ModBlocks;
import com.pitchatent.registry.ModItems;
import net.minecraft.client.color.block.BlockColors;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.MapColor;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.client.event.RegisterColorHandlersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = PitchATentMod.MOD_ID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class ClientEvents {
    private static final int SOIL_TINT_INDEX = 1;
    private static final int DEFAULT_SOIL_COLOR = 0x6E4E37;
    private static final float SOIL_DARKEN_FACTOR = 0.87F;

    private ClientEvents() {
    }

    @SubscribeEvent
    public static void onRegisterRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerBlockEntityRenderer(ModBlockEntities.TENT_CORE.get(), TentCoreRenderer::new);
    }

    @SubscribeEvent
    public static void onRegisterItemColors(RegisterColorHandlersEvent.Item event) {
        event.register(
                (stack, tintIndex) -> tintIndex == 0
                        ? CanvasTarpItem.getTintRgb(CanvasTarpItem.getColor(stack))
                        : 0xFFFFFF,
                ModItems.CANVAS_TARP.get(),
                ModItems.GROUNDSHEET.get(),
                ModItems.SLEEPING_BAG.get(),
                ModItems.INSULATED_SLEEPING_BAG.get()
        );
    }

    @SubscribeEvent
    public static void onRegisterBlockColors(RegisterColorHandlersEvent.Block event) {
        BlockColors blockColors = event.getBlockColors();
        event.register(
                (state, level, pos, tintIndex) -> {
                    if (tintIndex != SOIL_TINT_INDEX) {
                        return 0xFFFFFF;
                    }
                    if (level == null || pos == null) {
                        return DEFAULT_SOIL_COLOR;
                    }
                    BlockPos belowPos = pos.below();
                    BlockState belowState = level.getBlockState(belowPos);
                    if (belowState.isAir() || belowState.getBlock() instanceof ITentPartBlock) {
                        return DEFAULT_SOIL_COLOR;
                    }
                    int color = blockColors.getColor(belowState, level, belowPos, 0);
                    if (color == -1) {
                        MapColor mapColor = belowState.getMapColor(level, belowPos);
                        color = mapColor != null ? mapColor.col : 0;
                    }
                    if (color == 0) {
                        return DEFAULT_SOIL_COLOR;
                    }
                    int r = Math.round(((color >> 16) & 0xFF) * SOIL_DARKEN_FACTOR);
                    int g = Math.round(((color >> 8) & 0xFF) * SOIL_DARKEN_FACTOR);
                    int b = Math.round((color & 0xFF) * SOIL_DARKEN_FACTOR);
                    return (r << 16) | (g << 8) | b;
                },
                ModBlocks.TENT_STAKE.get(),
                ModBlocks.TENT_POLE.get(),
                ModBlocks.TENT_CORE.get()
        );
        event.register(
                (state, level, pos, tintIndex) -> tintIndex == 0 && state.hasProperty(SleepingBagBlock.COLOR)
                        ? CanvasTarpItem.getTintRgb(state.getValue(SleepingBagBlock.COLOR).toDyeColor())
                        : 0xFFFFFF,
                ModBlocks.SLEEPING_BAG.get(),
                ModBlocks.INSULATED_SLEEPING_BAG.get()
        );
    }
}
