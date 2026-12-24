package com.pitchatent.compat.lso;

import com.pitchatent.PitchATentMod;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import sfiomn.legendarysurvivaloverhaul.api.temperature.DynamicModifierBase;
import sfiomn.legendarysurvivaloverhaul.api.temperature.ModifierBase;
import sfiomn.legendarysurvivaloverhaul.registry.TemperatureModifierRegistry;

/**
 * Isolated Legendary Survival Overhaul compatibility bridge.
 *
 * <p>Intentionally omits {@code @Mod.EventBusSubscriber} and keeps the LSO {@link DeferredRegister}
 * instances scoped inside this class so Forge never scans or classloads LSO registry types when LSO
 * is absent. Invoked exclusively by {@link com.pitchatent.compat.ThermalCompat#init(IEventBus)}
 * after verifying {@code ModList}.
 */
public final class LsoCompat {
    public static final String ACTIVE_MODIFIER_NAME = "tent_active_microclimate";
    public static final String DYNAMIC_MODIFIER_NAME = "tent_microclimate";

    private static boolean registered = false;

    private LsoCompat() {
    }

    public static void register(IEventBus modEventBus) {
        if (registered || modEventBus == null) {
            return;
        }
        registered = true;

        DeferredRegister<ModifierBase> activeModifiers = DeferredRegister.create(
                TemperatureModifierRegistry.MODIFIERS_RESOURCE,
                PitchATentMod.MOD_ID
        );
        activeModifiers.register(ACTIVE_MODIFIER_NAME, TentLsoActiveModifier::new);
        activeModifiers.register(modEventBus);

        DeferredRegister<DynamicModifierBase> dynamicModifiers = DeferredRegister.create(
                TemperatureModifierRegistry.DYNAMIC_MODIFIERS_RESOURCE,
                PitchATentMod.MOD_ID
        );
        dynamicModifiers.register(DYNAMIC_MODIFIER_NAME, TentLsoModifier::new);
        dynamicModifiers.register(modEventBus);

        PitchATentMod.LOGGER.info("Pitch A Tent: Legendary Survival Overhaul thermal integration enabled.");
    }
}
