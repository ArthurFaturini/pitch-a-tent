package com.pitchatent.blockentity;

import com.pitchatent.Config;
import com.pitchatent.advancement.TentActionTrigger;
import com.pitchatent.block.ITentPartBlock;
import com.pitchatent.block.TentCanvasBlock;
import com.pitchatent.block.TentCoreBlock;
import com.pitchatent.block.TentPoleBlock;
import com.pitchatent.block.TentStakeBlock;
import com.pitchatent.item.CampingHammerItem;
import com.pitchatent.item.CanvasTarpItem;
import com.pitchatent.item.GroundsheetItem;
import com.pitchatent.item.TentPoleItem;
import com.pitchatent.item.TentStakeItem;
import com.pitchatent.registry.ModBlockEntities;
import com.pitchatent.registry.ModBlocks;
import com.pitchatent.registry.ModCriteriaTriggers;
import com.pitchatent.registry.ModItems;
import com.pitchatent.sleepingbag.RestingSessionManager;
import com.pitchatent.tent.GroundsheetState;
import com.pitchatent.tent.HammeringRules;
import com.pitchatent.tent.PoleStage;
import com.pitchatent.tent.ReverseDisassemblyRules;
import com.pitchatent.tent.RopeSessionManager;
import com.pitchatent.tent.StakeStage;
import com.pitchatent.tent.TentAnchorNode;
import com.pitchatent.tent.TentCanvasPart;
import com.pitchatent.tent.TentCorner;
import com.pitchatent.tent.TentDoorState;
import com.pitchatent.tent.TentGeometry;
import com.pitchatent.tent.TentPoleEnd;
import com.pitchatent.tent.TentPoleSlot;
import com.pitchatent.tent.TentRopeEdge;
import com.pitchatent.tent.TentRopeHelper;
import com.pitchatent.tent.TentStage;
import com.pitchatent.tent.TentType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Vec3i;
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
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.Containers;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

/**
 * Single source of truth for a pitched (or in-progress) tent structure.
 * Lives at local (0, 0, 0) (front pole base) and coordinates all stakes, poles,
 * ropes, canvas, NBT persistence, client sync, tactile feedback, and safe disassembly.
 */
public class TentCoreBlockEntity extends BlockEntity {
    private static final String TAG_TENT_TYPE = "TentType";
    private static final String TAG_FACING = "Facing";
    private static final String TAG_STAGE = "Stage";
    private static final String TAG_STAKES = "Stakes";
    private static final String TAG_STAKE_HITS = "StakeHits";
    private static final String TAG_STAKE_TARGETS = "StakeTargets";
    private static final String TAG_POLES = "Poles";
    private static final String TAG_POLE_HITS = "PoleHits";
    private static final String TAG_POLE_TARGETS = "PoleTargets";
    private static final String TAG_ROPES_MASK = "RopesMask";
    private static final String TAG_ROPE_ITEMS = "RopeItems";
    private static final String TAG_HAS_TARP = "HasTarp";
    private static final String TAG_TARP_COLOR = "TarpColor";
    private static final String TAG_FRONT_DOOR = "FrontDoor";
    private static final String TAG_BACK_DOOR = "BackDoor";
    private static final String TAG_ACTIVE_ROPE_ANCHORS = "ActiveRopeAnchors";

    private static final DustParticleOptions ERROR_PARTICLE =
            new DustParticleOptions(new Vector3f(1.0F, 0.16F, 0.16F), 1.4F);

    private TentType tentType = TentType.EXPEDITION_A_FRAME;
    private Direction facing = Direction.NORTH;
    private TentStage stage = TentStage.STAKES;
    private final StakeStage[] stakes = new StakeStage[4];
    private final byte[] stakeHits = new byte[4];
    private final byte[] stakeTargets = new byte[4];
    private final PoleStage[] poles = new PoleStage[2];
    private final byte[] poleHits = new byte[2];
    private final byte[] poleTargets = new byte[2];
    private byte ropesMask = 0;
    private final List<ItemStack> ropeItems = new ArrayList<>();
    private boolean hasTarp = false;
    @Nullable
    private DyeColor tarpColor = null;
    private final GroundsheetState groundsheet = new GroundsheetState();
    private TentDoorState frontDoorState = TentDoorState.OPEN;
    private TentDoorState backDoorState = TentDoorState.CLOSED;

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
        Arrays.fill(core.stakeHits, (byte) 0);
        Arrays.fill(core.stakeTargets, (byte) 0);
        Arrays.fill(core.poles, PoleStage.EMPTY);
        Arrays.fill(core.poleHits, (byte) 0);
        Arrays.fill(core.poleTargets, (byte) 0);
        core.stakes[initialCorner.getIndex()] = StakeStage.LOOSE;

        for (TentCorner corner : TentCorner.values()) {
            BlockPos cornerPos = TentGeometry.getCornerPos(corePos, forward, type, corner);
            if (corner == initialCorner) {
                core.stakeTargets[corner.getIndex()] = core.rollRequiredHits(cornerPos);
            }
            BlockState stakeState = ModBlocks.TENT_STAKE.get().defaultBlockState()
                    .setValue(TentStakeBlock.FACING, forward)
                    .setValue(TentStakeBlock.CORNER, corner)
                    .setValue(TentStakeBlock.STAGE, core.stakes[corner.getIndex()])
                    .setValue(TentStakeBlock.DRIVE_LEVEL, 0);
            level.setBlock(cornerPos, stakeState, Block.UPDATE_ALL);

            if (corner != initialCorner && level instanceof ServerLevel serverLevel) {
                serverLevel.sendParticles(
                        ParticleTypes.END_ROD,
                        cornerPos.getX() + 0.5,
                        cornerPos.getY() + 0.5,
                        cornerPos.getZ() + 0.5,
                        4,
                        0.12,
                        0.2,
                        0.12,
                        0.01
                );
            }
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

    @Nullable
    public DyeColor getTarpColor() {
        return this.tarpColor;
    }

    public boolean hasGroundsheet() {
        return this.groundsheet.isInstalled();
    }

    @Nullable
    public DyeColor getGroundsheetColor() {
        return this.groundsheet.getColor();
    }

    public TentDoorState getFrontDoorState() {
        return this.frontDoorState;
    }

    public TentDoorState getBackDoorState() {
        return this.backDoorState;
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
                    BlockPos cornerPos = TentGeometry.getCornerPos(this.worldPosition, this.facing, this.tentType, corner);
                    int idx = corner.getIndex();
                    this.stakeHits[idx] = 0;
                    this.stakeTargets[idx] = rollRequiredHits(cornerPos);
                    setStakeStage(corner, StakeStage.LOOSE);
                    if (!player.getAbilities().instabuild) {
                        stack.shrink(1);
                    }
                    int placed = countPlacedStakes();
                    this.level.playSound(null, cornerPos, SoundEvents.WOOD_PLACE, SoundSource.BLOCKS, 0.85F, 0.95F + placed * 0.05F);
                    spawnWoodParticles(cornerPos, 5);
                    player.displayClientMessage(
                            Component.translatable("message.pitchatent.stake_placed", placed, 4),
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
            if (stack.getItem() instanceof CampingHammerItem hammer) {
                if (!this.level.isClientSide) {
                    damageHammer(stack, player, hand);
                    BlockPos cornerPos = TentGeometry.getCornerPos(this.worldPosition, this.facing, this.tentType, corner);
                    int idx = corner.getIndex();
                    int target = Math.max(1, this.stakeTargets[idx]);
                    int nextHits = this.stakeHits[idx] + 1;
                    boolean singleHitTriggered = rollSingleHitDrive(hammer, nextHits, target);
                    boolean driven = !Config.progressiveHammering || nextHits >= target || singleHitTriggered;

                    if (driven) {
                        this.stakeHits[idx] = (byte) target;
                        setStakeStage(corner, StakeStage.HAMMERED);
                        playHammerFeedback(cornerPos, false, true, singleHitTriggered, 1.0F);

                        int hammered = countHammeredStakes();
                        if (hammered == 4) {
                            advanceToPolesStage(player);
                        } else {
                            this.level.playSound(null, cornerPos, SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.BLOCKS, 0.24F, 0.92F + hammered * 0.06F);
                            player.displayClientMessage(
                                    Component.translatable("message.pitchatent.stake_hammered"),
                                    true
                            );
                        }
                    } else {
                        this.stakeHits[idx] = (byte) nextHits;
                        setStakeStageInternal(corner, StakeStage.LOOSE);
                        setChanged();
                        playHammerFeedback(cornerPos, false, false, false, (float) nextHits / (float) target);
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
            if (this.stage == TentStage.STAKES && countHammeredStakes() == 4) {
                if (!this.level.isClientSide) {
                    advanceToPolesStage(player);
                }
                return InteractionResult.sidedSuccess(this.level.isClientSide);
            }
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

        if (current == StakeStage.TARP_TIGHT && this.stage == TentStage.COMPLETE
                && !player.isShiftKeyDown() && stack.getItem() instanceof GroundsheetItem) {
            return handleGroundsheetApply(player, stack);
        }

        return InteractionResult.PASS;
    }

    public InteractionResult handlePoleInteract(TentPoleEnd end, Player player, InteractionHand hand, ItemStack stack) {
        if (this.level == null) {
            return InteractionResult.PASS;
        }

        PoleStage current = this.poles[end.getIndex()];

        if (current == PoleStage.EMPTY && this.stage == TentStage.STAKES && countHammeredStakes() == 4) {
            if (!this.level.isClientSide) {
                advanceToPolesStage(player);
            }
            return InteractionResult.sidedSuccess(this.level.isClientSide);
        }

        if (current == PoleStage.MARKER) {
            if (stack.getItem() instanceof TentPoleItem) {
                if (!this.level.isClientSide) {
                    BlockPos basePos = TentGeometry.getPoleBasePos(this.worldPosition, this.facing, this.tentType, end);
                    BlockPos topPos = TentGeometry.getPoleTopPos(this.worldPosition, this.facing, this.tentType, end);
                    List<BlockPos> blocked = new ArrayList<>();
                    if (!canPlacePoleCell(basePos)) {
                        blocked.add(basePos);
                    }
                    if (!canPlacePoleCell(topPos)) {
                        blocked.add(topPos);
                    }
                    if (!blocked.isEmpty()) {
                        player.displayClientMessage(Component.translatable("message.pitchatent.pole_obstructed"), true);
                        this.level.playSound(null, blocked.get(0), SoundEvents.WOOD_HIT, SoundSource.BLOCKS, 0.55F, 0.6F);
                        for (BlockPos pos : blocked) {
                            spawnErrorParticle(pos);
                        }
                        return InteractionResult.FAIL;
                    }

                    int idx = end.getIndex();
                    this.poleHits[idx] = 0;
                    this.poleTargets[idx] = rollRequiredHits(basePos);
                    setPoleStage(end, PoleStage.LOOSE);
                    if (!player.getAbilities().instabuild) {
                        stack.shrink(1);
                    }
                    this.level.playSound(null, basePos, SoundEvents.WOOD_PLACE, SoundSource.BLOCKS, 0.9F, 0.85F);
                    spawnWoodParticles(basePos, 7);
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
            if (stack.getItem() instanceof CampingHammerItem hammer) {
                if (!this.level.isClientSide) {
                    damageHammer(stack, player, hand);
                    BlockPos basePos = TentGeometry.getPoleBasePos(this.worldPosition, this.facing, this.tentType, end);
                    int idx = end.getIndex();
                    int target = Math.max(1, this.poleTargets[idx]);
                    int nextHits = this.poleHits[idx] + 1;
                    boolean singleHitTriggered = rollSingleHitDrive(hammer, nextHits, target);
                    boolean driven = !Config.progressiveHammering || nextHits >= target || singleHitTriggered;

                    if (driven) {
                        this.poleHits[idx] = (byte) target;
                        setPoleStage(end, PoleStage.HAMMERED);
                        playHammerFeedback(basePos, true, true, singleHitTriggered, 1.0F);

                        int hammered = countHammeredPoles();
                        if (hammered == 2) {
                            this.stage = TentStage.ROPES;
                            this.level.playSound(null, this.worldPosition, SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.BLOCKS, 0.4F, 1.25F);
                            player.displayClientMessage(Component.translatable("message.pitchatent.frame_ready_for_ropes"), true);
                            syncToClient();
                        } else {
                            this.level.playSound(null, basePos, SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.BLOCKS, 0.24F, 1.0F);
                            player.displayClientMessage(
                                    Component.translatable("message.pitchatent.pole_hammered"),
                                    true
                            );
                        }
                    } else {
                        this.poleHits[idx] = (byte) nextHits;
                        setPoleStageInternal(end, PoleStage.LOOSE);
                        setChanged();
                        playHammerFeedback(basePos, true, false, false, (float) nextHits / (float) target);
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
            if (this.stage == TentStage.COMPLETE && !player.isShiftKeyDown() && stack.getItem() instanceof GroundsheetItem) {
                return handleGroundsheetApply(player, stack);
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
        Vec3 anchorWorld = TentGeometry.getAnchorWorldPos(this.worldPosition, this.facing, this.tentType, clickedNode);

        // Start a new rope link
        if (session == null) {
            if (!hasUntiedEdgeTouching(clickedNode)) {
                player.displayClientMessage(Component.translatable("message.pitchatent.rope_node_full"), true);
                return InteractionResult.CONSUME;
            }
            RopeSessionManager.startSession(player, this.level, this, clickedNode);
            this.level.playSound(null, anchorBlockPos, SoundEvents.LEASH_KNOT_PLACE, SoundSource.BLOCKS, 0.75F, 1.15F);
            if (this.level instanceof ServerLevel serverLevel) {
                serverLevel.sendParticles(ParticleTypes.CRIT, anchorWorld.x, anchorWorld.y, anchorWorld.z, 5, 0.08, 0.08, 0.08, 0.02);
            }
            player.displayClientMessage(
                    Component.translatable(
                            "message.pitchatent.rope_started_named",
                            Component.translatable(clickedNode.getTranslationKey())
                    ),
                    true
            );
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

        int tiedCount = countRopes();
        this.level.playSound(null, anchorBlockPos, SoundEvents.LEASH_KNOT_PLACE, SoundSource.BLOCKS, 0.9F, 0.9F + tiedCount * 0.04F);
        this.level.playSound(null, anchorBlockPos, SoundEvents.CROSSBOW_LOADING_END, SoundSource.BLOCKS, 0.35F, 1.35F);
        spawnRopeTrailParticles(edge);

        if (tiedCount >= TentRopeEdge.TOTAL_EDGES) {
            this.stage = TentStage.TARP_DRAPE;
            RopeSessionManager.clearSessionsForTent(this.level, this.worldPosition);
            this.activeRopeAnchors.clear();
            this.level.playSound(null, this.worldPosition, SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.BLOCKS, 0.45F, 1.25F);
            player.displayClientMessage(Component.translatable("message.pitchatent.ropes_complete_apply_tarp"), true);
        } else {
            player.displayClientMessage(
                    Component.translatable(
                            "message.pitchatent.rope_tied_named",
                            Component.translatable(edge.getTranslationKey()),
                            tiedCount,
                            TentRopeEdge.TOTAL_EDGES
                    ),
                    true
            );
        }

        syncToClient();
        return InteractionResult.CONSUME;
    }

    private void spawnRopeTrailParticles(TentRopeEdge edge) {
        if (!(this.level instanceof ServerLevel serverLevel)) {
            return;
        }
        Vec3 start = TentGeometry.getAnchorWorldPos(this.worldPosition, this.facing, this.tentType, edge.getStart());
        Vec3 end = TentGeometry.getAnchorWorldPos(this.worldPosition, this.facing, this.tentType, edge.getEnd());
        for (int i = 1; i <= 5; i++) {
            double t = i / 6.0;
            Vec3 p = start.lerp(end, t);
            serverLevel.sendParticles(ParticleTypes.CLOUD, p.x, p.y, p.z, 1, 0.03, 0.03, 0.03, 0.005);
        }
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

        // Collect all obstructed canvas cells (including fluids) so visual error particles show every blocker at once
        List<BlockPos> blockedCells = new ArrayList<>();
        for (TentCanvasPart part : TentCanvasPart.values()) {
            BlockPos partPos = TentGeometry.getCanvasPos(this.worldPosition, this.facing, this.tentType, part);
            BlockState existing = this.level.getBlockState(partPos);
            boolean isOwnCanvas = existing.getBlock() instanceof TentCanvasBlock canvasBlock
                    && canvasBlock.resolveCorePos(partPos, existing).equals(this.worldPosition);
            boolean hasFluid = !this.level.getFluidState(partPos).isEmpty();
            if (hasFluid || (!existing.canBeReplaced() && !isOwnCanvas)) {
                blockedCells.add(partPos);
            }
        }

        if (!blockedCells.isEmpty()) {
            player.displayClientMessage(Component.translatable("message.pitchatent.tarp_obstructed", blockedCells.size()), true);
            this.level.playSound(null, blockedCells.get(0), SoundEvents.WOOD_HIT, SoundSource.BLOCKS, 0.55F, 0.65F);
            for (BlockPos blocked : blockedCells) {
                spawnErrorParticle(blocked);
            }
            return InteractionResult.FAIL;
        }

        DyeColor appliedColor = CanvasTarpItem.getColor(stack);
        if (!player.getAbilities().instabuild) {
            stack.shrink(1);
        }

        this.hasTarp = true;
        this.tarpColor = appliedColor;
        this.frontDoorState = TentDoorState.OPEN;
        this.backDoorState = TentDoorState.CLOSED;
        this.stage = TentStage.TARP_TENSION;

        placeOrUpdateAllCanvas(false);
        for (TentCorner corner : TentCorner.values()) {
            setStakeStageInternal(corner, StakeStage.TARP_LOOSE);
            if (this.level instanceof ServerLevel serverLevel) {
                BlockPos cornerPos = TentGeometry.getCornerPos(this.worldPosition, this.facing, this.tentType, corner);
                serverLevel.sendParticles(
                        ParticleTypes.CLOUD,
                        cornerPos.getX() + 0.5,
                        cornerPos.getY() + 0.65,
                        cornerPos.getZ() + 0.5,
                        4,
                        0.15,
                        0.1,
                        0.15,
                        0.015
                );
            }
        }

        this.level.playSound(null, this.worldPosition, SoundEvents.WOOL_PLACE, SoundSource.BLOCKS, 1.0F, 0.85F);
        this.level.playSound(null, this.worldPosition, SoundEvents.ARMOR_EQUIP_LEATHER, SoundSource.BLOCKS, 0.9F, 0.9F);
        if (appliedColor != null && player instanceof ServerPlayer serverPlayer) {
            ModCriteriaTriggers.TENT_ACTION.trigger(serverPlayer, TentActionTrigger.Action.USE_DYED_FABRIC);
        }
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
        int tight = countTightenedCorners();
        BlockPos cornerPos = TentGeometry.getCornerPos(this.worldPosition, this.facing, this.tentType, corner);
        this.level.playSound(null, cornerPos, SoundEvents.WOOL_STEP, SoundSource.BLOCKS, 0.9F, 0.95F + tight * 0.07F);
        this.level.playSound(null, cornerPos, SoundEvents.LEASH_KNOT_PLACE, SoundSource.BLOCKS, 0.75F, 1.0F + tight * 0.06F);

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
            serverLevel.sendParticles(
                    ParticleTypes.HAPPY_VILLAGER,
                    cornerPos.getX() + 0.5,
                    cornerPos.getY() + 0.45,
                    cornerPos.getZ() + 0.5,
                    3,
                    0.12,
                    0.12,
                    0.12,
                    0.01
            );
        }

        if (tight >= 4) {
            this.stage = TentStage.COMPLETE;
            placeOrUpdateAllCanvas(true);
            this.level.playSound(null, this.worldPosition, SoundEvents.WOOL_PLACE, SoundSource.BLOCKS, 0.95F, 1.05F);
            this.level.playSound(null, this.worldPosition, SoundEvents.PLAYER_LEVELUP, SoundSource.BLOCKS, 0.35F, 1.25F);
            spawnCompletionParticles();
            if (player instanceof ServerPlayer serverPlayer) {
                ModCriteriaTriggers.TENT_ACTION.trigger(serverPlayer, TentActionTrigger.Action.PITCH_TENT);
                if (this.tarpColor != null) {
                    ModCriteriaTriggers.TENT_ACTION.trigger(serverPlayer, TentActionTrigger.Action.USE_DYED_FABRIC);
                }
            }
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

    private void spawnCompletionParticles() {
        if (!(this.level instanceof ServerLevel serverLevel)) {
            return;
        }
        for (TentCanvasPart part : new TentCanvasPart[]{
                TentCanvasPart.RIDGE_0, TentCanvasPart.RIDGE_1, TentCanvasPart.RIDGE_2, TentCanvasPart.RIDGE_3
        }) {
            BlockPos pos = TentGeometry.getCanvasPos(this.worldPosition, this.facing, this.tentType, part);
            serverLevel.sendParticles(
                    ParticleTypes.HAPPY_VILLAGER,
                    pos.getX() + 0.5,
                    pos.getY() + 0.5,
                    pos.getZ() + 0.5,
                    4,
                    0.25,
                    0.15,
                    0.25,
                    0.02
            );
        }
    }

    /**
     * Installs or swaps the optional interior Groundsheet (floor tarp) on a COMPLETE tent.
     * Same-color re-application is a silent no-op; Creative matches CanvasTarp behavior;
     * feedback is purely diegetic (fabric sound, no ActionBar or chat text).
     */
    public InteractionResult handleGroundsheetApply(Player player, ItemStack stack) {
        if (this.level == null || this.stage != TentStage.COMPLETE || !(stack.getItem() instanceof GroundsheetItem)) {
            return InteractionResult.PASS;
        }
        DyeColor newColor = GroundsheetItem.getColor(stack);
        if (this.groundsheet.isInstalled() && Objects.equals(this.groundsheet.getColor(), newColor)) {
            return InteractionResult.PASS;
        }
        if (this.level.isClientSide) {
            return InteractionResult.SUCCESS;
        }

        GroundsheetState.ApplyResult result = this.groundsheet.tryApply(newColor);
        if (!result.changed()) {
            return InteractionResult.PASS;
        }

        if (!player.getAbilities().instabuild) {
            stack.shrink(1);
            if (result.hadPrevious()) {
                ItemStack previous = GroundsheetItem.setColor(
                        new ItemStack(ModItems.GROUNDSHEET.get(), 1),
                        result.previousColor()
                );
                if (!player.getInventory().add(previous) && !previous.isEmpty()) {
                    player.drop(previous, false);
                }
            }
        }

        BlockPos interiorPos = TentGeometry.toWorldPos(this.worldPosition, this.facing, new Vec3i(0, 0, 1));
        this.level.playSound(null, interiorPos, SoundEvents.WOOL_PLACE, SoundSource.BLOCKS, 0.95F, 0.95F);
        if (player instanceof ServerPlayer serverPlayer) {
            ModCriteriaTriggers.TENT_ACTION.trigger(serverPlayer, TentActionTrigger.Action.LAY_GROUNDSHEET);
            if (newColor != null) {
                ModCriteriaTriggers.TENT_ACTION.trigger(serverPlayer, TentActionTrigger.Action.USE_DYED_FABRIC);
            }
        }
        syncToClient();
        return InteractionResult.CONSUME;
    }

    /**
     * Removes only the installed Groundsheet via Shift + Right-Click with an empty hand
     * on a pole or sidewall of a COMPLETE tent, returning the exact colored item cleanly.
     */
    public InteractionResult handleGroundsheetRemove(Player player) {
        if (this.level == null || this.stage != TentStage.COMPLETE || !this.groundsheet.isInstalled()) {
            return InteractionResult.PASS;
        }
        if (this.level.isClientSide) {
            return InteractionResult.SUCCESS;
        }

        GroundsheetState.RemoveResult result = this.groundsheet.remove();
        if (!result.removed()) {
            return InteractionResult.PASS;
        }

        if (!player.getAbilities().instabuild) {
            ItemStack returned = GroundsheetItem.setColor(
                    new ItemStack(ModItems.GROUNDSHEET.get(), 1),
                    result.previousColor()
            );
            if (!player.getInventory().add(returned) && !returned.isEmpty()) {
                player.drop(returned, false);
            }
        }

        BlockPos interiorPos = TentGeometry.toWorldPos(this.worldPosition, this.facing, new Vec3i(0, 0, 1));
        this.level.playSound(null, interiorPos, SoundEvents.WOOL_BREAK, SoundSource.BLOCKS, 0.85F, 0.95F);
        syncToClient();
        return InteractionResult.CONSUME;
    }

    public InteractionResult handleDoorInteract(boolean isFront, Player player) {
        if (this.level == null || this.stage != TentStage.COMPLETE) {
            return InteractionResult.PASS;
        }
        if (this.level.isClientSide) {
            return InteractionResult.SUCCESS;
        }

        TentDoorState nextState;
        if (isFront) {
            this.frontDoorState = this.frontDoorState.next();
            nextState = this.frontDoorState;
            updateDoorPair(TentCanvasPart.FRONT_L, TentCanvasPart.FRONT_R, nextState);
        } else {
            this.backDoorState = this.backDoorState.next();
            nextState = this.backDoorState;
            updateDoorPair(TentCanvasPart.BACK_L, TentCanvasPart.BACK_R, nextState);
        }

        float pitch = switch (nextState) {
            case OPEN -> 1.15F;
            case PARTIAL -> 1.0F;
            case CLOSED -> 0.85F;
        };
        BlockPos soundPos = TentGeometry.getPoleBasePos(
                this.worldPosition, this.facing, this.tentType, isFront ? TentPoleEnd.FRONT : TentPoleEnd.BACK
        );
        this.level.playSound(null, soundPos, SoundEvents.WOOL_PLACE, SoundSource.BLOCKS, 0.8F, pitch);
        this.level.playSound(null, soundPos, SoundEvents.ARMOR_EQUIP_LEATHER, SoundSource.BLOCKS, 0.65F, pitch);

        String sideKey = isFront ? "message.pitchatent.door_front" : "message.pitchatent.door_back";
        player.displayClientMessage(
                Component.translatable(
                        "message.pitchatent.door_toggled",
                        Component.translatable(sideKey),
                        Component.translatable(nextState.getTranslationKey())
                ),
                true
        );

        syncToClient();
        return InteractionResult.CONSUME;
    }

    private void updateDoorPair(TentCanvasPart left, TentCanvasPart right, TentDoorState doorState) {
        if (this.level == null) {
            return;
        }
        boolean tensioned = this.stage == TentStage.COMPLETE;
        for (TentCanvasPart part : new TentCanvasPart[]{left, right}) {
            BlockPos pos = TentGeometry.getCanvasPos(this.worldPosition, this.facing, this.tentType, part);
            BlockState state = ModBlocks.TENT_CANVAS.get().defaultBlockState()
                    .setValue(TentCanvasBlock.FACING, this.facing)
                    .setValue(TentCanvasBlock.PART, part)
                    .setValue(TentCanvasBlock.TENSIONED, tensioned)
                    .setValue(TentCanvasBlock.DOOR_STATE, doorState);
            this.level.setBlock(pos, state, Block.UPDATE_ALL);
        }
    }

    private void placeOrUpdateAllCanvas(boolean tensioned) {
        if (this.level == null) {
            return;
        }
        for (TentCanvasPart part : TentCanvasPart.values()) {
            BlockPos pos = TentGeometry.getCanvasPos(this.worldPosition, this.facing, this.tentType, part);
            TentDoorState doorState = part.isFrontDoor() ? this.frontDoorState : this.backDoorState;
            BlockState canvasState = ModBlocks.TENT_CANVAS.get().defaultBlockState()
                    .setValue(TentCanvasBlock.FACING, this.facing)
                    .setValue(TentCanvasBlock.PART, part)
                    .setValue(TentCanvasBlock.TENSIONED, tensioned)
                    .setValue(TentCanvasBlock.DOOR_STATE, doorState);
            this.level.setBlock(pos, canvasState, Block.UPDATE_ALL);
        }
    }

    private void advanceToPolesStage(Player player) {
        if (this.level == null) {
            return;
        }
        List<BlockPos> blocked = findBlockedPoleCells();
        if (!blocked.isEmpty()) {
            player.displayClientMessage(
                    Component.translatable("message.pitchatent.poles_obstructed", blocked.size()),
                    true
            );
            this.level.playSound(null, blocked.get(0), SoundEvents.WOOD_HIT, SoundSource.BLOCKS, 0.55F, 0.6F);
            for (BlockPos pos : blocked) {
                spawnErrorParticle(pos);
            }
            return;
        }

        this.stage = TentStage.POLES;
        setPoleStage(TentPoleEnd.FRONT, PoleStage.MARKER);
        setPoleStage(TentPoleEnd.BACK, PoleStage.MARKER);
        this.level.playSound(null, this.worldPosition, SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.BLOCKS, 0.4F, 1.15F);

        if (this.level instanceof ServerLevel serverLevel) {
            for (TentPoleEnd end : TentPoleEnd.values()) {
                BlockPos basePos = TentGeometry.getPoleBasePos(this.worldPosition, this.facing, this.tentType, end);
                serverLevel.sendParticles(
                        ParticleTypes.END_ROD,
                        basePos.getX() + 0.5,
                        basePos.getY() + 1.0,
                        basePos.getZ() + 0.5,
                        6,
                        0.12,
                        0.55,
                        0.12,
                        0.015
                );
            }
        }

        player.displayClientMessage(Component.translatable("message.pitchatent.stakes_complete_place_poles"), true);
        syncToClient();
    }

    private void setStakeStage(TentCorner corner, StakeStage newStage) {
        setStakeStageInternal(corner, newStage);
        syncToClient();
    }

    private void setStakeStageInternal(TentCorner corner, StakeStage newStage) {
        int idx = corner.getIndex();
        this.stakes[idx] = newStage;
        if (this.level != null) {
            int driveLevel = newStage == StakeStage.LOOSE
                    ? computeDriveLevel(this.stakeHits[idx], this.stakeTargets[idx])
                    : 0;
            BlockPos cornerPos = TentGeometry.getCornerPos(this.worldPosition, this.facing, this.tentType, corner);
            BlockState stakeState = ModBlocks.TENT_STAKE.get().defaultBlockState()
                    .setValue(TentStakeBlock.FACING, this.facing)
                    .setValue(TentStakeBlock.CORNER, corner)
                    .setValue(TentStakeBlock.STAGE, newStage)
                    .setValue(TentStakeBlock.DRIVE_LEVEL, driveLevel);
            this.level.setBlock(cornerPos, stakeState, Block.UPDATE_ALL);
        }
    }

    private void setPoleStage(TentPoleEnd end, PoleStage newStage) {
        setPoleStageInternal(end, newStage);
        syncToClient();
    }

    private void setPoleStageInternal(TentPoleEnd end, PoleStage newStage) {
        int idx = end.getIndex();
        this.poles[idx] = newStage;
        if (this.level != null) {
            int driveLevel = newStage == PoleStage.LOOSE
                    ? computeDriveLevel(this.poleHits[idx], this.poleTargets[idx])
                    : 0;
            if (end == TentPoleEnd.FRONT) {
                BlockState coreState = ModBlocks.TENT_CORE.get().defaultBlockState()
                        .setValue(TentCoreBlock.FACING, this.facing)
                        .setValue(TentCoreBlock.POLE_STAGE, newStage);
                this.level.setBlock(this.worldPosition, coreState, Block.UPDATE_ALL);

                BlockPos topPos = TentGeometry.getPoleSlotPos(this.worldPosition, this.facing, this.tentType, TentPoleSlot.FRONT_TOP);
                if (newStage == PoleStage.EMPTY) {
                    BlockState existingTop = this.level.getBlockState(topPos);
                    if (existingTop.getBlock() instanceof TentPoleBlock partBlock
                            && partBlock.resolveCorePos(topPos, existingTop).equals(this.worldPosition)) {
                        this.level.setBlock(topPos, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
                    }
                } else if (canPlacePoleCell(topPos)) {
                    BlockState topState = ModBlocks.TENT_POLE.get().defaultBlockState()
                            .setValue(TentPoleBlock.FACING, this.facing)
                            .setValue(TentPoleBlock.SLOT, TentPoleSlot.FRONT_TOP)
                            .setValue(TentPoleBlock.STAGE, newStage)
                            .setValue(TentPoleBlock.DRIVE_LEVEL, driveLevel);
                    this.level.setBlock(topPos, topState, Block.UPDATE_ALL);
                }
            } else {
                BlockPos basePos = TentGeometry.getPoleSlotPos(this.worldPosition, this.facing, this.tentType, TentPoleSlot.BACK_BASE);
                BlockPos topPos = TentGeometry.getPoleSlotPos(this.worldPosition, this.facing, this.tentType, TentPoleSlot.BACK_TOP);
                if (newStage == PoleStage.EMPTY) {
                    BlockState existingBase = this.level.getBlockState(basePos);
                    if (existingBase.getBlock() instanceof TentPoleBlock partBlock
                            && partBlock.resolveCorePos(basePos, existingBase).equals(this.worldPosition)) {
                        this.level.setBlock(basePos, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
                    }
                    BlockState existingTop = this.level.getBlockState(topPos);
                    if (existingTop.getBlock() instanceof TentPoleBlock partBlock
                            && partBlock.resolveCorePos(topPos, existingTop).equals(this.worldPosition)) {
                        this.level.setBlock(topPos, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
                    }
                } else {
                    if (canPlacePoleCell(basePos)) {
                        BlockState baseState = ModBlocks.TENT_POLE.get().defaultBlockState()
                                .setValue(TentPoleBlock.FACING, this.facing)
                                .setValue(TentPoleBlock.SLOT, TentPoleSlot.BACK_BASE)
                                .setValue(TentPoleBlock.STAGE, newStage)
                                .setValue(TentPoleBlock.DRIVE_LEVEL, driveLevel);
                        this.level.setBlock(basePos, baseState, Block.UPDATE_ALL);
                    }
                    if (canPlacePoleCell(topPos)) {
                        BlockState topState = ModBlocks.TENT_POLE.get().defaultBlockState()
                                .setValue(TentPoleBlock.FACING, this.facing)
                                .setValue(TentPoleBlock.SLOT, TentPoleSlot.BACK_TOP)
                                .setValue(TentPoleBlock.STAGE, newStage)
                                .setValue(TentPoleBlock.DRIVE_LEVEL, driveLevel);
                        this.level.setBlock(topPos, topState, Block.UPDATE_ALL);
                    }
                }
            }
        }
    }

    private boolean rollSingleHitDrive(CampingHammerItem hammer, int nextHits, int target) {
        if (this.level == null) {
            return false;
        }
        return HammeringRules.rollSingleHitDrive(
                Config.progressiveHammering,
                hammer.getSingleHitChance(),
                nextHits,
                target,
                this.level.random::nextDouble
        );
    }

    private byte rollRequiredHits(BlockPos pos) {
        if (this.level == null) {
            return 2;
        }
        BlockState ground = this.level.getBlockState(pos.below());
        int minHits;
        int maxHits;
        if (ground.is(BlockTags.MINEABLE_WITH_SHOVEL)) {
            minHits = Config.softGroundMinHits;
            maxHits = Config.softGroundMaxHits;
        } else if (ground.is(BlockTags.MINEABLE_WITH_PICKAXE)) {
            minHits = Config.hardGroundMinHits;
            maxHits = Config.hardGroundMaxHits;
        } else {
            minHits = Config.defaultGroundMinHits;
            maxHits = Config.defaultGroundMaxHits;
        }
        return (byte) HammeringRules.resolveEffectiveTargetHits(
                Config.progressiveHammering,
                minHits,
                maxHits,
                this.level.random::nextInt
        );
    }

    private static int computeDriveLevel(int hits, int target) {
        if (hits <= 0 || target <= 1) {
            return 0;
        }
        return Math.min(3, Math.max(1, Math.round((hits * 4.0F) / (float) target)));
    }

    private List<BlockPos> findBlockedPoleCells() {
        List<BlockPos> blocked = new ArrayList<>();
        for (TentPoleSlot slot : TentPoleSlot.values()) {
            BlockPos slotPos = TentGeometry.getPoleSlotPos(this.worldPosition, this.facing, this.tentType, slot);
            if (!canPlacePoleCell(slotPos)) {
                blocked.add(slotPos);
            }
        }
        return blocked;
    }

    private boolean canPlacePoleCell(BlockPos pos) {
        if (this.level == null) {
            return false;
        }
        if (!this.level.getFluidState(pos).isEmpty()) {
            return false;
        }
        BlockState existing = this.level.getBlockState(pos);
        if (existing.getBlock() instanceof ITentPartBlock partBlock
                && partBlock.resolveCorePos(pos, existing).equals(this.worldPosition)) {
            return existing.getBlock() instanceof TentPoleBlock || existing.getBlock() instanceof TentCoreBlock;
        }
        return existing.canBeReplaced();
    }

    private void damageHammer(ItemStack hammer, Player player, InteractionHand hand) {
        if (HammeringRules.shouldConsumeDurability(Config.consumeHammerDurability, player.getAbilities().instabuild)) {
            hammer.hurtAndBreak(1, player, p -> p.broadcastBreakEvent(hand));
        }
    }

    private void playHammerFeedback(BlockPos pos, boolean heavyPole, boolean driven, boolean singleHit, float progress) {
        if (this.level == null) {
            return;
        }
        BlockState ground = this.level.getBlockState(pos.below());
        if (ground.isAir()) {
            ground = Blocks.DIRT.defaultBlockState();
        }
        float basePitch = heavyPole ? 0.68F : 0.84F;
        float pitch = basePitch + progress * 0.24F + this.level.random.nextFloat() * 0.08F;
        this.level.playSound(null, pos, SoundEvents.WOOD_HIT, SoundSource.BLOCKS, driven ? 0.95F : 0.78F, pitch);
        var soundType = ground.getSoundType(this.level, pos.below(), null);
        this.level.playSound(
                null,
                pos,
                driven ? soundType.getPlaceSound() : soundType.getHitSound(),
                SoundSource.BLOCKS,
                driven ? 0.8F : 0.65F,
                0.85F + progress * 0.2F
        );

        if (this.level instanceof ServerLevel serverLevel) {
            int groundParticles = driven ? (heavyPole ? 16 : 12) : (heavyPole ? 8 : 6);
            serverLevel.sendParticles(
                    new BlockParticleOption(ParticleTypes.BLOCK, ground),
                    pos.getX() + 0.5,
                    pos.getY() + 0.14,
                    pos.getZ() + 0.5,
                    groundParticles,
                    0.18,
                    0.12,
                    0.18,
                    driven ? 0.08 : 0.05
            );
            spawnWoodParticles(pos, driven ? (heavyPole ? 8 : 5) : 3);
            if (singleHit) {
                serverLevel.sendParticles(
                        ParticleTypes.CRIT,
                        pos.getX() + 0.5,
                        pos.getY() + (heavyPole ? 1.0 : 0.5),
                        pos.getZ() + 0.5,
                        7,
                        0.16,
                        0.16,
                        0.16,
                        0.06
                );
            }
        }
    }

    private void spawnWoodParticles(BlockPos pos, int count) {
        if (this.level instanceof ServerLevel serverLevel) {
            serverLevel.sendParticles(
                    new BlockParticleOption(ParticleTypes.BLOCK, Blocks.OAK_PLANKS.defaultBlockState()),
                    pos.getX() + 0.5,
                    pos.getY() + 0.45,
                    pos.getZ() + 0.5,
                    count,
                    0.14,
                    0.16,
                    0.14,
                    0.05
            );
        }
    }

    private void spawnErrorParticle(BlockPos pos) {
        if (this.level instanceof ServerLevel serverLevel) {
            serverLevel.sendParticles(
                    ERROR_PARTICLE,
                    pos.getX() + 0.5,
                    pos.getY() + 0.55,
                    pos.getZ() + 0.5,
                    8,
                    0.25,
                    0.25,
                    0.25,
                    0.01
            );
        }
    }

    /**
     * Unified Shift + Right-Click disassembly entrypoint respecting Config.disassemblyMode:
     * - INSTANT: packs the entire tent cleanly in one click (v1.0/v1.1 default).
     * - REVERSE: executes one physical step in reverse order without losing or duplicating items.
     */
    public InteractionResult handleDisassembleInteract(
            BlockState clickedState,
            Player player,
            InteractionHand hand,
            ItemStack stack
    ) {
        if (this.level == null) {
            return InteractionResult.PASS;
        }
        if (Config.disassemblyMode == ReverseDisassemblyRules.DisassemblyMode.INSTANT) {
            if (!this.level.isClientSide) {
                disassemble(player);
            }
            return InteractionResult.sidedSuccess(this.level.isClientSide);
        }
        if (this.level.isClientSide) {
            return InteractionResult.SUCCESS;
        }
        return executeReverseDisassembleStep(clickedState, player, hand, stack);
    }

    private InteractionResult executeReverseDisassembleStep(
            BlockState clickedState,
            Player player,
            InteractionHand hand,
            ItemStack stack
    ) {
        if (this.isDisassembling || this.level == null) {
            return InteractionResult.PASS;
        }

        ReverseDisassemblyRules.TargetKind targetKind;
        int targetIndex;
        Block block = clickedState.getBlock();
        if (block instanceof TentStakeBlock) {
            targetKind = ReverseDisassemblyRules.TargetKind.CORNER;
            targetIndex = clickedState.getValue(TentStakeBlock.CORNER).getIndex();
        } else if (block instanceof TentCoreBlock) {
            targetKind = ReverseDisassemblyRules.TargetKind.POLE;
            targetIndex = TentPoleEnd.FRONT.getIndex();
        } else if (block instanceof TentPoleBlock) {
            targetKind = ReverseDisassemblyRules.TargetKind.POLE;
            targetIndex = clickedState.getValue(TentPoleBlock.SLOT).getEnd().getIndex();
        } else {
            targetKind = ReverseDisassemblyRules.TargetKind.CANVAS;
            targetIndex = -1;
        }

        BlockPos lanternPos = findHangingRidgeLanternPos();
        ReverseDisassemblyRules.TentSnapshot snapshot = buildReverseSnapshot(lanternPos != null);
        ReverseDisassemblyRules.ReverseStep step = ReverseDisassemblyRules.resolveStep(snapshot, targetKind, targetIndex);

        switch (step.action()) {
            case REMOVE_GROUNDSHEET -> {
                return handleGroundsheetRemove(player);
            }
            case REMOVE_LANTERN -> {
                if (lanternPos != null) {
                    BlockState lanternState = this.level.getBlockState(lanternPos);
                    ItemStack lanternStack = new ItemStack(lanternState.getBlock().asItem());
                    this.level.setBlock(lanternPos, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
                    giveOrDropItem(player, lanternStack);
                    this.level.playSound(null, lanternPos, SoundEvents.LANTERN_BREAK, SoundSource.BLOCKS, 0.85F, 1.0F);
                }
                return InteractionResult.CONSUME;
            }
            case UNTENSION_CORNER -> {
                TentCorner corner = TentCorner.values()[step.targetIndex()];
                boolean wasComplete = this.stage == TentStage.COMPLETE;
                setStakeStageInternal(corner, StakeStage.TARP_LOOSE);
                this.stage = TentStage.TARP_TENSION;
                if (wasComplete) {
                    RestingSessionManager.onTentInvalidated(this.level, this.worldPosition);
                    placeOrUpdateAllCanvas(false);
                }
                BlockPos cornerPos = TentGeometry.getCornerPos(this.worldPosition, this.facing, this.tentType, corner);
                this.level.playSound(null, cornerPos, SoundEvents.LEASH_KNOT_BREAK, SoundSource.BLOCKS, 0.75F, 0.95F);
                this.level.playSound(null, cornerPos, SoundEvents.WOOL_STEP, SoundSource.BLOCKS, 0.8F, 0.9F);
                syncToClient();
                return InteractionResult.CONSUME;
            }
            case REMOVE_TARP -> {
                ItemStack tarpToReturn = CanvasTarpItem.setColor(new ItemStack(ModItems.CANVAS_TARP.get(), 1), this.tarpColor);
                this.hasTarp = false;
                this.tarpColor = null;
                this.frontDoorState = TentDoorState.OPEN;
                this.backDoorState = TentDoorState.CLOSED;
                this.stage = ReverseDisassemblyRules.resolveStageForSnapshot(buildReverseSnapshot(false));

                removeOwnedCanvasBlocksSafely();
                for (TentCorner corner : TentCorner.values()) {
                    setStakeStageInternal(corner, StakeStage.HAMMERED);
                }

                giveOrDropItem(player, tarpToReturn);
                this.level.playSound(null, this.worldPosition, SoundEvents.WOOL_BREAK, SoundSource.BLOCKS, 0.95F, 0.9F);
                this.level.playSound(null, this.worldPosition, SoundEvents.ARMOR_EQUIP_LEATHER, SoundSource.BLOCKS, 0.8F, 0.85F);
                syncToClient();
                return InteractionResult.CONSUME;
            }
            case UNTIE_ROPE -> {
                TentRopeEdge edge = step.ropeEdge();
                if (edge == null) {
                    return InteractionResult.PASS;
                }
                RopeSessionManager.clearSessionsForTent(this.level, this.worldPosition);
                this.activeRopeAnchors.clear();
                this.ropesMask &= (byte) ~edge.getBitMask();
                this.stage = ReverseDisassemblyRules.resolveStageForSnapshot(buildReverseSnapshot(false));

                ItemStack poppedRope = !this.ropeItems.isEmpty()
                        ? this.ropeItems.remove(this.ropeItems.size() - 1)
                        : ItemStack.EMPTY;
                if (!poppedRope.isEmpty()) {
                    giveOrDropItem(player, poppedRope);
                }

                Vec3 startPos = TentGeometry.getAnchorWorldPos(this.worldPosition, this.facing, this.tentType, edge.getStart());
                Vec3 endPos = TentGeometry.getAnchorWorldPos(this.worldPosition, this.facing, this.tentType, edge.getEnd());
                Vec3 mid = startPos.lerp(endPos, 0.5);
                BlockPos soundPos = BlockPos.containing(mid.x, mid.y, mid.z);
                this.level.playSound(null, soundPos, SoundEvents.LEASH_KNOT_BREAK, SoundSource.BLOCKS, 0.8F, 1.0F);
                if (this.level instanceof ServerLevel serverLevel) {
                    serverLevel.sendParticles(ParticleTypes.CLOUD, mid.x, mid.y, mid.z, 4, 0.08, 0.08, 0.08, 0.01);
                }

                syncToClient();
                return InteractionResult.CONSUME;
            }
            case PULL_POLE -> {
                TentPoleEnd end = TentPoleEnd.values()[step.targetIndex()];
                if (step.consumesHammerDurability() && stack.getItem() instanceof CampingHammerItem) {
                    damageHammer(stack, player, hand);
                }
                int idx = end.getIndex();
                RopeSessionManager.clearSessionsForTent(this.level, this.worldPosition);
                this.activeRopeAnchors.clear();
                this.poleHits[idx] = 0;
                this.poleTargets[idx] = 0;
                this.poles[idx] = PoleStage.MARKER;
                this.stage = ReverseDisassemblyRules.resolveStageForSnapshot(buildReverseSnapshot(false));
                BlockPos basePos = TentGeometry.getPoleBasePos(this.worldPosition, this.facing, this.tentType, end);

                try {
                    this.isDisassembling = true;
                    if (countPlacedPoles() == 0) {
                        setPoleStageInternal(TentPoleEnd.FRONT, PoleStage.EMPTY);
                        setPoleStageInternal(TentPoleEnd.BACK, PoleStage.EMPTY);
                    } else {
                        setPoleStageInternal(end, PoleStage.MARKER);
                    }
                } finally {
                    this.isDisassembling = false;
                }

                giveOrDropItem(player, new ItemStack(ModItems.TENT_POLE.get(), 1));
                playPullPartFeedback(basePos, true);
                if (!cleanupIfFullyEmpty()) {
                    syncToClient();
                }
                return InteractionResult.CONSUME;
            }
            case PULL_STAKE -> {
                TentCorner corner = TentCorner.values()[step.targetIndex()];
                if (step.consumesHammerDurability() && stack.getItem() instanceof CampingHammerItem) {
                    damageHammer(stack, player, hand);
                }
                int idx = corner.getIndex();
                this.stakes[idx] = StakeStage.MARKER;
                this.stakeHits[idx] = 0;
                this.stakeTargets[idx] = 0;
                this.stage = ReverseDisassemblyRules.resolveStageForSnapshot(buildReverseSnapshot(false));

                BlockPos cornerPos = TentGeometry.getCornerPos(this.worldPosition, this.facing, this.tentType, corner);
                boolean hasRemainingStakes = countPlacedStakes() > 0;
                if (hasRemainingStakes) {
                    try {
                        this.isDisassembling = true;
                        setStakeStageInternal(corner, StakeStage.MARKER);
                    } finally {
                        this.isDisassembling = false;
                    }
                }

                giveOrDropItem(player, new ItemStack(ModItems.TENT_STAKE.get(), 1));
                playPullPartFeedback(cornerPos, false);
                if (!cleanupIfFullyEmpty()) {
                    if (!hasRemainingStakes) {
                        try {
                            this.isDisassembling = true;
                            setStakeStageInternal(corner, StakeStage.MARKER);
                        } finally {
                            this.isDisassembling = false;
                        }
                    }
                    syncToClient();
                }
                return InteractionResult.CONSUME;
            }
            case BLOCKED -> {
                notifyReverseBlocked(player, snapshot, step.blockReason());
                return InteractionResult.CONSUME;
            }
        }
        return InteractionResult.PASS;
    }

    private ReverseDisassemblyRules.TentSnapshot buildReverseSnapshot(boolean hasLantern) {
        int tightCornersMask = 0;
        int physicalStakesMask = 0;
        int hammeredStakesMask = 0;
        for (TentCorner corner : TentCorner.values()) {
            int bit = 1 << corner.getIndex();
            StakeStage s = this.stakes[corner.getIndex()];
            if (s == StakeStage.TARP_TIGHT) {
                tightCornersMask |= bit;
            }
            if (s.hasPhysicalStake()) {
                physicalStakesMask |= bit;
            }
            if (s.isHammeredOrBeyond()) {
                hammeredStakesMask |= bit;
            }
        }

        int physicalPolesMask = 0;
        int hammeredPolesMask = 0;
        for (TentPoleEnd end : TentPoleEnd.values()) {
            int bit = 1 << end.getIndex();
            PoleStage p = this.poles[end.getIndex()];
            if (p.hasPhysicalPole()) {
                physicalPolesMask |= bit;
            }
            if (p == PoleStage.HAMMERED) {
                hammeredPolesMask |= bit;
            }
        }

        return new ReverseDisassemblyRules.TentSnapshot(
                this.groundsheet.isInstalled(),
                hasLantern,
                this.hasTarp,
                tightCornersMask,
                this.ropesMask,
                physicalPolesMask,
                hammeredPolesMask,
                physicalStakesMask,
                hammeredStakesMask
        );
    }

    @Nullable
    private BlockPos findHangingRidgeLanternPos() {
        if (this.level == null) {
            return null;
        }
        for (int dz = 0; dz <= 3; dz++) {
            BlockPos belowRidge = TentGeometry.toWorldPos(this.worldPosition, this.facing, new Vec3i(0, 1, dz));
            BlockState state = this.level.getBlockState(belowRidge);
            if (state.getBlock() instanceof LanternBlock
                    && state.hasProperty(LanternBlock.HANGING)
                    && state.getValue(LanternBlock.HANGING)) {
                return belowRidge;
            }
        }
        return null;
    }

    private void removeOwnedCanvasBlocksSafely() {
        if (this.level == null) {
            return;
        }
        try {
            this.isDisassembling = true;
            for (TentCanvasPart part : TentCanvasPart.values()) {
                BlockPos pos = TentGeometry.getCanvasPos(this.worldPosition, this.facing, this.tentType, part);
                BlockState state = this.level.getBlockState(pos);
                if (state.getBlock() instanceof TentCanvasBlock partBlock
                        && partBlock.resolveCorePos(pos, state).equals(this.worldPosition)) {
                    this.level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
                }
            }
        } finally {
            this.isDisassembling = false;
        }
    }

    private boolean cleanupIfFullyEmpty() {
        if (this.level == null) {
            return false;
        }
        if (countPlacedStakes() == 0
                && countPlacedPoles() == 0
                && (this.ropesMask & 0xFF) == 0
                && !this.hasTarp
                && !this.groundsheet.isInstalled()) {
            this.isDisassembling = true;
            RopeSessionManager.clearSessionsForTent(this.level, this.worldPosition);
            this.activeRopeAnchors.clear();
            removeAllTentBlocks();
            return true;
        }
        return false;
    }

    private void giveOrDropItem(Player player, ItemStack item) {
        if (item.isEmpty() || player.getAbilities().instabuild) {
            return;
        }
        ItemStack copy = item.copy();
        if (!player.getInventory().add(copy) && !copy.isEmpty()) {
            player.drop(copy, false);
        }
    }

    private void playPullPartFeedback(BlockPos pos, boolean heavyPole) {
        if (this.level == null) {
            return;
        }
        this.level.playSound(null, pos, SoundEvents.WOOD_BREAK, SoundSource.BLOCKS, 0.85F, heavyPole ? 0.82F : 1.0F);
        BlockState ground = this.level.getBlockState(pos.below());
        if (ground.isAir()) {
            ground = Blocks.DIRT.defaultBlockState();
        }
        if (this.level instanceof ServerLevel serverLevel) {
            serverLevel.sendParticles(
                    new BlockParticleOption(ParticleTypes.BLOCK, ground),
                    pos.getX() + 0.5,
                    pos.getY() + 0.16,
                    pos.getZ() + 0.5,
                    heavyPole ? 10 : 7,
                    0.16,
                    0.12,
                    0.16,
                    0.06
            );
            spawnWoodParticles(pos, 4);
        }
    }

    private void notifyReverseBlocked(
            Player player,
            ReverseDisassemblyRules.TentSnapshot snapshot,
            ReverseDisassemblyRules.BlockReason reason
    ) {
        if (this.level != null) {
            this.level.playSound(null, player.blockPosition(), SoundEvents.WOOD_HIT, SoundSource.BLOCKS, 0.45F, 0.7F);
        }
        Component message = switch (reason) {
            case UNTENSION_CORNERS_FIRST -> Component.translatable(
                    "message.pitchatent.reverse_untension_corners",
                    snapshot.countTightCorners()
            );
            case UNTIE_ROPES_FIRST -> Component.translatable(
                    "message.pitchatent.reverse_untie_ropes",
                    snapshot.countRopes()
            );
            case REMOVE_POLES_FIRST -> Component.translatable(
                    "message.pitchatent.reverse_remove_poles",
                    snapshot.countPhysicalPoles()
            );
            case NO_PHYSICAL_PART, NONE -> Component.translatable("message.pitchatent.reverse_click_placed_part");
        };
        player.displayClientMessage(message, true);
    }

    /**
     * Clean Shift + Right-Click disassembly returning invested items directly to the player's
     * inventory, safely dropping any overflow at the player's feet without losing or duplicating items.
     */
    public void disassemble(Player player) {
        if (this.isDisassembling || this.level == null || this.level.isClientSide) {
            return;
        }
        this.isDisassembling = true;
        RestingSessionManager.onTentInvalidated(this.level, this.worldPosition);
        RopeSessionManager.clearSessionsForTent(this.level, this.worldPosition);
        this.activeRopeAnchors.clear();

        int stakeCount = countPlacedStakes();
        int poleCount = countPlacedPoles();
        int ropeCount = this.ropeItems.size();
        int tarpCount = this.hasTarp ? 1 : 0;
        boolean hadGroundsheet = this.groundsheet.isInstalled();
        List<ItemStack> itemsToReturn = collectAndClearInvestedItems();

        removeAllTentBlocks();

        if (!player.getAbilities().instabuild) {
            for (ItemStack item : itemsToReturn) {
                ItemStack remaining = item.copy();
                if (!player.getInventory().add(remaining) && !remaining.isEmpty()) {
                    player.drop(remaining, false);
                }
            }
        }

        BlockPos soundPos = player.blockPosition();
        this.level.playSound(null, soundPos, SoundEvents.WOOD_BREAK, SoundSource.BLOCKS, 0.85F, 0.9F);
        if (ropeCount > 0) {
            this.level.playSound(null, soundPos, SoundEvents.LEASH_KNOT_BREAK, SoundSource.BLOCKS, 0.65F, 1.0F);
        }
        if (tarpCount > 0) {
            this.level.playSound(null, soundPos, SoundEvents.WOOL_BREAK, SoundSource.BLOCKS, 0.85F, 0.9F);
        }
        if (this.level instanceof ServerLevel serverLevel) {
            serverLevel.sendParticles(
                    ParticleTypes.CLOUD,
                    this.worldPosition.getX() + 0.5,
                    this.worldPosition.getY() + 0.8,
                    this.worldPosition.getZ() + 0.5,
                    10,
                    0.8,
                    0.4,
                    0.8,
                    0.02
            );
        }

        player.displayClientMessage(
                Component.translatable(
                        hadGroundsheet
                                ? "message.pitchatent.tent_disassembled_with_groundsheet"
                                : "message.pitchatent.tent_disassembled_full",
                        stakeCount, poleCount, ropeCount, tarpCount
                ),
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
        RestingSessionManager.onTentInvalidated(this.level, this.worldPosition);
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

        for (ItemStack rope : consolidateStacks(this.ropeItems)) {
            if (!rope.isEmpty()) {
                drops.add(rope);
            }
        }

        if (this.hasTarp) {
            drops.add(CanvasTarpItem.setColor(new ItemStack(ModItems.CANVAS_TARP.get(), 1), this.tarpColor));
        }

        GroundsheetState.RemoveResult removedGroundsheet = this.groundsheet.remove();
        if (removedGroundsheet.removed()) {
            drops.add(GroundsheetItem.setColor(
                    new ItemStack(ModItems.GROUNDSHEET.get(), 1),
                    removedGroundsheet.previousColor()
            ));
        }

        // Clear immediately before block removal so re-entry can never duplicate drops
        Arrays.fill(this.stakes, StakeStage.MARKER);
        Arrays.fill(this.stakeHits, (byte) 0);
        Arrays.fill(this.stakeTargets, (byte) 0);
        Arrays.fill(this.poles, PoleStage.EMPTY);
        Arrays.fill(this.poleHits, (byte) 0);
        Arrays.fill(this.poleTargets, (byte) 0);
        this.ropesMask = 0;
        this.ropeItems.clear();
        this.hasTarp = false;
        this.tarpColor = null;
        this.frontDoorState = TentDoorState.OPEN;
        this.backDoorState = TentDoorState.CLOSED;

        return drops;
    }

    private static List<ItemStack> consolidateStacks(List<ItemStack> stacks) {
        List<ItemStack> merged = new ArrayList<>();
        for (ItemStack raw : stacks) {
            if (raw.isEmpty()) {
                continue;
            }
            ItemStack copy = raw.copy();
            for (ItemStack existing : merged) {
                if (ItemStack.isSameItemSameTags(existing, copy) && existing.getCount() < existing.getMaxStackSize()) {
                    int space = existing.getMaxStackSize() - existing.getCount();
                    int transfer = Math.min(space, copy.getCount());
                    existing.grow(transfer);
                    copy.shrink(transfer);
                    if (copy.isEmpty()) {
                        break;
                    }
                }
            }
            if (!copy.isEmpty()) {
                merged.add(copy);
            }
        }
        return merged;
    }

    private void removeAllTentBlocks() {
        if (this.level == null) {
            return;
        }

        // Removing ridge/canvas blocks with UPDATE_ALL notifies any hanging lantern below
        // so it drops cleanly into the world via vanilla neighbor updates without being deleted.
        for (TentCanvasPart part : TentCanvasPart.values()) {
            BlockPos pos = TentGeometry.getCanvasPos(this.worldPosition, this.facing, this.tentType, part);
            BlockState state = this.level.getBlockState(pos);
            if (state.getBlock() instanceof TentCanvasBlock partBlock
                    && partBlock.resolveCorePos(pos, state).equals(this.worldPosition)) {
                this.level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
            }
        }

        for (TentCorner corner : TentCorner.values()) {
            BlockPos pos = TentGeometry.getCornerPos(this.worldPosition, this.facing, this.tentType, corner);
            BlockState state = this.level.getBlockState(pos);
            if (state.getBlock() instanceof TentStakeBlock partBlock
                    && partBlock.resolveCorePos(pos, state).equals(this.worldPosition)) {
                this.level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
            }
        }

        for (TentPoleSlot slot : TentPoleSlot.values()) {
            BlockPos pos = TentGeometry.getPoleSlotPos(this.worldPosition, this.facing, this.tentType, slot);
            BlockState state = this.level.getBlockState(pos);
            if (state.getBlock() instanceof TentPoleBlock partBlock
                    && partBlock.resolveCorePos(pos, state).equals(this.worldPosition)) {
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
        // Covers the full rotated 5x4x3 tent footprint plus 1-block frustum margin on all sides.
        return TentGeometry.getRenderBoundingBox(this.worldPosition, this.facing, this.tentType).inflate(1.0);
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
        tag.putByteArray(TAG_STAKE_HITS, Arrays.copyOf(this.stakeHits, this.stakeHits.length));
        tag.putByteArray(TAG_STAKE_TARGETS, Arrays.copyOf(this.stakeTargets, this.stakeTargets.length));

        byte[] poleBytes = new byte[this.poles.length];
        for (int i = 0; i < this.poles.length; i++) {
            poleBytes[i] = (byte) this.poles[i].getId();
        }
        tag.putByteArray(TAG_POLES, poleBytes);
        tag.putByteArray(TAG_POLE_HITS, Arrays.copyOf(this.poleHits, this.poleHits.length));
        tag.putByteArray(TAG_POLE_TARGETS, Arrays.copyOf(this.poleTargets, this.poleTargets.length));

        tag.putByte(TAG_ROPES_MASK, this.ropesMask);

        ListTag ropeList = new ListTag();
        for (ItemStack rope : this.ropeItems) {
            if (!rope.isEmpty()) {
                ropeList.add(rope.save(new CompoundTag()));
            }
        }
        tag.put(TAG_ROPE_ITEMS, ropeList);
        tag.putBoolean(TAG_HAS_TARP, this.hasTarp);
        if (this.tarpColor != null) {
            tag.putString(TAG_TARP_COLOR, this.tarpColor.getName());
        }
        this.groundsheet.save(tag);
        tag.putString(TAG_FRONT_DOOR, this.frontDoorState.getSerializedName());
        tag.putString(TAG_BACK_DOOR, this.backDoorState.getSerializedName());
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

        if (tag.contains(TAG_STAKE_HITS, Tag.TAG_BYTE_ARRAY)) {
            byte[] loaded = tag.getByteArray(TAG_STAKE_HITS);
            Arrays.fill(this.stakeHits, (byte) 0);
            System.arraycopy(loaded, 0, this.stakeHits, 0, Math.min(this.stakeHits.length, loaded.length));
        }
        if (tag.contains(TAG_STAKE_TARGETS, Tag.TAG_BYTE_ARRAY)) {
            byte[] loaded = tag.getByteArray(TAG_STAKE_TARGETS);
            Arrays.fill(this.stakeTargets, (byte) 0);
            System.arraycopy(loaded, 0, this.stakeTargets, 0, Math.min(this.stakeTargets.length, loaded.length));
        }

        byte[] poleBytes = tag.getByteArray(TAG_POLES);
        Arrays.fill(this.poles, PoleStage.EMPTY);
        for (int i = 0; i < Math.min(this.poles.length, poleBytes.length); i++) {
            this.poles[i] = PoleStage.byId(poleBytes[i]);
        }

        if (tag.contains(TAG_POLE_HITS, Tag.TAG_BYTE_ARRAY)) {
            byte[] loaded = tag.getByteArray(TAG_POLE_HITS);
            Arrays.fill(this.poleHits, (byte) 0);
            System.arraycopy(loaded, 0, this.poleHits, 0, Math.min(this.poleHits.length, loaded.length));
        }
        if (tag.contains(TAG_POLE_TARGETS, Tag.TAG_BYTE_ARRAY)) {
            byte[] loaded = tag.getByteArray(TAG_POLE_TARGETS);
            Arrays.fill(this.poleTargets, (byte) 0);
            System.arraycopy(loaded, 0, this.poleTargets, 0, Math.min(this.poleTargets.length, loaded.length));
        }

        this.ropesMask = tag.getByte(TAG_ROPES_MASK);

        if (tag.contains(TAG_ROPE_ITEMS, Tag.TAG_LIST)) {
            this.ropeItems.clear();
            ListTag ropeList = tag.getList(TAG_ROPE_ITEMS, Tag.TAG_COMPOUND);
            for (int i = 0; i < ropeList.size(); i++) {
                ItemStack stack = ItemStack.of(ropeList.getCompound(i));
                if (!stack.isEmpty()) {
                    this.ropeItems.add(stack);
                }
            }
        }

        this.hasTarp = tag.getBoolean(TAG_HAS_TARP);
        this.tarpColor = tag.contains(TAG_TARP_COLOR, Tag.TAG_STRING)
                ? DyeColor.byName(tag.getString(TAG_TARP_COLOR), null)
                : null;
        this.groundsheet.load(tag);
        this.frontDoorState = tag.contains(TAG_FRONT_DOOR, Tag.TAG_STRING)
                ? TentDoorState.fromSerializedName(tag.getString(TAG_FRONT_DOOR), TentDoorState.OPEN)
                : TentDoorState.OPEN;
        this.backDoorState = tag.contains(TAG_BACK_DOOR, Tag.TAG_STRING)
                ? TentDoorState.fromSerializedName(tag.getString(TAG_BACK_DOOR), TentDoorState.CLOSED)
                : TentDoorState.CLOSED;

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
        tag.remove(TAG_ROPE_ITEMS);
        tag.remove(TAG_STAKE_HITS);
        tag.remove(TAG_STAKE_TARGETS);
        tag.remove(TAG_POLE_HITS);
        tag.remove(TAG_POLE_TARGETS);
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
