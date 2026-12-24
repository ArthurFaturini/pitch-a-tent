package com.pitchatent.compat.lso;

import com.pitchatent.Config;
import com.pitchatent.blockentity.TentCoreBlockEntity;
import com.pitchatent.thermal.TentThermalProfile;
import com.pitchatent.thermal.TentThermalService;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import sfiomn.legendarysurvivaloverhaul.api.temperature.DynamicModifierBase;

/**
 * Legendary Survival Overhaul {@link DynamicModifierBase} (Pass 2) that applies Pitch A Tent's
 * passive shelter attenuation ({@code coldInsulation} / {@code heatRelief}) strictly toward
 * {@link LsoThermalMapper#COMFORT_TARGET} ({@code 20.0}).
 *
 * <p>Active lantern/campfire deltas live in {@link TentLsoActiveModifier} ({@code ModifierBase})
 * so this modifier always respects LSO's {@code currentResistance} invariant.
 * Also supports player-less positional queries (such as LSO's thermometer) via
 * {@link #applyDynamicWorldInfluence} without double-applying for players.
 */
public class TentLsoModifier extends DynamicModifierBase {
    @Override
    public float applyDynamicPlayerInfluence(Player player, float currentTemperature, float currentResistance) {
        if (player == null
                || player.level().isClientSide
                || !Config.thermalEnabled) {
            return 0.0F;
        }

        TentThermalProfile profile = TentThermalService.queryPlayerThermalProfile(player);
        if (profile.isNeutral()) {
            return 0.0F;
        }

        return LsoThermalMapper.computePassiveDelta(currentTemperature, currentResistance, profile);
    }

    @Override
    public float applyDynamicWorldInfluence(
            Player player,
            Level level,
            BlockPos pos,
            float currentTemperature,
            float currentResistance
    ) {
        // Player calculations use applyDynamicPlayerInfluence on server; world influence only serves
        // player-less positional queries such as LSO's ThermometerItem (getWorldTemperature).
        if (player != null || level == null || pos == null || !Config.thermalEnabled) {
            return 0.0F;
        }

        TentCoreBlockEntity core = TentThermalService.findContainingCompleteTent(level, Vec3.atCenterOf(pos));
        if (core == null) {
            return 0.0F;
        }

        TentThermalProfile profile = TentThermalService.queryTentThermalProfile(core);
        if (profile.isNeutral()) {
            return 0.0F;
        }

        return LsoThermalMapper.computePassiveDelta(currentTemperature, currentResistance, profile);
    }
}
