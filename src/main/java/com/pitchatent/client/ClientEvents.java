package com.pitchatent.client;

import com.pitchatent.PitchATentMod;
import com.pitchatent.item.CanvasTarpItem;
import com.pitchatent.registry.ModBlockEntities;
import com.pitchatent.registry.ModItems;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.client.event.RegisterColorHandlersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = PitchATentMod.MOD_ID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class ClientEvents {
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
                ModItems.CANVAS_TARP.get()
        );
    }
}
