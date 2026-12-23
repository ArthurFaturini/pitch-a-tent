package com.pitchatent.tent;

import net.minecraft.nbt.CompoundTag;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class GroundsheetStateTest {

    @Test
    void defaultsToUninstalledAndHandlesLegacyNbtWithoutTags() {
        GroundsheetState state = new GroundsheetState();
        assertFalse(state.isInstalled());
        assertNull(state.getColorName());

        // Simulate loading an existing v1.0 tent NBT without groundsheet keys
        CompoundTag legacyTag = new CompoundTag();
        legacyTag.putString("Stage", "complete");
        state.load(legacyTag);

        assertFalse(state.isInstalled());
        assertNull(state.getColorName());
    }

    @Test
    void nbtPersistenceAndSyncRoundTripPreservesPresenceAndAll16Colors() {
        // Natural olive (installed with null color)
        GroundsheetState olive = new GroundsheetState();
        olive.tryApplyColorName(null);

        CompoundTag oliveTag = new CompoundTag();
        olive.save(oliveTag);
        assertTrue(oliveTag.getBoolean(GroundsheetState.TAG_HAS_GROUNDSHEET));
        assertFalse(oliveTag.contains(GroundsheetState.TAG_GROUNDSHEET_COLOR));

        GroundsheetState syncedOlive = new GroundsheetState();
        syncedOlive.load(oliveTag);
        assertTrue(syncedOlive.isInstalled());
        assertNull(syncedOlive.getColorName());

        // All 16 Minecraft dye colors
        assertEquals(16, GroundsheetState.VALID_COLOR_NAMES.size());
        for (String color : GroundsheetState.VALID_COLOR_NAMES) {
            GroundsheetState source = new GroundsheetState();
            source.tryApplyColorName(color);

            CompoundTag syncTag = new CompoundTag();
            source.save(syncTag);

            GroundsheetState clientCopy = new GroundsheetState();
            clientCopy.load(syncTag);

            assertTrue(clientCopy.isInstalled(), "Expected installed for " + color);
            assertEquals(color, clientCopy.getColorName(), "Color mismatch after NBT round-trip");
        }
    }

    @Test
    void corruptedColorNameFallsBackSafelyToNaturalOlive() {
        CompoundTag corrupted = new CompoundTag();
        corrupted.putBoolean(GroundsheetState.TAG_HAS_GROUNDSHEET, true);
        corrupted.putString(GroundsheetState.TAG_GROUNDSHEET_COLOR, "not_a_real_color");

        GroundsheetState state = new GroundsheetState();
        state.load(corrupted);

        assertTrue(state.isInstalled());
        assertNull(state.getColorName());
    }

    @Test
    void applySameColorIsNoOpAndDifferentColorSwapsReturningPrevious() {
        GroundsheetState state = new GroundsheetState();

        // Install natural olive
        GroundsheetState.ApplyResult first = state.tryApplyColorName(null);
        assertTrue(first.changed());
        assertFalse(first.hadPrevious());
        assertNull(first.previousColorName());

        // Re-applying natural olive must be a no-op
        GroundsheetState.ApplyResult sameOlive = state.tryApplyColorName(null);
        assertFalse(sameOlive.changed());

        // Swap natural olive -> red
        GroundsheetState.ApplyResult swapToRed = state.tryApplyColorName("red");
        assertTrue(swapToRed.changed());
        assertTrue(swapToRed.hadPrevious());
        assertNull(swapToRed.previousColorName());
        assertEquals("red", state.getColorName());

        // Re-applying red must be a no-op
        GroundsheetState.ApplyResult sameRed = state.tryApplyColorName("red");
        assertFalse(sameRed.changed());
        assertEquals("red", state.getColorName());

        // Swap red -> blue
        GroundsheetState.ApplyResult swapToBlue = state.tryApplyColorName("blue");
        assertTrue(swapToBlue.changed());
        assertTrue(swapToBlue.hadPrevious());
        assertEquals("red", swapToBlue.previousColorName());
        assertEquals("blue", state.getColorName());
    }

    @Test
    void removePreservesExactColorAndPreventsDoubleDropOnDisassembly() {
        GroundsheetState state = new GroundsheetState();
        state.tryApplyColorName("cyan");

        GroundsheetState.RemoveResult firstRemove = state.remove();
        assertTrue(firstRemove.removed());
        assertEquals("cyan", firstRemove.previousColorName());
        assertFalse(state.isInstalled());
        assertNull(state.getColorName());

        // Subsequent remove (e.g. re-entrant disassembly) must not return a duplicate item
        GroundsheetState.RemoveResult secondRemove = state.remove();
        assertFalse(secondRemove.removed());
        assertNull(secondRemove.previousColorName());

        // Persisting after removal clears both keys cleanly
        CompoundTag tag = new CompoundTag();
        state.save(tag);
        assertFalse(tag.getBoolean(GroundsheetState.TAG_HAS_GROUNDSHEET));
        assertFalse(tag.contains(GroundsheetState.TAG_GROUNDSHEET_COLOR));
    }

    @Test
    void cauldronWashRemovesValidColorTagAndIgnoresNaturalOlive() {
        // Null tag -> no-op
        assertFalse(GroundsheetState.washColorTag(null));

        // Empty tag (natural olive) -> no-op
        CompoundTag emptyTag = new CompoundTag();
        assertFalse(GroundsheetState.washColorTag(emptyTag));

        // Invalid color tag -> no-op
        CompoundTag invalidTag = new CompoundTag();
        invalidTag.putString(GroundsheetState.TAG_ITEM_COLOR, "invalid_dye");
        assertFalse(GroundsheetState.washColorTag(invalidTag));

        // Dyed tag -> washed back to natural olive
        CompoundTag dyedTag = new CompoundTag();
        dyedTag.putString(GroundsheetState.TAG_ITEM_COLOR, "purple");
        assertTrue(GroundsheetState.washColorTag(dyedTag));
        assertFalse(dyedTag.contains(GroundsheetState.TAG_ITEM_COLOR));

        // Second wash attempt -> no-op (does not waste cauldron water)
        assertFalse(GroundsheetState.washColorTag(dyedTag));
    }

    @Test
    void sneakActionNeverDisassemblesWithEmptyHandAndRequiresHammer() {
        // Hammer always disassembles regardless of stage, part, or groundsheet presence
        assertEquals(GroundsheetState.SneakAction.DISASSEMBLE_TENT,
                GroundsheetState.resolveSneakAction(true, false, true, true, true));
        assertEquals(GroundsheetState.SneakAction.DISASSEMBLE_TENT,
                GroundsheetState.resolveSneakAction(true, false, true, false, false));
        assertEquals(GroundsheetState.SneakAction.DISASSEMBLE_TENT,
                GroundsheetState.resolveSneakAction(true, false, false, false, true));

        // Empty hand on COMPLETE tent pole/sidewall WITH groundsheet removes ONLY the groundsheet
        assertEquals(GroundsheetState.SneakAction.REMOVE_GROUNDSHEET,
                GroundsheetState.resolveSneakAction(false, true, true, true, true));

        // Empty hand WITHOUT groundsheet is strictly a no-op (must never disassemble the tent!)
        assertEquals(GroundsheetState.SneakAction.NONE,
                GroundsheetState.resolveSneakAction(false, true, true, false, true));
        assertEquals(GroundsheetState.SneakAction.NONE,
                GroundsheetState.resolveSneakAction(false, true, false, false, true));

        // Empty hand on non-removal parts (stakes, doors, roof, ridge) is a no-op even with groundsheet
        assertEquals(GroundsheetState.SneakAction.NONE,
                GroundsheetState.resolveSneakAction(false, true, true, true, false));

        // Non-hammer item in hand while sneaking is also a no-op
        assertEquals(GroundsheetState.SneakAction.NONE,
                GroundsheetState.resolveSneakAction(false, false, true, true, true));
    }

    @Test
    void sneakActionWhenHammerNotRequiredPrioritizesGroundsheetAndRequiresEmptyHand() {
        // Non-hammer item in MAIN_HAND (bed, chest, lantern, etc.) MUST NEVER disassemble even when hammer is not required
        assertEquals(GroundsheetState.SneakAction.NONE,
                GroundsheetState.resolveSneakAction(false, false, true, false, true, false));
        assertEquals(GroundsheetState.SneakAction.NONE,
                GroundsheetState.resolveSneakAction(false, false, true, true, true, false));
        assertEquals(GroundsheetState.SneakAction.NONE,
                GroundsheetState.resolveSneakAction(false, false, true, false, false, false));

        // Empty hand on COMPLETE tent WITH groundsheet prioritizes REMOVE_GROUNDSHEET on ANY part (pole, wall, roof, door, stake)
        assertEquals(GroundsheetState.SneakAction.REMOVE_GROUNDSHEET,
                GroundsheetState.resolveSneakAction(false, true, true, true, true, false));
        assertEquals(GroundsheetState.SneakAction.REMOVE_GROUNDSHEET,
                GroundsheetState.resolveSneakAction(false, true, true, true, false, false));

        // Once no groundsheet is installed (or on incomplete tents), empty hand disassembles on any part
        assertEquals(GroundsheetState.SneakAction.DISASSEMBLE_TENT,
                GroundsheetState.resolveSneakAction(false, true, true, false, true, false));
        assertEquals(GroundsheetState.SneakAction.DISASSEMBLE_TENT,
                GroundsheetState.resolveSneakAction(false, true, true, false, false, false));
        assertEquals(GroundsheetState.SneakAction.DISASSEMBLE_TENT,
                GroundsheetState.resolveSneakAction(false, true, false, false, true, false));

        // Hammer still disassembles immediately regardless of groundsheet
        assertEquals(GroundsheetState.SneakAction.DISASSEMBLE_TENT,
                GroundsheetState.resolveSneakAction(true, false, true, true, true, false));
        assertEquals(GroundsheetState.SneakAction.DISASSEMBLE_TENT,
                GroundsheetState.resolveSneakAction(true, false, true, true, false, false));
    }
}
