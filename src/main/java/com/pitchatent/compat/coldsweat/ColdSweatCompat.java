package com.pitchatent.compat.coldsweat;

import com.momosoftworks.coldsweat.api.event.core.init.DefaultTempModifiersEvent;
import com.momosoftworks.coldsweat.api.event.core.registry.TempModifierRegisterEvent;
import com.momosoftworks.coldsweat.api.util.Temperature;
import com.momosoftworks.coldsweat.api.util.placement.Matcher;
import com.momosoftworks.coldsweat.api.util.placement.Mode;
import com.momosoftworks.coldsweat.api.util.placement.Order;
import com.momosoftworks.coldsweat.api.util.placement.Placement;
import com.pitchatent.PitchATentMod;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.eventbus.api.EventPriority;

/**
 * Isolated Cold Sweat compatibility bridge.
 *
 * <p>Intentionally omits {@code @Mod.EventBusSubscriber} so Forge never scans or classloads
 * Cold Sweat event types when Cold Sweat is not installed. Invoked exclusively by
 * {@link com.pitchatent.compat.ThermalCompat#init()} after verifying {@code ModList}.
 */
public final class ColdSweatCompat {
    private static boolean registered = false;

    private ColdSweatCompat() {
    }

    public static void register() {
        if (registered) {
            return;
        }
        registered = true;

        MinecraftForge.EVENT_BUS.addListener(
                EventPriority.NORMAL,
                false,
                TempModifierRegisterEvent.class,
                ColdSweatCompat::onRegisterTempModifiers
        );
        MinecraftForge.EVENT_BUS.addListener(
                EventPriority.LOW,
                false,
                DefaultTempModifiersEvent.class,
                ColdSweatCompat::onDefaultTempModifiers
        );

        PitchATentMod.LOGGER.info("Pitch A Tent: Cold Sweat thermal integration enabled.");
    }

    private static void onRegisterTempModifiers(TempModifierRegisterEvent event) {
        event.register(TentTempModifier.ID, TentTempModifier::new);
    }

    private static void onDefaultTempModifiers(DefaultTempModifiersEvent event) {
        if (!(event.getEntity() instanceof Player)) {
            return;
        }
        event.addModifier(
                Temperature.Trait.WORLD,
                new TentTempModifier(),
                Placement.of(Mode.ADD_AFTER, Order.LAST, modifier -> true).noDuplicates(Matcher.SAME_CLASS)
        );
    }
}
