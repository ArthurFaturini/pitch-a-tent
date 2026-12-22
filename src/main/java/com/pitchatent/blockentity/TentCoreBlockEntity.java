package com.pitchatent.blockentity;

import com.pitchatent.block.TentCanvasBlock;
import com.pitchatent.block.TentCoreBlock;
import com.pitchatent.block.TentPoleBlock;
import com.pitchatent.block.TentStakeBlock;
import com.pitchatent.item.CampingHammerItem;
import com.pitchatent.item.CanvasTarpItem;
import com.pitchatent.item.TentPoleItem;
import com.pitchatent.item.TentStakeItem;
import com.pitchatent.registry.ModBlockEntities;
import com.pitchatent.registry.ModBlocks;
import com.pitchatent.registry.ModItems;
import com.pitchatent.tent.PoleStage;
import com.pitchatent.tent.RopeSessionManager;
import com.pitchatent.tent.StakeStage;
import com.pitchatent.tent.TentAnchorNode;
import com.pitchatent.tent.TentCanvasPart;
import com.pitchatent.tent.TentCorner;
import com.pitchatent.tent.TentGeometry;
import com.pitchatent.tent.TentPoleEnd;
import com.pitchatent.tent.TentPoleSlot;
import com.pitchatent.tent.TentRopeEdge;
import com.pitchatent.tent.TentRopeHelper;
import com.pitchatent.tent.TentStage;
import com.pitchatent.tent.TentType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Containers;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Single source of truth for a pitched (or in-progress) tent structure.
 * Lives at local (0, 0, 0) (front pole base) and coordinates all stakes, poles,
 * ropes, canvas, NBT persistence, client sync, and safe disassembly.
 */
public class TentCoreBlockEntity extends BlockEntity {
    private static final String TAG_TENT_TYPE = "TentType";
    private static final String TAG_FACING = "Facing";
    private static final String TAG_STAGE = "Stage";
    private static final String TAG_STAKES = "Stakes";
    private static final String TAG_POLES = "Poles";
    private static final String TAG_ROPES_MASK = "RopesMask";
    private static final String TAG_ROPE_ITEMS = "RopeItems";
    private static final String TAG_HAS_TARP = "HasTarp";
    private static final String TAG_ACTIVE_ROPE_ANCHORS = "ActiveRopeAnchors";

    private static final DustParticleOptions ERROR_PARTICLE =
            new DustParticleOptions(new Vector3f(1.0F, 0.22F, 0.22F), 1.3F);

    private TentType tentType = TentType.EXPEDITION_A_FRAME;
    private Direction facing = Direction.NORTH;
    private TentStage stage = TentStage.STAKES;
    private final StakeStage[] stakes = new StakeStage[4];
    private final PoleStage[] poles = new PoleStage[2];
    private byte ropesMask = 0;
    private final List<ItemStack> ropeItems = new ArrayList<>();
    private boolean hasTarp = false;

    /**
     * Transient map of players currently stretching a rope from an anchor on this tent.
     * Synced via getUpdateTag() for TentCoreRenderer, intentionally not persisted to disk.
     */
    private final Map<UUID, TentAnchorNode> activeRopeAnchors = new HashMap<>();

    /**
     * Re-entrancy guard preventing duplicate item drops when removing multiblock parts.
     */
    private boolean isDisassembling = false;

    public TentCoreBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.TENT_CORE.get(), pos, state);
        Arrays.fill(this.stakes, StakeStage.MARKER);
        Arrays.fill(this.poles, PoleStage.EMPTY);
        if (state.hasProperty(TentCoreBlock.FACING)) {
            this.facing = state.getValue(TentCoreBlock.FACING);
        }
    }

    public static boolean createNewTent(
            Level level,
            BlockPos corePos,
            Direction facing,
            TentType type,
            TentCorner initialCorner
    ) {
        Direction forward = TentGeometry.sanitizeFacing(facing);
        BlockState coreState = ModBlocks.TENT_CORE.get().defaultBlockState()
                .setValue(TentCoreBlock.FACING, forward)
                .setValue(TentCoreBlock.POLE_STAGE, PoleStage.EMPTY);

        if (!level.setBlock(corePos, coreState, Block.UPDATE_ALL)) {
            return false;
        }

        if (!(level.getBlockEntity(corePos) instanceof TentCoreBlockEntity core)) {
            return false;
        }

        core.tentType = type;
        core.facing = forward;
        core.stage = TentStage.STAKES;
        Arrays.fill(core.stakes, StakeStage.MARKER);
        Arrays.fill(core.poles, PoleStage.EMPTY);
        core.stakes[initialCorner.getIndex()] = StakeStage.LOOSE;

        for (TentCorner corner : TentCorner.values()) {
            BlockPos cornerPos = TentGeometry.getCornerPos(corePos, forward, type, corner);
            BlockState stakeState = ModBlocks.TENT_STAKE.get().defaultBlockState()
                    .setValue(TentStakeBlock.FACING, forward)
                    .setValue(TentStakeBlock.CORNER, corner)
                    .setValue(TentStakeBlock.STAGE, core.stakes[corner.getIndex()]);
            level.setBlock(cornerPos, stakeState, Block.UPDATE_ALL);
        }

        core.syncToClient();
        return true;
    }

    public TentType getTentType() {
        return this.tentType;
    }

    public Direction getFacing() {
        return this.facing;
    }

    public TentStage getStage() {
        return this.stage;
    }

    public StakeStage getStakeStage(TentCorner corner) {
        return this.stakes[corner.getIndex()];
    }

    public PoleStage getPoleStage(TentPoleEnd end) {
        return this.poles[end.getIndex()];
    }

    public byte getRopesMask() {
        return this.ropesMask;
    }

    public boolean hasRope(TentRopeEdge edge) {
        return (this.ropesMask & edge.getBitMask()) != 0;
    }

    public int countRopes() {
        return Integer.bitCount(this.ropesMask & 0xFF);
    }

    public boolean hasTarp() {
        return this.hasTarp;
    }

    public boolean isDisassembling() {
        return this.isDisassembling;
    }

    public Map<UUID, TentAnchorNode> getActiveRopeAnchors() {
        return Collections.unmodifiableMap(this.activeRopeAnchors);
    }

    public boolean hasActiveRopeAnchors() {
        return !this.activeRopeAnchors.isEmpty();
    }

    public void setActiveRopeAnchor(UUID playerId, TentAnchorNode node) {
        this.activeRopeAnchors.put(playerId, node);
        syncToClient();
    }

    public void clearActiveRopeAnchor(UUID playerId) {
        if (this.activeRopeAnchors.remove(playerId) != null) {
            syncToClient();
        }
    }

    public InteractionResult handleStakeInteract(TentCorner corner, Player player, InteractionHand hand, ItemStack stack) {
        if (this.level == null) {
            return InteractionResult.PASS;
        }

        StakeStage current = this.stakes[corner.getIndex()];

        if (current == StakeStage.MARKER) {
            if (stack.getItem() instanceof TentStakeItem) {
                if (!this.level.isClientSide) {
                    setStakeStage(corner, StakeStage.LOOSE);
                    if (!player.getAbilities().instabuild) {
                        stack.shrink(1);
                    }
                    BlockPos cornerPos = TentGeometry.getCornerPos(this.worldPosition, this.facing, this.tentType, corner);
                    this.level.playSound(null, cornerPos, SoundEvents.WOOD_PLACE, SoundSource.BLOCKS, 0.85F, 1.05F);
                    player.displayClientMessage(
                            Component.translatable("message.pitchatent.stake_placed", countPlacedStakes(), 4),
                            true
                    );
                }
                return InteractionResult.sidedSuccess(this.level.isClientSide);
            }
            if (!this.level.isClientSide) {
                player.displayClientMessage(Component.translatable("message.pitchatent.need_stake"), true);
            }
            return InteractionResult.sidedSuccess(this.level.isClientSide);
        }

        if (current == StakeStage.LOOSE) {
            if (stack.getItem() instanceof CampingHammerItem) {
                if (!this.level.isClientSide) {
                    setStakeStage(corner, StakeStage.HAMMERED);
                    damageHammer(stack, player, hand);
                    BlockPos cornerPos = TentGeometry.getCornerPos(this.worldPosition, this.facing, this.tentType, corner);
                    playHammerFeedback(cornerPos);

                    int hammered = countHammeredStakes();
                    if (hammered == 4) {
                        advanceToPolesStage(player);
                    } else {
                        player.displayClientMessage(
                                Component.translatable("message.pitchatent.stake_hammered", hammered, 4),
                                true
                        );
                    }
                }
                return InteractionResult.sidedSuccess(this.level.isClientSide);
            }
            if (!this.level.isClientSide) {
                player.displayClientMessage(Component.translatable("message.pitchatent.need_hammer_stake"), true);
            }
            return InteractionResult.sidedSuccess(this.level.isClientSide);
        }

        if (current == StakeStage.HAMMERED) {
            if (this.stage == TentStage.ROPES) {
                return handleRopeInteract(TentAnchorNode.fromCorner(corner), player, hand, stack);
            }
            if (this.stage == TentStage.TARP_DRAPE) {
                return handleTarpApply(player, hand, stack);
            }
        }

        if (current == StakeStage.TARP_LOOSE && this.stage == TentStage.TARP_TENSION) {
            return handleCornerTension(corner, player);
        }

        if (current == StakeStage.TARP_TIGHT && this.stage == TentStage.TARP_TENSION) {
            if (!this.level.isClientSide) {
                player.displayClientMessage(
                        Component.translatable("message.pitchatent.corner_already_tight", countTightenedCorners(), 4),
                        true
                );
            }
            return InteractionResult.sidedSuccess(this.level.isClientSide);
        }

        return InteractionResult.PASS;
    }

    public InteractionResult handlePoleInteract(TentPoleEnd end, Player player, InteractionHand hand, ItemStack stack) {
        if (this.level == null) {
            return InteractionResult.PASS;
        }

        PoleStage current = this.poles[end.getIndex()];

        if (current == PoleStage.MARKER) {
            if (stack.getItem() instanceof TentPoleItem) {
                if (!this.level.isClientSide) {
                    BlockPos basePos = TentGeometry.getPoleBasePos(this.worldPosition, this.facing, this.tentType, end);
                    BlockPos topPos = TentGeometry.getPoleTopPos(this.worldPosition, this.facing, this.tentType, end);
                    if (!canPlacePoleCell(topPos)) {
                        player.displayClientMessage(Component.translatable("message.pitchatent.pole_obstructed"), true);
                        return InteractionResult.FAIL;
                    }

                    setPoleStage(end, PoleStage.LOOSE);
                    if (!player.getAbilities().instabuild) {
                        stack.shrink(1);
                    }
                    this.level.playSound(null, basePos, SoundEvents.WOOD_PLACE, SoundSource.BLOCKS, 0.9F, 0.95F);
                    player.displayClientMessage(
                            Component.translatable("message.pitchatent.pole_placed", countPlacedPoles(), 2),
                            true
                    );
                }
                return InteractionResult.sidedSuccess(this.level.isClientSide);
            }
            if (!this.level.isClientSide) {
                player.displayClientMessage(Component.translatable("message.pitchatent.need_pole"), true);
            }
            return InteractionResult.sidedSuccess(this.level.isClientSide);
        }

        if (current == PoleStage.LOOSE) {
            if (stack.getItem() instanceof CampingHammerItem) {
                if (!this.level.isClientSide) {
                    setPoleStage(end, PoleStage.HAMMERED);
                    damageHammer(stack, player, hand);
                    BlockPos basePos = TentGeometry.getPoleBasePos(this.worldPosition, this.facing, this.tentType, end);
                    playHammerFeedback(basePos);

                    int hammered = countHammeredPoles();
                    if (hammered == 2) {
                        this.stage = TentStage.ROPES;
                        this.level.playSound(null, this.worldPosition, SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.BLOCKS, 0.4F, 1.25F);
                        player.displayClientMessage(Component.translatable("message.pitchatent.frame_ready_for_ropes"), true);
                        syncToClient();
                    } else {
                        player.displayClientMessage(
                                Component.translatable("message.pitchatent.pole_hammered", hammered, 2),
                                true
                        );
                    }
                }
                return InteractionResult.sidedSuccess(this.level.isClientSide);
            }
            if (!this.level.isClientSide) {
                player.displayClientMessage(Component.translatable("message.pitchatent.need_hammer_pole"), true);
            }
            return InteractionResult.sidedSuccess(this.level.isClientSide);
        }

        if (current == PoleStage.HAMMERED) {
            if (this.stage == TentStage.ROPES) {
                return handleRopeInteract(TentAnchorNode.fromPoleEnd(end), player, hand, stack);
            }
            if (this.stage == TentStage.TARP_DRAPE) {
                return handleTarpApply(player, hand, stack);
            }
            if (this.stage == TentStage.TARP_TENSION) {
                if (!this.level.isClientSide) {
                    player.displayClientMessage(
                            Component.translatable("message.pitchatent.tarp_need_tension", countTightenedCorners(), 4),
                            true
                    );
                }
                return InteractionResult.sidedSuccess(this.level.isClientSide);
            }
        }

        return InteractionResult.PASS;
    }

    private InteractionResult handleRopeInteract(TentAnchorNode clickedNode, Player player, InteractionHand hand, ItemStack stack) {
        if (this.level == null) {
            return InteractionResult.PASS;
        }

        if (!TentRopeHelper.isValidRope(stack)) {
            if (!this.level.isClientSide) {
                player.displayClientMessage(
                        Component.translatable("message.pitchatent.need_rope", countRopes(), TentRopeEdge.TOTAL_EDGES),
                        true
                );
            }
            return InteractionResult.sidedSuccess(this.level.isClientSide);
        }

        if (this.level.isClientSide) {
            return InteractionResult.SUCCESS;
        }

        RopeSessionManager.ActiveRopeSession session = RopeSessionManager.getSession(player);
        BlockPos anchorBlockPos = TentGeometry.toWorldPos(
                this.worldPosition,
                this.facing,
                this.tentType.getAnchorBlockOffset(clickedNode)
        );

        // Start a new rope link
        if (session == null) {
            if (!hasUntiedEdgeTouching(clickedNode)) {
                player.displayClientMessage(Component.translatable("message.pitchatent.rope_node_full"), true);
                return InteractionResult.CONSUME;
            }
            RopeSessionManager.startSession(player, this.level, this, clickedNode);
            this.level.playSound(null, anchorBlockPos, SoundEvents.LEASH_KNOT_PLACE, SoundSource.BLOCKS, 0.7F, 1.15F);
            player.displayClientMessage(Component.translatable("message.pitchatent.rope_started"), true);
            return InteractionResult.CONSUME;
        }

        // Validate same dimension and same tent
        if (!session.dimension().equals(this.level.dimension()) || !session.corePos().equals(this.worldPosition)) {
            player.displayClientMessage(Component.translatable("message.pitchatent.rope_wrong_tent"), true);
            this.level.playSound(null, anchorBlockPos, SoundEvents.WOOD_HIT, SoundSource.BLOCKS, 0.5F, 0.65F);
            return InteractionResult.CONSUME;
        }

        // Clicking same node cancels current rope link
        if (session.startNode() == clickedNode) {
            RopeSessionManager.clearSession(player, this.level, true);
            this.level.playSound(null, anchorBlockPos, SoundEvents.LEASH_KNOT_BREAK, SoundSource.BLOCKS, 0.5F, 1.1F);
            return InteractionResult.CONSUME;
        }

        // Validate edge between startNode and clickedNode
        TentRopeEdge edge = TentRopeEdge.between(session.startNode(), clickedNode);
        if (edge == null) {
            player.displayClientMessage(Component.translatable("message.pitchatent.rope_invalid_pair"), true);
            this.level.playSound(null, anchorBlockPos, SoundEvents.WOOD_HIT, SoundSource.BLOCKS, 0.5F, 0.65F);
            return InteractionResult.CONSUME;
        }

        if (hasRope(edge)) {
            player.displayClientMessage(Component.translatable("message.pitchatent.rope_already_tied"), true);
            RopeSessionManager.clearSession(player, this.level, false);
            return InteractionResult.CONSUME;
        }

        // Tie the rope and record the exact ItemStack consumed
        ItemStack consumed = stack.copyWithCount(1);
        if (!player.getAbilities().instabuild) {
            stack.shrink(1);
        }

        this.ropesMask |= edge.getBitMask();
        this.ropeItems.add(consumed);
        RopeSessionManager.clearSession(player, this.level, false);

        this.level.playSound(null, anchorBlockPos, SoundEvents.LEASH_KNOT_PLACE, SoundSource.BLOCKS, 0.9F, 0.92F);

        int tiedCount = countRopes();
        if (tiedCount >= TentRopeEdge.TOTAL_EDGES) {
            this.stage = TentStage.TARP_DRAPE;
            this.level.playSound(null, this.worldPosition, SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.BLOCKS, 0.45F, 1.25F);
            player.displayClientMessage(Component.translatable("message.pitchatent.ropes_complete_apply_tarp"), true);
        } else {
            player.displayClientMessage(
                    Component.translatable("message.pitchatent.rope_tied", tiedCount, TentRopeEdge.TOTAL_EDGES),
                    true
            );
        }

        syncToClient();
        return InteractionResult.CONSUME;
    }

    private boolean hasUntiedEdgeTouching(TentAnchorNode node) {
        for (TentRopeEdge edge : TentRopeEdge.values()) {
            if (edge.touches(node) && !hasRope(edge)) {
                return true;
            }
        }
        return false;
    }

    private InteractionResult handleTarpApply(Player player, InteractionHand hand, ItemStack stack) {
        if (this.level == null) {
            return InteractionResult.PASS;
        }

        if (!(stack.getItem() instanceof CanvasTarpItem)) {
            if (!this.level.isClientSide) {
                player.displayClientMessage(Component.translatable("message.pitchatent.need_tarp"), true);
            }
            return InteractionResult.sidedSuccess(this.level.isClientSide);
        }

        if (this.level.isClientSide) {
            return InteractionResult.SUCCESS;
        }

        // Verify all canvas cells are clear (do not overwrite player-placed blocks)
        for (TentCanvasPart part : TentCanvasPart.values()) {
            BlockPos partPos = TentGeometry.getCanvasPos(this.worldPosition, this.facing, this.tentType, part);
            BlockState existing = this.level.getBlockState(partPos);
            if (!existing.canBeReplaced() && !(existing.getBlock() instanceof TentCanvasBlock)) {
                player.displayClientMessage(Component.translatable("message.pitchatent.tarp_obstructed"), true);
                this.level.playSound(null, partPos, SoundEvents.WOOD_HIT, SoundSource.BLOCKS, 0.5F, 0.65F);
                if (this.level instanceof ServerLevel serverLevel) {
                    serverLevel.sendParticles(
                            ERROR_PARTICLE,
                            partPos.getX() + 0.5,
                            partPos.getY() + 0.5,
                            partPos.getZ() + 0.5,
                            12,
                            0.25,
                            0.25,
                            0.25,
                            0.01
                    );
                }
                return InteractionResult.FAIL;
            }
        }

        if (!player.getAbilities().instabuild) {
            stack.shrink(1);
        }

        this.hasTarp = true;
        this.stage = TentStage.TARP_TENSION;

        placeOrUpdateAllCanvas(false);
        for (TentCorner corner : TentCorner.values()) {
            setStakeStageInternal(corner, StakeStage.TARP_LOOSE);
        }

        this.level.playSound(null, this.worldPosition, SoundEvents.WOOL_PLACE, SoundSource.BLOCKS, 1.0F, 0.85F);
        player.displayClientMessage(Component.translatable("message.pitchatent.tarp_draped"), true);
        syncToClient();
        return InteractionResult.CONSUME;
    }

    private InteractionResult handleCornerTension(TentCorner corner, Player player) {
        if (this.level == null) {
            return InteractionResult.PASS;
        }
        if (this.level.isClientSide) {
            return InteractionResult.SUCCESS;
        }

        setStakeStageInternal(corner, StakeStage.TARP_TIGHT);
        BlockPos cornerPos = TentGeometry.getCornerPos(this.worldPosition, this.facing, this.tentType, corner);
        this.level.playSound(null, cornerPos, SoundEvents.WOOL_STEP, SoundSource.BLOCKS, 0.9F, 1.1F);
        this.level.playSound(null, cornerPos, SoundEvents.LEASH_KNOT_PLACE, SoundSource.BLOCKS, 0.7F, 1.05F);

        if (this.level instanceof ServerLevel serverLevel) {
            serverLevel.sendParticles(
                    ParticleTypes.CLOUD,
                    cornerPos.getX() + 0.5,
                    cornerPos.getY() + 0.35,
                    cornerPos.getZ() + 0.5,
                    6,
                    0.15,
                    0.1,
                    0.15,
                    0.02
            );
        }

        int tight = countTightenedCorners();
        if (tight >= 4) {
            this.stage = TentStage.COMPLETE;
            placeOrUpdateAllCanvas(true);
            this.level.playSound(null, this.worldPosition, SoundEvents.WOOL_PLACE, SoundSource.BLOCKS, 0.9F, 1.05F);
            this.level.playSound(null, this.worldPosition, SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.BLOCKS, 0.5F, 1.3F);
            player.displayClientMessage(Component.translatable("message.pitchatent.tent_complete"), true);
        } else {
            player.displayClientMessage(
                    Component.translatable("message.pitchatent.corner_tightened", tight, 4),
                    true
            );
        }

        syncToClient();
        return InteractionResult.CONSUME;
    }

    private void placeOrUpdateAllCanvas(boolean tensioned) {
        if (this.level == null) {
            return;
        }
        for (TentCanvasPart part : TentCanvasPart.values()) {
            BlockPos pos = TentGeometry.getCanvasPos(this.worldPosition, this.facing, this.tentType, part);
            BlockState canvasState = ModBlocks.TENT_CANVAS.get().defaultBlockState()
                    .setValue(TentCanvasBlock.FACING, this.facing)
                    .setValue(TentCanvasBlock.PART, part)
                    .setValue(TentCanvasBlock.TENSIONED, tensioned);
            this.level.setBlock(pos, canvasState, Block.UPDATE_ALL);
        }
    }

    private void advanceToPolesStage(Player player) {
        if (this.level == null) {
            return;
        }
        this.stage = TentStage.POLES;
        setPoleStage(TentPoleEnd.FRONT, PoleStage.MARKER);
        setPoleStage(TentPoleEnd.BACK, PoleStage.MARKER);
        this.level.playSound(null, this.worldPosition, SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.BLOCKS, 0.4F, 1.15F);
        player.displayClientMessage(Component.translatable("message.pitchatent.stakes_complete_place_poles"), true);
        syncToClient();
    }

    private void setStakeStage(TentCorner corner, StakeStage newStage) {
        setStakeStageInternal(corner, newStage);
        syncToClient();
    }

    private void setStakeStageInternal(TentCorner corner, StakeStage newStage) {
        this.stakes[corner.getIndex()] = newStage;
        if (this.level != null) {
            BlockPos cornerPos = TentGeometry.getCornerPos(this.worldPosition, this.facing, this.tentType, corner);
            BlockState stakeState = ModBlocks.TENT_STAKE.get().defaultBlockState()
                    .setValue(TentStakeBlock.FACING, this.facing)
                    .setValue(TentStakeBlock.CORNER, corner)
                    .setValue(TentStakeBlock.STAGE, newStage);
            this.level.setBlock(cornerPos, stakeState, Block.UPDATE_ALL);
        }
    }

    private void setPoleStage(TentPoleEnd end, PoleStage newStage) {
        this.poles[end.getIndex()] = newStage;
        if (this.level != null) {
            if (end == TentPoleEnd.FRONT) {
                BlockState coreState = ModBlocks.TENT_CORE.get().defaultBlockState()
                        .setValue(TentCoreBlock.FACING, this.facing)
                        .setValue(TentCoreBlock.POLE_STAGE, newStage);
                this.level.setBlock(this.worldPosition, coreState, Block.UPDATE_ALL);

                BlockPos topPos = TentGeometry.getPoleSlotPos(this.worldPosition, this.facing, this.tentType, TentPoleSlot.FRONT_TOP);
                if (newStage == PoleStage.EMPTY) {
                    if (this.level.getBlockState(topPos).getBlock() instanceof TentPoleBlock) {
                        this.level.setBlock(topPos, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
                    }
                } else if (canPlacePoleCell(topPos)) {
                    BlockState topState = ModBlocks.TENT_POLE.get().defaultBlockState()
                            .setValue(TentPoleBlock.FACING, this.facing)
                            .setValue(TentPoleBlock.SLOT, TentPoleSlot.FRONT_TOP)
                            .setValue(TentPoleBlock.STAGE, newStage);
                    this.level.setBlock(topPos, topState, Block.UPDATE_ALL);
                }
            } else {
                BlockPos basePos = TentGeometry.getPoleSlotPos(this.worldPosition, this.facing, this.tentType, TentPoleSlot.BACK_BASE);
                BlockPos topPos = TentGeometry.getPoleSlotPos(this.worldPosition, this.facing, this.tentType, TentPoleSlot.BACK_TOP);
                if (newStage == PoleStage.EMPTY) {
                    if (this.level.getBlockState(basePos).getBlock() instanceof TentPoleBlock) {
                        this.level.setBlock(basePos, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
                    }
                    if (this.level.getBlockState(topPos).getBlock() instanceof TentPoleBlock) {
                        this.level.setBlock(topPos, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
                    }
                } else {
                    if (canPlacePoleCell(basePos)) {
                        BlockState baseState = ModBlocks.TENT_POLE.get().defaultBlockState()
                                .setValue(TentPoleBlock.FACING, this.facing)
                                .setValue(TentPoleBlock.SLOT, TentPoleSlot.BACK_BASE)
                                .setValue(TentPoleBlock.STAGE, newStage);
                        this.level.setBlock(basePos, baseState, Block.UPDATE_ALL);
                    }
                    if (canPlacePoleCell(topPos)) {
                        BlockState topState = ModBlocks.TENT_POLE.get().defaultBlockState()
                                .setValue(TentPoleBlock.FACING, this.facing)
                                .setValue(TentPoleBlock.SLOT, TentPoleSlot.BACK_TOP)
                                .setValue(TentPoleBlock.STAGE, newStage);
                        this.level.setBlock(topPos, topState, Block.UPDATE_ALL);
                    }
                }
            }
        }
        syncToClient();
    }

    private boolean canPlacePoleCell(BlockPos pos) {
        if (this.level == null) {
            return false;
        }
        BlockState existing = this.level.getBlockState(pos);
        return existing.canBeReplaced() || existing.getBlock() instanceof TentPoleBlock;
    }

    private void damageHammer(ItemStack hammer, Player player, InteractionHand hand) {
        if (!player.getAbilities().instabuild) {
            hammer.hurtAndBreak(1, player, p -> p.broadcastBreakEvent(hand));
        }
    }

    private void playHammerFeedback(BlockPos pos) {
        if (this.level == null) {
            return;
        }
        float pitch = 0.85F + this.level.random.nextFloat() * 0.2F;
        this.level.playSound(null, pos, SoundEvents.WOOD_HIT, SoundSource.BLOCKS, 0.9F, pitch);
        this.level.playSound(null, pos, SoundEvents.GRAVEL_PLACE, SoundSource.BLOCKS, 0.65F, 0.9F);

        if (this.level instanceof ServerLevel serverLevel) {
            BlockState ground = serverLevel.getBlockState(pos.below());
            if (ground.isAir()) {
                ground = Blocks.DIRT.defaultBlockState();
            }
            serverLevel.sendParticles(
                    new BlockParticleOption(ParticleTypes.BLOCK, ground),
                    pos.getX() + 0.5,
                    pos.getY() + 0.15,
                    pos.getZ() + 0.5,
                    14,
                    0.18,
                    0.12,
                    0.18,
                    0.08
            );
        }
    }

    /**
     * Clean Shift + Right-Click disassembly returning invested items directly to the player
     * (or dropping at their feet if inventory is full).
     */
    public void disassemble(Player player) {
        if (this.isDisassembling || this.level == null || this.level.isClientSide) {
            return;
        }
        this.isDisassembling = true;
        RopeSessionManager.clearSessionsForTent(this.level, this.worldPosition);
        this.activeRopeAnchors.clear();

        int stakeCount = countPlacedStakes();
        int poleCount = countPlacedPoles();
        int ropeCount = this.ropeItems.size();
        int tarpCount = this.hasTarp ? 1 : 0;
        List<ItemStack> itemsToReturn = collectAndClearInvestedItems();

        removeAllTentBlocks();

        if (!player.getAbilities().instabuild) {
            for (ItemStack item : itemsToReturn) {
                player.getInventory().placeItemBackInInventory(item);
            }
        }

        this.level.playSound(null, player.blockPosition(), SoundEvents.WOOD_BREAK, SoundSource.BLOCKS, 0.85F, 0.9F);
        player.displayClientMessage(
                Component.translatable("message.pitchatent.tent_disassembled_full", stakeCount, poleCount, ropeCount, tarpCount),
                true
        );
    }

    /**
     * Safe disassembly triggered by survival block breaking or explosions on any tent part.
     */
    public void disassembleAndDrop(BlockPos dropPos) {
        if (this.isDisassembling || this.level == null || this.level.isClientSide) {
            return;
        }
        this.isDisassembling = true;
        RopeSessionManager.clearSessionsForTent(this.level, this.worldPosition);
        this.activeRopeAnchors.clear();

        List<ItemStack> itemsToDrop = collectAndClearInvestedItems();
        removeAllTentBlocks();

        for (ItemStack item : itemsToDrop) {
            Containers.dropItemStack(
                    this.level,
                    dropPos.getX() + 0.5,
                    dropPos.getY() + 0.35,
                    dropPos.getZ() + 0.5,
                    item
            );
        }
    }

    private List<ItemStack> collectAndClearInvestedItems() {
        List<ItemStack> drops = new ArrayList<>();

        int stakeCount = countPlacedStakes();
        if (stakeCount > 0) {
            drops.add(new ItemStack(ModItems.TENT_STAKE.get(), stakeCount));
        }

        int poleCount = countPlacedPoles();
        if (poleCount > 0) {
            drops.add(new ItemStack(ModItems.TENT_POLE.get(), poleCount));
        }

        for (ItemStack rope : this.ropeItems) {
            if (!rope.isEmpty()) {
                drops.add(rope.copy());
            }
        }

        if (this.hasTarp) {
            drops.add(new ItemStack(ModItems.CANVAS_TARP.get(), 1));
        }

        // Clear immediately before block removal so re-entry can never duplicate drops
        Arrays.fill(this.stakes, StakeStage.MARKER);
        Arrays.fill(this.poles, PoleStage.EMPTY);
        this.ropesMask = 0;
        this.ropeItems.clear();
        this.hasTarp = false;

        return drops;
    }

    private void removeAllTentBlocks() {
        if (this.level == null) {
            return;
        }

        for (TentCanvasPart part : TentCanvasPart.values()) {
            BlockPos pos = TentGeometry.getCanvasPos(this.worldPosition, this.facing, this.tentType, part);
            if (this.level.getBlockState(pos).getBlock() instanceof TentCanvasBlock) {
                this.level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
            }
        }

        for (TentCorner corner : TentCorner.values()) {
            BlockPos pos = TentGeometry.getCornerPos(this.worldPosition, this.facing, this.tentType, corner);
            if (this.level.getBlockState(pos).getBlock() instanceof TentStakeBlock) {
                this.level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
            }
        }

        for (TentPoleSlot slot : TentPoleSlot.values()) {
            BlockPos pos = TentGeometry.getPoleSlotPos(this.worldPosition, this.facing, this.tentType, slot);
            if (this.level.getBlockState(pos).getBlock() instanceof TentPoleBlock) {
                this.level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
            }
        }

        if (this.level.getBlockState(this.worldPosition).getBlock() instanceof TentCoreBlock) {
            this.level.setBlock(this.worldPosition, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
        }
    }

    public int countPlacedStakes() {
        int count = 0;
        for (StakeStage s : this.stakes) {
            if (s.hasPhysicalStake()) {
                count++;
            }
        }
        return count;
    }

    public int countHammeredStakes() {
        int count = 0;
        for (StakeStage s : this.stakes) {
            if (s.isHammeredOrBeyond()) {
                count++;
            }
        }
        return count;
    }

    public int countTightenedCorners() {
        int count = 0;
        for (StakeStage s : this.stakes) {
            if (s == StakeStage.TARP_TIGHT) {
                count++;
            }
        }
        return count;
    }

    public int countPlacedPoles() {
        int count = 0;
        for (PoleStage p : this.poles) {
            if (p.hasPhysicalPole()) {
                count++;
            }
        }
        return count;
    }

    public int countHammeredPoles() {
        int count = 0;
        for (PoleStage p : this.poles) {
            if (p == PoleStage.HAMMERED) {
                count++;
            }
        }
        return count;
    }

    public void syncToClient() {
        setChanged();
        if (this.level != null && !this.level.isClientSide) {
            BlockState state = getBlockState();
            this.level.sendBlockUpdated(this.worldPosition, state, state, Block.UPDATE_ALL);
        }
    }

    @Override
    public AABB getRenderBoundingBox() {
        return TentGeometry.getRenderBoundingBox(this.worldPosition, this.facing, this.tentType);
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        tag.putString(TAG_TENT_TYPE, this.tentType.getSerializedName());
        tag.putString(TAG_FACING, this.facing.getSerializedName());
        tag.putString(TAG_STAGE, this.stage.getSerializedName());

        byte[] stakeBytes = new byte[this.stakes.length];
        for (int i = 0; i < this.stakes.length; i++) {
            stakeBytes[i] = (byte) this.stakes[i].getId();
        }
        tag.putByteArray(TAG_STAKES, stakeBytes);

        byte[] poleBytes = new byte[this.poles.length];
        for (int i = 0; i < this.poles.length; i++) {
            poleBytes[i] = (byte) this.poles[i].getId();
        }
        tag.putByteArray(TAG_POLES, poleBytes);

        tag.putByte(TAG_ROPES_MASK, this.ropesMask);

        ListTag ropeList = new ListTag();
        for (ItemStack rope : this.ropeItems) {
            if (!rope.isEmpty()) {
                ropeList.add(rope.save(new CompoundTag()));
            }
        }
        tag.put(TAG_ROPE_ITEMS, ropeList);
        tag.putBoolean(TAG_HAS_TARP, this.hasTarp);
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        this.tentType = TentType.fromSerializedName(tag.getString(TAG_TENT_TYPE));
        Direction loadedFacing = Direction.byName(tag.getString(TAG_FACING));
        this.facing = TentGeometry.sanitizeFacing(loadedFacing);
        this.stage = TentStage.fromSerializedName(tag.getString(TAG_STAGE));

        byte[] stakeBytes = tag.getByteArray(TAG_STAKES);
        Arrays.fill(this.stakes, StakeStage.MARKER);
        for (int i = 0; i < Math.min(this.stakes.length, stakeBytes.length); i++) {
            this.stakes[i] = StakeStage.byId(stakeBytes[i]);
        }

        byte[] poleBytes = tag.getByteArray(TAG_POLES);
        Arrays.fill(this.poles, PoleStage.EMPTY);
        for (int i = 0; i < Math.min(this.poles.length, poleBytes.length); i++) {
            this.poles[i] = PoleStage.byId(poleBytes[i]);
        }

        this.ropesMask = tag.getByte(TAG_ROPES_MASK);

        this.ropeItems.clear();
        if (tag.contains(TAG_ROPE_ITEMS, Tag.TAG_LIST)) {
            ListTag ropeList = tag.getList(TAG_ROPE_ITEMS, Tag.TAG_COMPOUND);
            for (int i = 0; i < ropeList.size(); i++) {
                ItemStack stack = ItemStack.of(ropeList.getCompound(i));
                if (!stack.isEmpty()) {
                    this.ropeItems.add(stack);
                }
            }
        }

        this.hasTarp = tag.getBoolean(TAG_HAS_TARP);

        this.activeRopeAnchors.clear();
        if (tag.contains(TAG_ACTIVE_ROPE_ANCHORS, Tag.TAG_COMPOUND)) {
            CompoundTag anchorsTag = tag.getCompound(TAG_ACTIVE_ROPE_ANCHORS);
            for (String key : anchorsTag.getAllKeys()) {
                try {
                    UUID uuid = UUID.fromString(key);
                    TentAnchorNode node = TentAnchorNode.fromSerializedName(anchorsTag.getString(key));
                    if (node != null) {
                        this.activeRopeAnchors.put(uuid, node);
                    }
                } catch (IllegalArgumentException ignored) {
                }
            }
        }
    }

    @Override
    public CompoundTag getUpdateTag() {
        CompoundTag tag = saveWithoutMetadata();
        if (!this.activeRopeAnchors.isEmpty()) {
            CompoundTag anchorsTag = new CompoundTag();
            for (Map.Entry<UUID, TentAnchorNode> entry : this.activeRopeAnchors.entrySet()) {
                anchorsTag.putString(entry.getKey().toString(), entry.getValue().getSerializedName());
            }
            tag.put(TAG_ACTIVE_ROPE_ANCHORS, anchorsTag);
        }
        return tag;
    }

    @Nullable
    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }
}
