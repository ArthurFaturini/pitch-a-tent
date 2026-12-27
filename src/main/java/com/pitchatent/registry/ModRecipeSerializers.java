package com.pitchatent.registry;

import com.pitchatent.PitchATentMod;
import com.pitchatent.recipe.CanvasTarpCraftRecipe;
import com.pitchatent.recipe.CanvasTarpDyeRecipe;
import com.pitchatent.recipe.SleepingBagUpgradeRecipe;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.SimpleCraftingRecipeSerializer;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public final class ModRecipeSerializers {
    public static final DeferredRegister<RecipeSerializer<?>> RECIPE_SERIALIZERS =
            DeferredRegister.create(ForgeRegistries.RECIPE_SERIALIZERS, PitchATentMod.MOD_ID);

    public static final RegistryObject<RecipeSerializer<CanvasTarpCraftRecipe>> CANVAS_TARP_CRAFTING =
            RECIPE_SERIALIZERS.register("canvas_tarp_crafting", CanvasTarpCraftRecipe.Serializer::new);

    public static final RegistryObject<RecipeSerializer<CanvasTarpDyeRecipe>> CANVAS_TARP_DYEING =
            RECIPE_SERIALIZERS.register("canvas_tarp_dyeing",
                    () -> new SimpleCraftingRecipeSerializer<>(CanvasTarpDyeRecipe::new));

    public static final RegistryObject<RecipeSerializer<SleepingBagUpgradeRecipe>> SLEEPING_BAG_UPGRADE =
            RECIPE_SERIALIZERS.register("sleeping_bag_upgrade", SleepingBagUpgradeRecipe.Serializer::new);

    private ModRecipeSerializers() {
    }
}
