package com.pitchatent.block;

import com.pitchatent.blockentity.TentCoreBlockEntity;
import com.pitchatent.tent.TentType;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

public interface ITentPartBlock {
    TentType getTentType();

    BlockPos resolveCorePos(BlockPos pos, BlockState state);

    @Nullable
    default TentCoreBlockEntity getCoreBlockEntity(Level level, BlockPos pos, BlockState state) {
        BlockPos corePos = resolveCorePos(pos, state);
        if (level.getBlockEntity(corePos) instanceof TentCoreBlockEntity core) {
            return core;
        }
        return null;
    }
}
