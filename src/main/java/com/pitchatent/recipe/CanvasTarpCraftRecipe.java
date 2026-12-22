package com.pitchatent.recipe;

import com.google.gson.JsonObject;
import com.pitchatent.item.CanvasTarpItem;
import com.pitchatent.registry.ModRecipeSerializers;
import net.minecraft.core.NonNullList;
import net.minecraft.core.RegistryAccess;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.inventory.CraftingContainer;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingBookCategory;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.ShapedRecipe;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

import java.util.Map;

/**
 * Mixed-wool fallback recipe for Canvas Tarp (outputs the default natural olive tarp).
 * Defers uniform single-color vanilla wool grids to the 16 standard minecraft:crafting_shaped
 * recipes so Recipe Book / JEI show every colored recipe with zero matching conflict.
 */
public class CanvasTarpCraftRecipe extends ShapedRecipe {
    private static final Map<Item, DyeColor> VANILLA_WOOL_COLORS = Map.ofEntries(
            Map.entry(Items.WHITE_WOOL, DyeColor.WHITE),
            Map.entry(Items.ORANGE_WOOL, DyeColor.ORANGE),
            Map.entry(Items.MAGENTA_WOOL, DyeColor.MAGENTA),
            Map.entry(Items.LIGHT_BLUE_WOOL, DyeColor.LIGHT_BLUE),
            Map.entry(Items.YELLOW_WOOL, DyeColor.YELLOW),
            Map.entry(Items.LIME_WOOL, DyeColor.LIME),
            Map.entry(Items.PINK_WOOL, DyeColor.PINK),
            Map.entry(Items.GRAY_WOOL, DyeColor.GRAY),
            Map.entry(Items.LIGHT_GRAY_WOOL, DyeColor.LIGHT_GRAY),
            Map.entry(Items.CYAN_WOOL, DyeColor.CYAN),
            Map.entry(Items.PURPLE_WOOL, DyeColor.PURPLE),
            Map.entry(Items.BLUE_WOOL, DyeColor.BLUE),
            Map.entry(Items.BROWN_WOOL, DyeColor.BROWN),
            Map.entry(Items.GREEN_WOOL, DyeColor.GREEN),
            Map.entry(Items.RED_WOOL, DyeColor.RED),
            Map.entry(Items.BLACK_WOOL, DyeColor.BLACK)
    );

    public CanvasTarpCraftRecipe(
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
    public boolean matches(CraftingContainer container, Level level) {
        if (!super.matches(container, level)) {
            return false;
        }
        // Let the 16 standard crafting_shaped recipes handle uniform vanilla wool colors cleanly
        return !isUniformVanillaWool(container);
    }

    @Override
    public ItemStack assemble(CraftingContainer container, RegistryAccess registryAccess) {
        return CanvasTarpItem.setColor(super.assemble(container, registryAccess), null);
    }

    private static boolean isUniformVanillaWool(CraftingContainer container) {
        DyeColor commonColor = null;
        boolean sawWool = false;

        for (int i = 0; i < container.getContainerSize(); i++) {
            ItemStack stack = container.getItem(i);
            if (stack.isEmpty() || !stack.is(ItemTags.WOOL)) {
                continue;
            }
            sawWool = true;
            DyeColor color = VANILLA_WOOL_COLORS.get(stack.getItem());
            if (color == null) {
                return false;
            }
            if (commonColor == null) {
                commonColor = color;
            } else if (commonColor != color) {
                return false;
            }
        }
        return sawWool;
    }

    @Override
    public RecipeSerializer<?> getSerializer() {
        return ModRecipeSerializers.CANVAS_TARP_CRAFTING.get();
    }

    public static class Serializer implements RecipeSerializer<CanvasTarpCraftRecipe> {
        @Override
        public CanvasTarpCraftRecipe fromJson(ResourceLocation id, JsonObject json) {
            return wrap(RecipeSerializer.SHAPED_RECIPE.fromJson(id, json));
        }

        @Nullable
        @Override
        public CanvasTarpCraftRecipe fromNetwork(ResourceLocation id, FriendlyByteBuf buffer) {
            ShapedRecipe base = RecipeSerializer.SHAPED_RECIPE.fromNetwork(id, buffer);
            return base == null ? null : wrap(base);
        }

        @Override
        public void toNetwork(FriendlyByteBuf buffer, CanvasTarpCraftRecipe recipe) {
            RecipeSerializer.SHAPED_RECIPE.toNetwork(buffer, recipe);
        }

        private static CanvasTarpCraftRecipe wrap(ShapedRecipe base) {
            return new CanvasTarpCraftRecipe(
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
