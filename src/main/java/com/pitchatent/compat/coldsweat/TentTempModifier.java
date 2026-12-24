package com.pitchatent.compat.coldsweat;

import com.momosoftworks.coldsweat.api.temperature.modifier.TempModifier;
import com.momosoftworks.coldsweat.api.util.Temperature;
import com.pitchatent.Config;
import com.pitchatent.PitchATentMod;
import com.pitchatent.thermal.TentThermalProfile;
import com.pitchatent.thermal.TentThermalService;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;

import java.util.function.Function;

/**
 * Cold Sweat {@link TempModifier} that applies Pitch A Tent's interior thermal microclimate
 * to players inside a {@code COMPLETE} tent.
 *
 * <p>Only ever loaded when {@code cold_sweat} is present in {@code ModList}.
 */
public class TentTempModifier extends TempModifier {
    public static final ResourceLocation ID = new ResourceLocation(PitchATentMod.MOD_ID, "tent_microclimate");

    /** Refresh tent state every 10 ticks (0.5 s) instead of every tick. */
    public static final int DEFAULT_TICK_RATE = 10;

    public TentTempModifier() {
        this.tickRate(DEFAULT_TICK_RATE);
    }

    @Override
    protected Function<Double, Double> calculate(LivingEntity entity, Temperature.Trait trait) {
        if (trait != Temperature.Trait.WORLD
                || !(entity instanceof Player player)
                || player.level().isClientSide
                || !Config.thermalEnabled) {
            return Function.identity();
        }

        TentThermalProfile profile = TentThermalService.queryPlayerThermalProfile(player);
        if (profile.isNeutral()) {
            return Function.identity();
        }

        double minHabitable = Temperature.get(player, Temperature.Trait.FREEZING_POINT);
        double maxHabitable = Temperature.get(player, Temperature.Trait.BURNING_POINT);

        return ambientTemp -> {
            if (ambientTemp == null) {
                return 0.0D;
            }
            return ColdSweatThermalMapper.apply(ambientTemp, profile, minHabitable, maxHabitable);
        };
    }
}
