package com.pitchatent.compat;

import com.pitchatent.compat.coldsweat.ColdSweatCompat;
import net.minecraftforge.fml.ModList;

/**
 * Classloading-safe entry point for optional thermal mod integrations.
 * Never imports any third-party mod classes directly; adapter classes are only
 * touched when their corresponding mod ID is confirmed loaded via {@link ModList}.
 */
public final class ThermalCompat {
    public static final String COLD_SWEAT_MOD_ID = "cold_sweat";

    private ThermalCompat() {
    }

    /**
     * Initializes optional thermal mod adapters that are present in the current mod list.
     * Registers zero listeners and incurs zero runtime cost when no supported thermal mod is loaded.
     */
    public static void init() {
        if (ModList.get().isLoaded(COLD_SWEAT_MOD_ID)) {
            ColdSweatCompat.register();
        }
    }
}
