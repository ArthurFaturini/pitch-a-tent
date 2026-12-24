package com.pitchatent.compat;

import com.pitchatent.compat.coldsweat.ColdSweatCompat;
import com.pitchatent.compat.lso.LsoCompat;
import com.pitchatent.compat.tan.TanCompat;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.ModList;

/**
 * Classloading-safe entry point for optional thermal mod integrations.
 * Never imports any third-party mod classes directly; adapter classes are only
 * touched when their corresponding mod ID is confirmed loaded via {@link ModList}.
 */
public final class ThermalCompat {
    public static final String COLD_SWEAT_MOD_ID = "cold_sweat";
    public static final String TOUGH_AS_NAILS_MOD_ID = "toughasnails";
    public static final String LEGENDARY_SURVIVAL_OVERHAUL_MOD_ID = "legendarysurvivaloverhaul";

    private ThermalCompat() {
    }

    /**
     * Initializes optional thermal mod adapters that are present in the current mod list.
     * Registers zero listeners and incurs zero runtime cost when no supported thermal mod is loaded.
     */
    public static void init(IEventBus modEventBus) {
        ModList modList = ModList.get();
        if (modList.isLoaded(COLD_SWEAT_MOD_ID)) {
            ColdSweatCompat.register();
        }
        if (modList.isLoaded(TOUGH_AS_NAILS_MOD_ID)) {
            TanCompat.register(modEventBus);
        }
        if (modList.isLoaded(LEGENDARY_SURVIVAL_OVERHAUL_MOD_ID)) {
            LsoCompat.register(modEventBus);
        }
    }
}
