package com.pitchatent.blockentity;

import com.pitchatent.block.TentCoreBlock;
import com.pitchatent.block.TentPoleBlock;
import com.pitchatent.block.TentStakeBlock;
import com.pitchatent.item.CampingHammerItem;
import com.pitchatent.item.TentPoleItem;
import com.pitchatent.item.TentStakeItem;
import com.pitchatent.registry.ModBlockEntities;
import com.pitchatent.registry.ModBlocks;
import com.pitchatent.registry.ModItems;
import com.pitchatent.tent.PoleStage;
import com.pitchatent.tent.StakeStage;
import com.pitchatent.tent.TentCorner;
import com.pitchatent.tent.TentGeometry;
import com.pitchatent.tent.TentPoleEnd;
import com.pitchatent.tent.TentPoleSlot;
import com.pitchatent.tent.TentStage;
import com.pitchatent.tent.TentType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.BlockParticleOption;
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

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * Single source of truth for a pitched (or in-progress) tent structure.
 * Lives at local (0, 0, 0) (front pole base) and coordinates all stakes, poles,
 * ropes (Phase 1B), canvas (Phase 1B), NBT persistence, and safe disassembly.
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

    private TentType tentType = TentType.EXPEDITION_A_FRAME;
    private Direction facing = Direction.NORTH;
    private TentStage stage = TentStage.STAKES;
    private final StakeStage[] stakes = new StakeStage[4];
    private final PoleStage[] poles = new PoleStage[2];
    private byte ropesMask = 0;
    private final List<ItemStack> ropeItems = new ArrayList<>();
    private boolean hasTarp = false;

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

    public boolean hasTarp() {
        return this.hasTarp;
    }

    public boolean isDisassembling() {
        return this.isDisassembling;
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

        return InteractionResult.PASS;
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
        this.stakes[corner.getIndex()] = newStage;
        if (this.level != null) {
            BlockPos cornerPos = TentGeometry.getCornerPos(this.worldPosition, this.facing, this.tentType, corner);
            BlockState stakeState = ModBlocks.TENT_STAKE.get().defaultBlockState()
                    .setValue(TentStakeBlock.FACING, this.facing)
                    .setValue(TentStakeBlock.CORNER, corner)
                    .setValue(TentStakeBlock.STAGE, newStage);
            this.level.setBlock(cornerPos, stakeState, Block.UPDATE_ALL);
        }
        syncToClient();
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
     * (or dropping at their feet if inventory is full). In Creative, avoids flooding inventory
     * while still confirming exact dismantled counts in the ActionBar.
     */
    public void disassemble(Player player) {
        if (this.isDisassembling || this.level == null || this.level.isClientSide) {
            return;
        }
        this.isDisassembling = true;

        int stakeCount = countPlacedStakes();
        int poleCount = countPlacedPoles();
        List<ItemStack> itemsToReturn = collectAndClearInvestedItems();

        removeAllTentBlocks();

        if (!player.getAbilities().instabuild) {
            for (ItemStack item : itemsToReturn) {
                player.getInventory().placeItemBackInInventory(item);
            }
        }

        this.level.playSound(null, player.blockPosition(), SoundEvents.WOOD_BREAK, SoundSource.BLOCKS, 0.85F, 0.9F);
        player.displayClientMessage(
                Component.translatable("message.pitchatent.tent_disassembled", stakeCount, poleCount),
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
    }

    @Override
    public CompoundTag getUpdateTag() {
        return saveWithoutMetadata();
    }

    @Nullable
    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }
}
