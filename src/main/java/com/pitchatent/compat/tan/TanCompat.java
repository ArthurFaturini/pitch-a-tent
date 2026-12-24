package com.pitchatent.compat.tan;

import com.pitchatent.Config;
import com.pitchatent.PitchATentMod;
import com.pitchatent.thermal.TentThermalProfile;
import com.pitchatent.thermal.TentThermalService;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.server.ServerStoppingEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.event.lifecycle.FMLCommonSetupEvent;
import toughasnails.api.temperature.TemperatureHelper;
import toughasnails.api.temperature.TemperatureLevel;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Isolated Tough As Nails compatibility bridge.
 *
 * <p>Intentionally omits {@code @Mod.EventBusSubscriber} so Forge never scans or classloads
 * Tough As Nails types when Tough As Nails is not installed. Registers the player temperature
 * modifier during {@link FMLCommonSetupEvent#enqueueWork(Runnable)} so {@code TemperatureHelper}
 * is guaranteed to be initialized regardless of mod construction order.
 *
 * <p>Throttles {@link TentThermalService#queryPlayerThermalProfile(Player)} to once every
 * {@link #QUERY_INTERVAL_TICKS} ticks per player (aligned with Cold Sweat's 10-tick cadence)
 * because Tough As Nails evaluates {@code IPlayerTemperatureModifier} on every server tick.
 */
public final class TanCompat {
    /** Re-query tent thermal state every 10 ticks (0.5 s) per player instead of every tick. */
    public static final int QUERY_INTERVAL_TICKS = 10;

    private static final TemperatureLevel[] LEVELS = TemperatureLevel.values();
    private static final Map<UUID, CachedProfile> PROFILE_CACHE = new ConcurrentHashMap<>();

    private static boolean registered = false;

    private record CachedProfile(
            ResourceKey<Level> dimension,
            long lastQueryGameTime,
            TentThermalProfile profile
    ) {
    }

    private TanCompat() {
    }

    public static void register(IEventBus modEventBus) {
        if (registered || modEventBus == null) {
            return;
        }
        registered = true;

        modEventBus.addListener(TanCompat::onCommonSetup);
        MinecraftForge.EVENT_BUS.addListener(
                EventPriority.NORMAL,
                false,
                PlayerEvent.PlayerLoggedOutEvent.class,
                TanCompat::onPlayerLoggedOut
        );
        MinecraftForge.EVENT_BUS.addListener(
                EventPriority.NORMAL,
                false,
                ServerStoppingEvent.class,
                TanCompat::onServerStopping
        );
    }

    private static void onCommonSetup(FMLCommonSetupEvent event) {
        event.enqueueWork(() -> {
            TemperatureHelper.registerPlayerTemperatureModifier(TanCompat::modifyPlayerTemperature);
            PitchATentMod.LOGGER.info("Pitch A Tent: Tough As Nails thermal integration enabled.");
        });
    }

    private static void onPlayerLoggedOut(PlayerEvent.PlayerLoggedOutEvent event) {
        if (event.getEntity() != null) {
            PROFILE_CACHE.remove(event.getEntity().getUUID());
        }
    }

    private static void onServerStopping(ServerStoppingEvent event) {
        PROFILE_CACHE.clear();
    }

    private static TemperatureLevel modifyPlayerTemperature(Player player, TemperatureLevel current) {
        if (player == null
                || current == null
                || player.level().isClientSide
                || !Config.thermalEnabled) {
            return current;
        }

        TentThermalProfile profile = getThrottledProfile(player);
        if (profile.isNeutral()) {
            return current;
        }

        int targetOrdinal = TanThermalMapper.applyOrdinal(current.ordinal(), profile);
        if (targetOrdinal < 0 || targetOrdinal >= LEVELS.length) {
            return current;
        }
        return LEVELS[targetOrdinal];
    }

    private static TentThermalProfile getThrottledProfile(Player player) {
        UUID playerId = player.getUUID();
        Level level = player.level();
        ResourceKey<Level> dimension = level.dimension();
        long gameTime = level.getGameTime();

        CachedProfile cached = PROFILE_CACHE.get(playerId);
        if (cached != null
                && cached.dimension().equals(dimension)
                && gameTime >= cached.lastQueryGameTime()
                && (gameTime - cached.lastQueryGameTime()) < QUERY_INTERVAL_TICKS) {
            return cached.profile();
        }

        TentThermalProfile fresh = TentThermalService.queryPlayerThermalProfile(player);
        PROFILE_CACHE.put(playerId, new CachedProfile(dimension, gameTime, fresh));
        return fresh;
    }
}
