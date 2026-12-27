package com.pitchatent.recipe;

import com.google.gson.JsonObject;
import com.pitchatent.item.CanvasTarpItem;
import com.pitchatent.item.SleepingBagItem;
import com.pitchatent.registry.ModRecipeSerializers;
import net.minecraft.core.NonNullList;
import net.minecraft.core.RegistryAccess;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.inventory.CraftingContainer;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingBookCategory;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.ShapedRecipe;
import org.jetbrains.annotations.Nullable;

/**
 * Shaped upgrade recipe (Basic Sleeping Bag -> Insulated Sleeping Bag) that preserves
 * the input sleeping bag's {@code TarpColor} NBT while remaining 100% visible in JEI
 * and the vanilla Recipe Book.
 */
public class SleepingBagUpgradeRecipe extends ShapedRecipe {
    public SleepingBagUpgradeRecipe(
            ResourceLocation id,
            String group,
            CraftingBookCategory category,
            int width,
            int height,
            NonNullList<Ingredient> ingredients,
            ItemStack result,
            boolean showNotification
    ) {
        super(id, group, category, width, height, ingredients, result, showNotification);
    }

    @Override
    public ItemStack assemble(CraftingContainer container, RegistryAccess registryAccess) {
        ItemStack result = super.assemble(container, registryAccess);
        DyeColor inheritedColor = null;

        for (int i = 0; i < container.getContainerSize(); i++) {
            ItemStack slotStack = container.getItem(i);
            if (slotStack.getItem() instanceof SleepingBagItem) {
                inheritedColor = CanvasTarpItem.getColor(slotStack);
                break;
            }
        }
        return CanvasTarpItem.setColor(result, inheritedColor);
    }

    @Override
    public RecipeSerializer<?> getSerializer() {
        return ModRecipeSerializers.SLEEPING_BAG_UPGRADE.get();
    }

    public static class Serializer implements RecipeSerializer<SleepingBagUpgradeRecipe> {
        @Override
        public SleepingBagUpgradeRecipe fromJson(ResourceLocation id, JsonObject json) {
            return wrap(RecipeSerializer.SHAPED_RECIPE.fromJson(id, json));
        }

        @Nullable
        @Override
        public SleepingBagUpgradeRecipe fromNetwork(ResourceLocation id, FriendlyByteBuf buffer) {
            ShapedRecipe base = RecipeSerializer.SHAPED_RECIPE.fromNetwork(id, buffer);
            return base == null ? null : wrap(base);
        }

        @Override
        public void toNetwork(FriendlyByteBuf buffer, SleepingBagUpgradeRecipe recipe) {
            RecipeSerializer.SHAPED_RECIPE.toNetwork(buffer, recipe);
        }

        private static SleepingBagUpgradeRecipe wrap(ShapedRecipe base) {
            return new SleepingBagUpgradeRecipe(
                    base.getId(),
                    base.getGroup(),
                    base.category(),
                    base.getWidth(),
                    base.getHeight(),
                    base.getIngredients(),
                    base.getResultItem(RegistryAccess.EMPTY),
                    base.showNotification()
            );
        }
    }
}
