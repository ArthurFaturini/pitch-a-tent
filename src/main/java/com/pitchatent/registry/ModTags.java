package com.pitchatent.registry;

import com.pitchatent.PitchATentMod;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.ItemTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;

public final class ModTags {
    private ModTags() {
    }

    public static final class Items {
        @SuppressWarnings("removal")
        public static final TagKey<Item> FORGE_ROPES = ItemTags.create(new ResourceLocation("forge", "ropes"));

        private Items() {
        }
    }

    public static final class Blocks {
        @SuppressWarnings("removal")
        public static final TagKey<Block> SLEEPING_BAGS = BlockTags.create(
                new ResourceLocation(PitchATentMod.MOD_ID, "sleeping_bags")
        );

        private Blocks() {
        }
    }
}
