package com.pitchatent.registry;

import com.pitchatent.PitchATentMod;
import com.pitchatent.block.TentCanvasBlock;
import com.pitchatent.block.TentCoreBlock;
import com.pitchatent.block.TentPoleBlock;
import com.pitchatent.block.TentStakeBlock;
import com.pitchatent.tent.TentType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public final class ModBlocks {
    public static final DeferredRegister<Block> BLOCKS =
            DeferredRegister.create(ForgeRegistries.BLOCKS, PitchATentMod.MOD_ID);

    public static final RegistryObject<Block> TENT_CORE = BLOCKS.register("tent_core",
            () -> new TentCoreBlock(TentType.EXPEDITION_A_FRAME, structuralProperties()));

    public static final RegistryObject<Block> TENT_STAKE = BLOCKS.register("tent_stake",
            () -> new TentStakeBlock(TentType.EXPEDITION_A_FRAME, structuralProperties()));

    public static final RegistryObject<Block> TENT_POLE = BLOCKS.register("tent_pole",
            () -> new TentPoleBlock(TentType.EXPEDITION_A_FRAME, structuralProperties()));

    public static final RegistryObject<Block> TENT_CANVAS = BLOCKS.register("tent_canvas",
            () -> new TentCanvasBlock(TentType.EXPEDITION_A_FRAME, canvasProperties()));

    private static BlockBehaviour.Properties structuralProperties() {
        return BlockBehaviour.Properties.of()
                .mapColor(MapColor.WOOD)
                .strength(1.0F)
                .sound(SoundType.WOOD)
                .noOcclusion()
                .noLootTable()
                .pushReaction(PushReaction.BLOCK);
    }

    private static BlockBehaviour.Properties canvasProperties() {
        return BlockBehaviour.Properties.of()
                .mapColor(MapColor.COLOR_GREEN)
                .strength(0.6F)
                .sound(SoundType.WOOL)
                .noOcclusion()
                .noLootTable()
                .pushReaction(PushReaction.BLOCK);
    }

    private ModBlocks() {
    }
}
