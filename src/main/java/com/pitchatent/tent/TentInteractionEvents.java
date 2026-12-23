package com.pitchatent.tent;

import com.pitchatent.PitchATentMod;
import com.pitchatent.block.ITentPartBlock;
import com.pitchatent.block.TentCanvasBlock;
import com.pitchatent.block.TentCoreBlock;
import com.pitchatent.block.TentPoleBlock;
import com.pitchatent.blockentity.TentCoreBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.eventbus.api.Event;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * Ensures Shift + Right-Click with an empty main hand on a pole or sidewall of a COMPLETE tent
 * with an installed Groundsheet reaches Block.use() even when holding an item (shield, torch, food)
 * in the offhand, where vanilla would otherwise skip Block.use().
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
        if (!supportsGroundsheetRemoval(state)) {
            return;
        }
        if (state.getBlock() instanceof ITentPartBlock partBlock) {
            TentCoreBlockEntity core = partBlock.getCoreBlockEntity(level, pos, state);
            if (core != null && core.getStage() == TentStage.COMPLETE && core.hasGroundsheet()) {
                event.setUseBlock(Event.Result.ALLOW);
                event.setUseItem(Event.Result.DENY);
            }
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
