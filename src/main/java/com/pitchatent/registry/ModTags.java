package com.pitchatent.registry;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.ItemTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;

public final class ModTags {
    private ModTags() {
    }

    public static final class Items {
        public static final TagKey<Item> FORGE_ROPES = ItemTags.create(ResourceLocation.fromNamespaceAndPath("forge", "ropes"));

        private Items() {
        }
    }
}
