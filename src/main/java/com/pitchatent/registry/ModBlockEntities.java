package com.pitchatent.registry;

import com.pitchatent.PitchATentMod;
import com.pitchatent.blockentity.TentCoreBlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public final class ModBlockEntities {
    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES =
            DeferredRegister.create(ForgeRegistries.BLOCK_ENTITY_TYPES, PitchATentMod.MOD_ID);

    public static final RegistryObject<BlockEntityType<TentCoreBlockEntity>> TENT_CORE = BLOCK_ENTITIES.register(
            "tent_core",
            () -> BlockEntityType.Builder.of(TentCoreBlockEntity::new, ModBlocks.TENT_CORE.get()).build(null)
    );

    private ModBlockEntities() {
    }
}
