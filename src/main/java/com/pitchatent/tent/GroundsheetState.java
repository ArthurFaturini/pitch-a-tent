package com.pitchatent.tent;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.item.DyeColor;
import org.jetbrains.annotations.Nullable;

import java.util.Objects;
import java.util.Set;

/**
 * Encapsulates the optional interior Groundsheet (floor tarp) state stored on TentCoreBlockEntity:
 * installation status, DyeColor, NBT persistence/sync, apply/swap edge cases, cauldron washing,
 * and idempotent removal for safe disassembly.
 *
 * Internally tracks validated Minecraft dye color names so state persistence and edge-case logic
 * remain 100% unit-testable without Minecraft registry bootstrap.
 */
public final class GroundsheetState {
    public static final String TAG_HAS_GROUNDSHEET = "HasGroundsheet";
    public static final String TAG_GROUNDSHEET_COLOR = "GroundsheetColor";
    public static final String TAG_ITEM_COLOR = "TarpColor";

    public static final Set<String> VALID_COLOR_NAMES = Set.of(
            "white", "orange", "magenta", "light_blue",
            "yellow", "lime", "pink", "gray",
            "light_gray", "cyan", "purple", "blue",
            "brown", "green", "red", "black"
    );

    private boolean installed;
    @Nullable
    private String colorName;

    public record ApplyResult(boolean changed, boolean hadPrevious, @Nullable String previousColorName) {
        @Nullable
        public DyeColor previousColor() {
            return parseDyeColor(this.previousColorName);
        }
    }

    public record RemoveResult(boolean removed, @Nullable String previousColorName) {
        @Nullable
        public DyeColor previousColor() {
            return parseDyeColor(this.previousColorName);
        }
    }

    /**
     * Strict interaction policy for Shift + Right-Click on any tent part:
     * - Disassembling the tent requires a CampingHammerItem (never an empty hand).
     * - Removing only the Groundsheet uses Shift + Right-Click with an empty hand on a pole/sidewall
     *   of a COMPLETE tent that currently has a Groundsheet installed; otherwise it is a no-op.
     */
    public enum SneakAction {
        DISASSEMBLE_TENT,
        REMOVE_GROUNDSHEET,
        NONE
    }

    public static SneakAction resolveSneakAction(
            boolean holdingHammer,
            boolean emptyHand,
            boolean tentComplete,
            boolean groundsheetInstalled,
            boolean supportsGroundsheetRemoval
    ) {
        if (holdingHammer) {
            return SneakAction.DISASSEMBLE_TENT;
        }
        if (emptyHand && tentComplete && groundsheetInstalled && supportsGroundsheetRemoval) {
            return SneakAction.REMOVE_GROUNDSHEET;
        }
        return SneakAction.NONE;
    }

    public boolean isInstalled() {
        return this.installed;
    }

    @Nullable
    public String getColorName() {
        return this.colorName;
    }

    @Nullable
    public DyeColor getColor() {
        return parseDyeColor(this.colorName);
    }

    /**
     * Installs or replaces the groundsheet with {@code newColor}.
     * If a groundsheet of the exact same color is already installed, does nothing and returns {@code changed = false}.
     */
    public ApplyResult tryApply(@Nullable DyeColor newColor) {
        return tryApplyColorName(newColor != null ? newColor.getName() : null);
    }

    public ApplyResult tryApplyColorName(@Nullable String newColorName) {
        String normalized = normalizeColorName(newColorName);
        if (this.installed && Objects.equals(this.colorName, normalized)) {
            return new ApplyResult(false, true, this.colorName);
        }
        boolean hadPrev = this.installed;
        String prevColor = this.colorName;
        this.installed = true;
        this.colorName = normalized;
        return new ApplyResult(true, hadPrev, prevColor);
    }

    /**
     * Removes and clears the groundsheet state, returning its previous color if one was installed.
     * Idempotent: calling again when not installed returns {@code removed = false}.
     */
    public RemoveResult remove() {
        if (!this.installed) {
            return new RemoveResult(false, null);
        }
        String prevColor = this.colorName;
        this.installed = false;
        this.colorName = null;
        return new RemoveResult(true, prevColor);
    }

    public void clear() {
        this.installed = false;
        this.colorName = null;
    }

    public void save(CompoundTag tag) {
        tag.putBoolean(TAG_HAS_GROUNDSHEET, this.installed);
        if (this.installed && this.colorName != null) {
            tag.putString(TAG_GROUNDSHEET_COLOR, this.colorName);
        } else {
            tag.remove(TAG_GROUNDSHEET_COLOR);
        }
    }

    public void load(CompoundTag tag) {
        this.installed = tag.getBoolean(TAG_HAS_GROUNDSHEET);
        if (this.installed && tag.contains(TAG_GROUNDSHEET_COLOR, Tag.TAG_STRING)) {
            this.colorName = normalizeColorName(tag.getString(TAG_GROUNDSHEET_COLOR));
        } else {
            this.colorName = null;
        }
    }

    /**
     * Removes the dye color NBT tag from a fabric item tag during cauldron water washing.
     *
     * @return {@code true} if a valid dye color tag was present and removed, {@code false} if already natural olive.
     */
    public static boolean washColorTag(@Nullable CompoundTag itemTag) {
        if (itemTag == null || !itemTag.contains(TAG_ITEM_COLOR, Tag.TAG_STRING)) {
            return false;
        }
        String existing = normalizeColorName(itemTag.getString(TAG_ITEM_COLOR));
        if (existing == null) {
            return false;
        }
        itemTag.remove(TAG_ITEM_COLOR);
        return true;
    }

    @Nullable
    public static String normalizeColorName(@Nullable String raw) {
        if (raw == null) {
            return null;
        }
        return VALID_COLOR_NAMES.contains(raw) ? raw : null;
    }

    @Nullable
    private static DyeColor parseDyeColor(@Nullable String colorName) {
        return colorName == null ? null : DyeColor.byName(colorName, null);
    }
}
