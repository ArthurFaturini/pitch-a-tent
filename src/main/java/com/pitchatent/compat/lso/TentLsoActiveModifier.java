package com.pitchatent.compat.lso;

import com.pitchatent.Config;
import com.pitchatent.blockentity.TentCoreBlockEntity;
import com.pitchatent.thermal.TentThermalProfile;
import com.pitchatent.thermal.TentThermalService;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import sfiomn.legendarysurvivaloverhaul.api.temperature.ModifierBase;

/**
 * Legendary Survival Overhaul {@link ModifierBase} (Pass 1) that applies Pitch A Tent's
 * active heating/cooling sources (ridge/floor lanterns and eligible nearby campfires).
 *
 * <p>Kept separate from {@link TentLsoModifier} ({@code DynamicModifierBase}) so active heat/cool
 * deltas contribute to base target temperature instead of LSO's {@code currentResistance} accumulator.
 * Also supports positional {@code getWorldTemperature} queries (such as LSO's thermometer) when
 * {@code player == null} without double-applying during player temperature evaluation.
 */
public class TentLsoActiveModifier extends ModifierBase {
    @Override
    public float getPlayerInfluence(Player player) {
        if (player == null
                || player.level().isClientSide
                || !Config.thermalEnabled) {
            return 0.0F;
        }

        TentThermalProfile profile = TentThermalService.queryPlayerThermalProfile(player);
        if (profile.isNeutral()) {
            return 0.0F;
        }

        return LsoThermalMapper.computeActiveDelta(profile);
    }

    @Override
    public float getWorldInfluence(Player player, Level level, BlockPos pos) {
        // Player calculations use getPlayerInfluence on server; world influence only serves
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

        return LsoThermalMapper.computeActiveDelta(profile);
    }
}
