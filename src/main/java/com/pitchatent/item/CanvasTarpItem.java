package com.pitchatent.item;

import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

import java.util.List;

public class CanvasTarpItem extends Item {
    public static final String TAG_TARP_COLOR = "TarpColor";

    // Natural expedition olive-green used when no dye color is applied
    public static final int DEFAULT_TENT_RGB = 0x809460;

    public CanvasTarpItem(Properties properties) {
        super(properties);
    }

    @Nullable
    public static DyeColor getColor(ItemStack stack) {
        if (stack.isEmpty() || !stack.hasTag()) {
            return null;
        }
        CompoundTag tag = stack.getTag();
        if (tag == null || !tag.contains(TAG_TARP_COLOR)) {
            return null;
        }
        return DyeColor.byName(tag.getString(TAG_TARP_COLOR), null);
    }

    public static ItemStack setColor(ItemStack stack, @Nullable DyeColor color) {
        if (color == null) {
            stack.removeTagKey(TAG_TARP_COLOR);
        } else {
            stack.getOrCreateTag().putString(TAG_TARP_COLOR, color.getName());
        }
        return stack;
    }

    /**
     * Returns a gently softened fabric tint RGB (0xRRGGBB) so all 16 Minecraft dye colors
     * read as authentic cotton canvas without looking overly neon or pitch black.
     */
    public static int getTintRgb(@Nullable DyeColor color) {
        if (color == null) {
            return DEFAULT_TENT_RGB;
        }
        float[] diffuse = color.getTextureDiffuseColors();
        // Blend 82% dye color with 18% warm unbleached linen canvas (0.84, 0.82, 0.76)
        float r = diffuse[0] * 0.82F + 0.84F * 0.18F;
        float g = diffuse[1] * 0.82F + 0.82F * 0.18F;
        float b = diffuse[2] * 0.82F + 0.76F * 0.18F;

        int ri = Math.max(0, Math.min(255, Math.round(r * 255.0F)));
        int gi = Math.max(0, Math.min(255, Math.round(g * 255.0F)));
        int bi = Math.max(0, Math.min(255, Math.round(b * 255.0F)));
        return (ri << 16) | (gi << 8) | bi;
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
        tooltip.add(Component.translatable("tooltip.pitchatent.canvas_tarp").withStyle(ChatFormatting.GRAY));
    }
}
