package com.pitchatent.item;

import com.pitchatent.Config;
import com.pitchatent.advancement.TentActionTrigger;
import com.pitchatent.block.SleepingBagBlock;
import com.pitchatent.registry.ModCriteriaTriggers;
import com.pitchatent.sleepingbag.SleepingBagColor;
import com.pitchatent.sleepingbag.SleepingBagPart;
import com.pitchatent.sleepingbag.SleepingBagRules;
import com.pitchatent.sleepingbag.SleepingBagTier;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * Dyeable Sleeping Bag item (Basic or Insulated tier).
 * Shares the exact {@code TarpColor} NBT tag and softened fabric palette with CanvasTarpItem
 * and GroundsheetItem, and honors the server-synced {@code [sleeping_bags].placementMode}
 * (TACTILE rolled-first vs. INSTANT 2x1).
 */
public class SleepingBagItem extends BlockItem {
    private final SleepingBagTier tier;

    public SleepingBagItem(SleepingBagBlock block, SleepingBagTier tier, Properties properties) {
        super(block, properties);
        this.tier = tier;
    }

    public SleepingBagTier getTier() {
        return this.tier;
    }

    @Nullable
    public static DyeColor getColor(ItemStack stack) {
        return CanvasTarpItem.getColor(stack);
    }

    public static ItemStack setColor(ItemStack stack, @Nullable DyeColor color) {
        return CanvasTarpItem.setColor(stack, color);
    }

    public static int getTintRgb(@Nullable DyeColor color) {
        return CanvasTarpItem.getTintRgb(color);
    }

    @Override
    public InteractionResult place(BlockPlaceContext context) {
        if (!context.canPlace()) {
            return InteractionResult.FAIL;
        }

        Level level = context.getLevel();
        Player player = context.getPlayer();
        BlockPos headPos = context.getClickedPos();
        Direction lookDir = context.getHorizontalDirection();
        Direction bedFacing = SleepingBagRules.computeBedFacingForUnroll(lookDir);
        ItemStack stack = context.getItemInHand();
        SleepingBagColor color = SleepingBagColor.fromDyeColor(getColor(stack));
        SleepingBagBlock bagBlock = (SleepingBagBlock) this.getBlock();

        boolean headReplaceable = level.getBlockState(headPos).canBeReplaced(context);
        boolean headFluidFree = level.getFluidState(headPos).isEmpty();
        BlockPos belowHead = headPos.below();
        boolean headSupportSturdy = level.getBlockState(belowHead).isFaceSturdy(level, belowHead, Direction.UP);

        if (Config.sleepingBagPlacementMode == SleepingBagRules.PlacementMode.INSTANT) {
            BlockPos footPos = headPos.relative(lookDir);
            boolean footReplaceable = level.getBlockState(footPos).canBeReplaced();
            boolean footFluidFree = level.getFluidState(footPos).isEmpty();
            BlockPos belowFoot = footPos.below();
            boolean footSupportSturdy = level.getBlockState(belowFoot).isFaceSturdy(level, belowFoot, Direction.UP);

            SleepingBagRules.PlacementValidation validation = SleepingBagRules.validateInstantPlacement(
                    headReplaceable, headFluidFree, headSupportSturdy,
                    footReplaceable, footFluidFree, footSupportSturdy
            );
            if (validation != SleepingBagRules.PlacementValidation.VALID) {
                notifyPlacementError(level, player, validation);
                return InteractionResult.FAIL;
            }

            if (!level.isClientSide) {
                BlockState headState = bagBlock.defaultBlockState()
                        .setValue(SleepingBagBlock.FACING, bedFacing)
                        .setValue(SleepingBagBlock.PART, SleepingBagPart.HEAD)
                        .setValue(SleepingBagBlock.COLOR, color)
                        .setValue(SleepingBagBlock.OCCUPIED, false);
                BlockState footState = headState.setValue(SleepingBagBlock.PART, SleepingBagPart.FOOT);

                level.setBlock(headPos, headState, Block.UPDATE_ALL);
                level.setBlock(footPos, footState, Block.UPDATE_ALL);
                level.playSound(null, headPos, SoundEvents.WOOL_PLACE, SoundSource.BLOCKS, 0.85F, 0.9F);

                if (player == null || !player.getAbilities().instabuild) {
                    stack.shrink(1);
                }
                if (player instanceof ServerPlayer serverPlayer) {
                    ModCriteriaTriggers.TENT_ACTION.trigger(serverPlayer, TentActionTrigger.Action.UNROLL_SLEEPING_BAG);
                    if (color != SleepingBagColor.NATURAL) {
                        ModCriteriaTriggers.TENT_ACTION.trigger(serverPlayer, TentActionTrigger.Action.USE_DYED_FABRIC);
                    }
                }
            }
            return InteractionResult.sidedSuccess(level.isClientSide);
        }

        // TACTILE mode (default): place rolled 1x1 bedroll first
        SleepingBagRules.PlacementValidation validation = SleepingBagRules.validateRolledPlacement(
                headReplaceable, headFluidFree, headSupportSturdy
        );
        if (validation != SleepingBagRules.PlacementValidation.VALID) {
            notifyPlacementError(level, player, validation);
            return InteractionResult.FAIL;
        }

        if (!level.isClientSide) {
            BlockState rolledState = bagBlock.defaultBlockState()
                    .setValue(SleepingBagBlock.FACING, bedFacing)
                    .setValue(SleepingBagBlock.PART, SleepingBagPart.ROLLED)
                    .setValue(SleepingBagBlock.COLOR, color)
                    .setValue(SleepingBagBlock.OCCUPIED, false);

            level.setBlock(headPos, rolledState, Block.UPDATE_ALL);
            level.playSound(null, headPos, SoundEvents.WOOL_PLACE, SoundSource.BLOCKS, 0.8F, 1.05F);

            if (player == null || !player.getAbilities().instabuild) {
                stack.shrink(1);
            }
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    private static void notifyPlacementError(
            Level level,
            @Nullable Player player,
            SleepingBagRules.PlacementValidation validation
    ) {
        if (level.isClientSide || player == null) {
            return;
        }
        String key = switch (validation) {
            case HEAD_NO_SUPPORT, FOOT_NO_SUPPORT -> "message.pitchatent.sleeping_bag_unroll_no_support";
            case HEAD_OBSTRUCTED, FOOT_OBSTRUCTED -> "message.pitchatent.sleeping_bag_unroll_obstructed";
            default -> null;
        };
        if (key != null) {
            player.displayClientMessage(Component.translatable(key), true);
        }
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
        DyeColor color = getColor(stack);
        if (color == null) {
            tooltip.add(Component.translatable("tooltip.pitchatent.canvas_tarp_color_default")
                    .withStyle(ChatFormatting.DARK_GREEN));
        } else {
            tooltip.add(Component.translatable(
                    "tooltip.pitchatent.canvas_tarp_color",
                    Component.translatable("color.minecraft." + color.getName())
            ).withStyle(ChatFormatting.YELLOW));
        }
        String descKey = this.tier.isInsulated()
                ? "tooltip.pitchatent.insulated_sleeping_bag"
                : "tooltip.pitchatent.sleeping_bag";
        tooltip.add(Component.translatable(descKey).withStyle(ChatFormatting.GRAY));
    }
}
