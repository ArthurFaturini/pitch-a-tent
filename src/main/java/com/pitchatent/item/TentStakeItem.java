package com.pitchatent.item;

import com.pitchatent.block.ITentPartBlock;
import com.pitchatent.block.TentStakeBlock;
import com.pitchatent.blockentity.TentCoreBlockEntity;
import com.pitchatent.tent.StakeStage;
import com.pitchatent.tent.TentGeometry;
import com.pitchatent.tent.TentType;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3f;

import java.util.List;

public class TentStakeItem extends Item {
    private static final DustParticleOptions OBSTRUCTED_PARTICLE =
            new DustParticleOptions(new Vector3f(1.0F, 0.16F, 0.16F), 1.4F);
    private static final DustParticleOptions UNEVEN_PARTICLE =
            new DustParticleOptions(new Vector3f(1.0F, 0.42F, 0.12F), 1.4F);

    public TentStakeItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        Level level = context.getLevel();
        Player player = context.getPlayer();
        if (player == null) {
            return InteractionResult.PASS;
        }

        BlockPos clickedPos = context.getClickedPos();
        BlockState clickedState = level.getBlockState(clickedPos);
        if (clickedState.getBlock() instanceof ITentPartBlock) {
            return InteractionResult.PASS;
        }
        BlockPos stakePos = clickedState.canBeReplaced()
                ? clickedPos
                : clickedPos.relative(context.getClickedFace());

        // Convenience: if player clicked the ground right below an existing stake marker, route to that marker.
        BlockState targetState = level.getBlockState(stakePos);
        if (targetState.getBlock() instanceof TentStakeBlock stakeBlock
                && targetState.getValue(TentStakeBlock.STAGE) == StakeStage.MARKER) {
            TentCoreBlockEntity core = stakeBlock.getCoreBlockEntity(level, stakePos, targetState);
            if (core != null) {
                return core.handleStakeInteract(
                        targetState.getValue(TentStakeBlock.CORNER),
                        player,
                        context.getHand(),
                        context.getItemInHand()
                );
            }
        }

        if (!clickedState.canBeReplaced() && context.getClickedFace() != Direction.UP) {
            return InteractionResult.PASS;
        }

        Direction facing = player.getDirection();
        TentGeometry.PlacementAttempt attempt = TentGeometry.tryFindValidPlacement(
                level,
                stakePos,
                facing,
                TentType.EXPEDITION_A_FRAME
        );

        if (!attempt.valid()) {
            if (!level.isClientSide) {
                TentGeometry.ValidationResult validation = attempt.validation();
                String msgKey = validation.messageKey() != null
                        ? validation.messageKey()
                        : "message.pitchatent.invalid_terrain_obstructed";
                int count = !validation.obstructedPositions().isEmpty()
                        ? validation.obstructedPositions().size()
                        : validation.unevenPositions().size();
                player.displayClientMessage(Component.translatable(msgKey, count), true);
                level.playSound(null, stakePos, SoundEvents.WOOD_HIT, SoundSource.BLOCKS, 0.55F, 0.6F);

                if (level instanceof ServerLevel serverLevel) {
                    for (BlockPos p : validation.obstructedPositions()) {
                        serverLevel.sendParticles(
                                OBSTRUCTED_PARTICLE,
                                p.getX() + 0.5,
                                p.getY() + 0.55,
                                p.getZ() + 0.5,
                                8,
                                0.25,
                                0.25,
                                0.25,
                                0.01
                        );
                    }
                    for (BlockPos p : validation.unevenPositions()) {
                        serverLevel.sendParticles(
                                UNEVEN_PARTICLE,
                                p.getX() + 0.5,
                                p.getY() + 1.08,
                                p.getZ() + 0.5,
                                8,
                                0.22,
                                0.08,
                                0.22,
                                0.01
                        );
                    }
                }
            }
            return InteractionResult.FAIL;
        }

        if (!level.isClientSide && attempt.corePos() != null && attempt.anchorCorner() != null) {
            boolean created = TentCoreBlockEntity.createNewTent(
                    level,
                    attempt.corePos(),
                    facing,
                    TentType.EXPEDITION_A_FRAME,
                    attempt.anchorCorner()
            );
            if (!created) {
                return InteractionResult.FAIL;
            }
            if (!player.getAbilities().instabuild) {
                context.getItemInHand().shrink(1);
            }
            level.playSound(null, stakePos, SoundEvents.WOOD_PLACE, SoundSource.BLOCKS, 0.85F, 1.0F);
            player.displayClientMessage(Component.translatable("message.pitchatent.blueprint_started"), true);
        }

        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("tooltip.pitchatent.tent_stake").withStyle(ChatFormatting.GRAY));
    }
}
