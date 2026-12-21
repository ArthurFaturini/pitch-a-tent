package com.pitchatent.item;

import com.pitchatent.block.TentCoreBlock;
import com.pitchatent.block.TentPoleBlock;
import com.pitchatent.blockentity.TentCoreBlockEntity;
import com.pitchatent.tent.PoleStage;
import com.pitchatent.tent.TentPoleEnd;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

import java.util.List;

public class TentPoleItem extends Item {
    public TentPoleItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        Level level = context.getLevel();
        Player player = context.getPlayer();
        if (player == null) {
            return InteractionResult.PASS;
        }

        // Convenience: if player clicks the ground directly under a pole marker, route to that marker.
        BlockPos abovePos = context.getClickedPos().relative(context.getClickedFace());
        BlockState aboveState = level.getBlockState(abovePos);

        if (aboveState.getBlock() instanceof TentCoreBlock coreBlock
                && aboveState.getValue(TentCoreBlock.POLE_STAGE) == PoleStage.MARKER) {
            TentCoreBlockEntity core = coreBlock.getCoreBlockEntity(level, abovePos, aboveState);
            if (core != null) {
                return core.handlePoleInteract(TentPoleEnd.FRONT, player, context.getHand(), context.getItemInHand());
            }
        }

        if (aboveState.getBlock() instanceof TentPoleBlock poleBlock
                && aboveState.getValue(TentPoleBlock.STAGE) == PoleStage.MARKER) {
            TentCoreBlockEntity core = poleBlock.getCoreBlockEntity(level, abovePos, aboveState);
            if (core != null) {
                return core.handlePoleInteract(
                        aboveState.getValue(TentPoleBlock.SLOT).getEnd(),
                        player,
                        context.getHand(),
                        context.getItemInHand()
                );
            }
        }

        return InteractionResult.PASS;
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("tooltip.pitchatent.tent_pole").withStyle(ChatFormatting.GRAY));
    }
}
