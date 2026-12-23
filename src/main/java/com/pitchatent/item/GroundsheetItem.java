package com.pitchatent.item;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * Optional dyeable interior floor tarp (Groundsheet) placed inside a pitched A-Frame tent.
 * Shares the same NBT color tag and softened fabric palette as CanvasTarpItem.
 */
public class GroundsheetItem extends Item {
    public GroundsheetItem(Properties properties) {
        super(properties);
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
        tooltip.add(Component.translatable("tooltip.pitchatent.groundsheet").withStyle(ChatFormatting.GRAY));
    }
}
