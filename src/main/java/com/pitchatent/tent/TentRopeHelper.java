package com.pitchatent.tent;

import com.pitchatent.Config;
import com.pitchatent.registry.ModTags;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.tags.ITagManager;

public final class TentRopeHelper {
    private TentRopeHelper() {
    }

    public static boolean isValidRope(ItemStack stack) {
        if (stack.isEmpty()) {
            return false;
        }
        if (stack.is(ModTags.Items.FORGE_ROPES)) {
            return true;
        }
        return stack.is(Items.STRING) && isStringFallbackActive();
    }

    public static boolean isStringFallbackActive() {
        return switch (Config.stringFallbackMode) {
            case ALWAYS -> true;
            case NEVER -> false;
            case AUTO -> isForgeRopesTagEmpty();
        };
    }

    public static boolean isForgeRopesTagEmpty() {
        ITagManager<Item> tags = ForgeRegistries.ITEMS.tags();
        return tags == null || tags.getTag(ModTags.Items.FORGE_ROPES).isEmpty();
    }
}
