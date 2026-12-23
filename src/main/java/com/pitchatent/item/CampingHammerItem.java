package com.pitchatent.item;

import com.pitchatent.Config;
import com.pitchatent.block.ITentPartBlock;
import com.pitchatent.blockentity.TentCoreBlockEntity;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

import java.util.List;

public class CampingHammerItem extends Item {
    private final HammerTier tier;

    public CampingHammerItem(HammerTier tier, Properties properties) {
        super(properties);
        this.tier = tier;
    }

    public HammerTier getTier() {
        return this.tier;
    }

    public double getSingleHitChance() {
        return this.tier.getConfiguredSingleHitChance();
    }

    @Override
    public int getMaxDamage(ItemStack stack) {
        return this.tier.getConfiguredDurability();
    }

    @Override
    public boolean isDamageable(ItemStack stack) {
        return true;
    }

    @Override
    public boolean isValidRepairItem(ItemStack toRepair, ItemStack repair) {
        return this.tier.isValidRepairItem(repair);
    }

    /**
     * Allows Shift + Right-Click with the hammer on any tent part to reach Block.use()
     * when the offhand also allows sneak bypass.
     */
    @Override
    public boolean doesSneakBypassUse(ItemStack stack, LevelReader level, BlockPos pos, Player player) {
        return level.getBlockState(pos).getBlock() instanceof ITentPartBlock;
    }

    /**
     * Guarantees Shift + Right-Click disassembly works even when the player holds an item
     * (such as a shield, torch, or food) in their offhand, where vanilla skips Block.use().
     */
    @Override
    public InteractionResult useOn(UseOnContext context) {
        if (context.getHand() != InteractionHand.MAIN_HAND) {
            return InteractionResult.PASS;
        }
        Player player = context.getPlayer();
        if (player == null || !player.isShiftKeyDown()) {
            return InteractionResult.PASS;
        }
        Level level = context.getLevel();
        BlockPos pos = context.getClickedPos();
        BlockState state = level.getBlockState(pos);
        if (state.getBlock() instanceof ITentPartBlock partBlock) {
            TentCoreBlockEntity core = partBlock.getCoreBlockEntity(level, pos, state);
            if (core != null) {
                if (!level.isClientSide) {
                    core.disassemble(player);
                }
                return InteractionResult.sidedSuccess(level.isClientSide);
            }
        }
        return InteractionResult.PASS;
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("tooltip.pitchatent.camping_hammer").withStyle(ChatFormatting.GRAY));
        if (Config.progressiveHammering) {
            int pct = (int) Math.round(getSingleHitChance() * 100.0D);
            tooltip.add(Component.translatable("tooltip.pitchatent.camping_hammer_single_hit", pct).withStyle(ChatFormatting.DARK_AQUA));
        }
    }
}
