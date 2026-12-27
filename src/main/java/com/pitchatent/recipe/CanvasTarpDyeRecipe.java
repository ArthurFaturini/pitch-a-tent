package com.pitchatent.recipe;

import com.pitchatent.item.CanvasTarpItem;
import com.pitchatent.item.GroundsheetItem;
import com.pitchatent.item.SleepingBagItem;
import com.pitchatent.registry.ModRecipeSerializers;
import net.minecraft.core.RegistryAccess;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.inventory.CraftingContainer;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingBookCategory;
import net.minecraft.world.item.crafting.CustomRecipe;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.level.Level;

/**
 * Shapeless special recipe allowing players to dye (or re-dye) a Canvas Tarp
 * with any vanilla or #forge:dyes dye item into all 16 Minecraft DyeColors.
 */
public class CanvasTarpDyeRecipe extends CustomRecipe {
    public CanvasTarpDyeRecipe(ResourceLocation id, CraftingBookCategory category) {
        super(id, category);
    }

    private static boolean isDyeableFabric(ItemStack stack) {
        return stack.getItem() instanceof CanvasTarpItem
                || stack.getItem() instanceof GroundsheetItem
                || stack.getItem() instanceof SleepingBagItem;
    }

    @Override
    public boolean matches(CraftingContainer container, Level level) {
        ItemStack tarp = ItemStack.EMPTY;
        DyeColor dyeColor = null;

        for (int i = 0; i < container.getContainerSize(); i++) {
            ItemStack stack = container.getItem(i);
            if (stack.isEmpty()) {
                continue;
            }
            if (isDyeableFabric(stack)) {
                if (!tarp.isEmpty()) {
                    return false;
                }
                tarp = stack;
            } else {
                DyeColor foundDye = DyeColor.getColor(stack);
                if (foundDye == null || dyeColor != null) {
                    return false;
                }
                dyeColor = foundDye;
            }
        }

        if (tarp.isEmpty() || dyeColor == null) {
            return false;
        }
        return CanvasTarpItem.getColor(tarp) != dyeColor;
    }

    @Override
    public ItemStack assemble(CraftingContainer container, RegistryAccess registryAccess) {
        ItemStack tarp = ItemStack.EMPTY;
        DyeColor dyeColor = null;

        for (int i = 0; i < container.getContainerSize(); i++) {
            ItemStack stack = container.getItem(i);
            if (stack.isEmpty()) {
                continue;
            }
            if (isDyeableFabric(stack)) {
                tarp = stack;
            } else {
                DyeColor foundDye = DyeColor.getColor(stack);
                if (foundDye != null) {
                    dyeColor = foundDye;
                }
            }
        }

        if (tarp.isEmpty() || dyeColor == null) {
            return ItemStack.EMPTY;
        }

        ItemStack result = tarp.copyWithCount(1);
        return CanvasTarpItem.setColor(result, dyeColor);
    }

    @Override
    public boolean canCraftInDimensions(int width, int height) {
        return width * height >= 2;
    }

    @Override
    public RecipeSerializer<?> getSerializer() {
        return ModRecipeSerializers.CANVAS_TARP_DYEING.get();
    }
}
