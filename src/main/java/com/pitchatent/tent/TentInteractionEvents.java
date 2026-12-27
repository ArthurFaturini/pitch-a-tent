package com.pitchatent.tent;

import com.pitchatent.Config;
import com.pitchatent.PitchATentMod;
import com.pitchatent.advancement.TentActionTrigger;
import com.pitchatent.block.ITentPartBlock;
import com.pitchatent.block.TentCanvasBlock;
import com.pitchatent.block.TentCoreBlock;
import com.pitchatent.block.TentPoleBlock;
import com.pitchatent.blockentity.TentCoreBlockEntity;
import com.pitchatent.guide.ManualFirstJoinHelper;
import com.pitchatent.registry.ModCriteriaTriggers;
import com.pitchatent.registry.ModItems;
import com.pitchatent.thermal.TentThermalService;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.entity.living.LivingAttackEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.event.level.BlockEvent;
import net.minecraftforge.eventbus.api.Event;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * Forge event bus handlers for tent interactions:
 * - Allows empty-hand Shift + Right-Click Groundsheet removal even with an item in the offhand.
 * - Optional first-join Camping Manual delivery with persisted NBT anti-duplication guard.
 * - Triggers the ridge lantern advancement when hanging a lantern under a tent ridge.
 */
@Mod.EventBusSubscriber(modid = PitchATentMod.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class TentInteractionEvents {
    private TentInteractionEvents() {
    }

    @SubscribeEvent
    public static void onRightClickBlock(PlayerInteractEvent.RightClickBlock event) {
        if (event.getHand() != InteractionHand.MAIN_HAND) {
            return;
        }
        Player player = event.getEntity();
        if (!player.isShiftKeyDown() || !player.getMainHandItem().isEmpty()) {
            return;
        }
        Level level = event.getLevel();
        BlockPos pos = event.getPos();
        BlockState state = level.getBlockState(pos);
        if (state.getBlock() instanceof ITentPartBlock partBlock) {
            TentCoreBlockEntity core = partBlock.getCoreBlockEntity(level, pos, state);
            if (core != null) {
                GroundsheetState.SneakAction action = GroundsheetState.resolveSneakAction(
                        false,
                        true,
                        core.getStage() == TentStage.COMPLETE,
                        core.hasGroundsheet(),
                        supportsGroundsheetRemoval(state),
                        Config.requireHammerToDisassemble
                );
                if (action != GroundsheetState.SneakAction.NONE) {
                    event.setUseBlock(Event.Result.ALLOW);
                    event.setUseItem(Event.Result.DENY);
                }
            }
        }
    }

    @SubscribeEvent
    public static void onPlayerLoggedIn(PlayerEvent.PlayerLoggedInEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer serverPlayer)) {
            return;
        }
        if (ManualFirstJoinHelper.shouldGrantAndMark(serverPlayer.getPersistentData(), Config.giveManualOnFirstJoin)) {
            ItemStack manual = new ItemStack(ModItems.CAMPING_MANUAL.get());
            if (!serverPlayer.getInventory().add(manual) && !manual.isEmpty()) {
                serverPlayer.drop(manual, false);
            }
        }
    }

    @SubscribeEvent
    public static void onPlayerClone(PlayerEvent.Clone event) {
        ManualFirstJoinHelper.copyPersistedFlag(
                event.getOriginal().getPersistentData(),
                event.getEntity().getPersistentData()
        );
    }

    @SubscribeEvent
    public static void onLivingAttack(LivingAttackEvent event) {
        if (!(event.getEntity() instanceof Player victim)) {
            return;
        }
        Level level = victim.level();
        if (level == null || level.isClientSide) {
            return;
        }
        DamageSource source = event.getSource();
        if (!(source.is(DamageTypes.MOB_ATTACK)
                || source.is(DamageTypes.MOB_ATTACK_NO_AGGRO)
                || source.is(DamageTypes.STING))) {
            return;
        }
        Entity direct = source.getDirectEntity();
        if (!(direct instanceof Mob attacker) || source.getEntity() != attacker) {
            return;
        }
        TentCoreBlockEntity core = TentThermalService.findContainingCompleteTent(level, victim);
        if (core == null) {
            return;
        }

        Vec3 attackerCenter = new Vec3(
                attacker.getX(),
                attacker.getY() + attacker.getBbHeight() * 0.5D,
                attacker.getZ()
        );
        Vec3 victimCenter = new Vec3(
                victim.getX(),
                victim.getY() + victim.getBbHeight() * 0.5D,
                victim.getZ()
        );
        Vec3 attackerLocal = TentGeometry.toLocalCoords(core.getBlockPos(), core.getFacing(), attackerCenter);
        Vec3 victimLocal = TentGeometry.toLocalCoords(core.getBlockPos(), core.getFacing(), victimCenter);

        if (TentProtectionRules.shouldBlockExternalMeleeAttack(
                attackerLocal.x, attackerLocal.y, attackerLocal.z,
                victimLocal.x, victimLocal.y, victimLocal.z,
                core.getFrontDoorState(),
                core.getBackDoorState()
        )) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent(priority = EventPriority.MONITOR)
    public static void onBlockPlaced(BlockEvent.EntityPlaceEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer serverPlayer)) {
            return;
        }
        BlockState placed = event.getPlacedBlock();
        if (!(placed.getBlock() instanceof LanternBlock)
                || !placed.hasProperty(LanternBlock.HANGING)
                || !placed.getValue(LanternBlock.HANGING)) {
            return;
        }
        BlockState above = event.getLevel().getBlockState(event.getPos().above());
        if (above.getBlock() instanceof TentCanvasBlock
                && above.getValue(TentCanvasBlock.PART).getCategory() == TentCanvasPart.ShapeCategory.RIDGE) {
            ModCriteriaTriggers.TENT_ACTION.trigger(serverPlayer, TentActionTrigger.Action.HANG_LANTERN);
        }
    }

    private static boolean supportsGroundsheetRemoval(BlockState state) {
        Block block = state.getBlock();
        if (block instanceof TentCoreBlock || block instanceof TentPoleBlock) {
            return true;
        }
        if (block instanceof TentCanvasBlock) {
            return state.getValue(TentCanvasBlock.PART).getCategory() == TentCanvasPart.ShapeCategory.WALL;
        }
        return false;
    }
}
