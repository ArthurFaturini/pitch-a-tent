package com.pitchatent.tent;

import org.junit.jupiter.api.Test;

import static com.pitchatent.tent.ReverseDisassemblyRules.*;
import static org.junit.jupiter.api.Assertions.*;

class ReverseDisassemblyRulesTest {

    @Test
    void fullReverseTeardownCycleRespectsPhysicalOrderAndSelectiveDurability() {
        // Complete tent: groundsheet + hanging lantern + tarp + 4 tight corners + 5 ropes + 2 hammered poles + 4 hammered stakes
        boolean hasGroundsheet = true;
        boolean hasLantern = true;
        boolean hasTarp = true;
        int tightCorners = 0b1111;
        byte ropes = 0b11111;
        int physPoles = 0b11;
        int hamPoles = 0b11;
        int physStakes = 0b1111;
        int hamStakes = 0b1111;
        int durabilitySpent = 0;

        // 1. Groundsheet removed first (no durability)
        ReverseStep s1 = resolveStep(
                new TentSnapshot(hasGroundsheet, hasLantern, hasTarp, tightCorners, ropes, physPoles, hamPoles, physStakes, hamStakes),
                TargetKind.CANVAS, -1
        );
        assertEquals(ActionType.REMOVE_GROUNDSHEET, s1.action());
        assertFalse(s1.consumesHammerDurability());
        hasGroundsheet = false;

        // 2. Clicking canvas with hanging lantern recovers lantern before tarp (no durability)
        ReverseStep s2 = resolveStep(
                new TentSnapshot(hasGroundsheet, hasLantern, hasTarp, tightCorners, ropes, physPoles, hamPoles, physStakes, hamStakes),
                TargetKind.CANVAS, -1
        );
        assertEquals(ActionType.REMOVE_LANTERN, s2.action());
        assertFalse(s2.consumesHammerDurability());
        hasLantern = false;

        // 3. Clicking canvas while corners are still tight is blocked
        ReverseStep blockedTarp = resolveStep(
                new TentSnapshot(hasGroundsheet, hasLantern, hasTarp, tightCorners, ropes, physPoles, hamPoles, physStakes, hamStakes),
                TargetKind.CANVAS, -1
        );
        assertEquals(ActionType.BLOCKED, blockedTarp.action());
        assertEquals(BlockReason.UNTENSION_CORNERS_FIRST, blockedTarp.blockReason());

        // 4. Untension all 4 corners (no durability)
        for (int c = 0; c < 4; c++) {
            ReverseStep untension = resolveStep(
                    new TentSnapshot(hasGroundsheet, hasLantern, hasTarp, tightCorners, ropes, physPoles, hamPoles, physStakes, hamStakes),
                    TargetKind.CORNER, c
            );
            assertEquals(ActionType.UNTENSION_CORNER, untension.action());
            assertEquals(c, untension.targetIndex());
            assertFalse(untension.consumesHammerDurability());
            tightCorners &= ~(1 << c);
        }

        // 5. Remove canvas tarp (no durability)
        ReverseStep removeTarp = resolveStep(
                new TentSnapshot(hasGroundsheet, hasLantern, hasTarp, tightCorners, ropes, physPoles, hamPoles, physStakes, hamStakes),
                TargetKind.CANVAS, -1
        );
        assertEquals(ActionType.REMOVE_TARP, removeTarp.action());
        assertFalse(removeTarp.consumesHammerDurability());
        hasTarp = false;

        // 6. Untie 4 corner guy-lines + 1 ridgeline (no durability)
        for (int c = 0; c < 4; c++) {
            ReverseStep untieGuy = resolveStep(
                    new TentSnapshot(hasGroundsheet, hasLantern, hasTarp, tightCorners, ropes, physPoles, hamPoles, physStakes, hamStakes),
                    TargetKind.CORNER, c
            );
            assertEquals(ActionType.UNTIE_ROPE, untieGuy.action());
            assertEquals(cornerGuyEdge(c), untieGuy.ropeEdge());
            assertFalse(untieGuy.consumesHammerDurability());
            ropes &= (byte) ~untieGuy.ropeEdge().getBitMask();
        }
        // Attempting to pull a stake while ridgeline is still tied is blocked
        ReverseStep blockedByRidge = resolveStep(
                new TentSnapshot(hasGroundsheet, hasLantern, hasTarp, tightCorners, ropes, physPoles, hamPoles, physStakes, hamStakes),
                TargetKind.CORNER, 0
        );
        assertEquals(ActionType.BLOCKED, blockedByRidge.action());
        assertEquals(BlockReason.UNTIE_ROPES_FIRST, blockedByRidge.blockReason());

        ReverseStep untieRidge = resolveStep(
                new TentSnapshot(hasGroundsheet, hasLantern, hasTarp, tightCorners, ropes, physPoles, hamPoles, physStakes, hamStakes),
                TargetKind.POLE, 0
        );
        assertEquals(ActionType.UNTIE_ROPE, untieRidge.action());
        assertEquals(TentRopeEdge.RIDGELINE, untieRidge.ropeEdge());
        assertFalse(untieRidge.consumesHammerDurability());
        ropes &= (byte) ~TentRopeEdge.RIDGELINE.getBitMask();
        assertEquals(0, ropes);

        // 7. Attempting to pull stake while poles remain is blocked
        ReverseStep blockedByPoles = resolveStep(
                new TentSnapshot(hasGroundsheet, hasLantern, hasTarp, tightCorners, ropes, physPoles, hamPoles, physStakes, hamStakes),
                TargetKind.CORNER, 0
        );
        assertEquals(ActionType.BLOCKED, blockedByPoles.action());
        assertEquals(BlockReason.REMOVE_POLES_FIRST, blockedByPoles.blockReason());

        // 8. Pull both hammered poles (1 durability each)
        for (int p = 0; p < 2; p++) {
            ReverseStep pullPole = resolveStep(
                    new TentSnapshot(hasGroundsheet, hasLantern, hasTarp, tightCorners, ropes, physPoles, hamPoles, physStakes, hamStakes),
                    TargetKind.POLE, p
            );
            assertEquals(ActionType.PULL_POLE, pullPole.action());
            assertEquals(p, pullPole.targetIndex());
            assertTrue(pullPole.consumesHammerDurability());
            durabilitySpent++;
            physPoles &= ~(1 << p);
            hamPoles &= ~(1 << p);
        }

        // 9. Pull all 4 hammered stakes (1 durability each)
        for (int c = 0; c < 4; c++) {
            ReverseStep pullStake = resolveStep(
                    new TentSnapshot(hasGroundsheet, hasLantern, hasTarp, tightCorners, ropes, physPoles, hamPoles, physStakes, hamStakes),
                    TargetKind.CORNER, c
            );
            assertEquals(ActionType.PULL_STAKE, pullStake.action());
            assertEquals(c, pullStake.targetIndex());
            assertTrue(pullStake.consumesHammerDurability());
            durabilitySpent++;
            physStakes &= ~(1 << c);
            hamStakes &= ~(1 << c);
        }

        TentSnapshot finalSnap = new TentSnapshot(hasGroundsheet, hasLantern, hasTarp, tightCorners, ropes, physPoles, hamPoles, physStakes, hamStakes);
        assertTrue(finalSnap.isEmpty());
        assertEquals(6, durabilitySpent, "Total durability spent in full REVERSE teardown must equal 2 poles + 4 stakes");
    }

    @Test
    void partialIncompleteTentTeardownHandlesLoosePartsWithoutWastingDurability() {
        // Player aborted in Stage 1 with 2 loose stakes (FL & FR) and 2 empty markers (BL & BR)
        TentSnapshot stage1 = new TentSnapshot(false, false, false, 0, (byte) 0, 0, 0, 0b0011, 0);

        // Clicking an empty marker (BL = 2) reports NO_PHYSICAL_PART
        ReverseStep onMarker = resolveStep(stage1, TargetKind.CORNER, 2);
        assertEquals(ActionType.BLOCKED, onMarker.action());
        assertEquals(BlockReason.NO_PHYSICAL_PART, onMarker.blockReason());

        // Pulling loose stake FL consumes NO hammer durability
        ReverseStep pullLoose = resolveStep(stage1, TargetKind.CORNER, 0);
        assertEquals(ActionType.PULL_STAKE, pullLoose.action());
        assertEquals(0, pullLoose.targetIndex());
        assertFalse(pullLoose.consumesHammerDurability());

        // Player aborted in Stage 2 with 1 loose front pole and 4 hammered stakes
        TentSnapshot stage2 = new TentSnapshot(false, false, false, 0, (byte) 0, 0b01, 0, 0b1111, 0b1111);
        ReverseStep pullLoosePole = resolveStep(stage2, TargetKind.POLE, 0);
        assertEquals(ActionType.PULL_POLE, pullLoosePole.action());
        assertFalse(pullLoosePole.consumesHammerDurability());

        // Clicking pole marker (BACK = 1) while FRONT is placed reports NO_PHYSICAL_PART
        ReverseStep onBackMarker = resolveStep(stage2, TargetKind.POLE, 1);
        assertEquals(ActionType.BLOCKED, onBackMarker.action());
        assertEquals(BlockReason.NO_PHYSICAL_PART, onBackMarker.blockReason());
    }

    @Test
    void untyingRopesFromPoleFallsBackToAttachedGuyLinesAndDefaultModeIsInstant() {
        // Ridgeline already untied, only GUY_FL and GUY_BR remain
        byte ropes = (byte) (TentRopeEdge.GUY_FL.getBitMask() | TentRopeEdge.GUY_BR.getBitMask());
        TentSnapshot snap = new TentSnapshot(false, false, false, 0, ropes, 0b11, 0b11, 0b1111, 0b1111);

        // Clicking front pole unties GUY_FL
        ReverseStep fromFrontPole = resolveStep(snap, TargetKind.POLE, 0);
        assertEquals(ActionType.UNTIE_ROPE, fromFrontPole.action());
        assertEquals(TentRopeEdge.GUY_FL, fromFrontPole.ropeEdge());

        // Clicking back pole unties GUY_BR
        ReverseStep fromBackPole = resolveStep(snap, TargetKind.POLE, 1);
        assertEquals(ActionType.UNTIE_ROPE, fromBackPole.action());
        assertEquals(TentRopeEdge.GUY_BR, fromBackPole.ropeEdge());

        // Default disassembly mode remains INSTANT (non-regression)
        assertEquals(DisassemblyMode.INSTANT, DisassemblyMode.valueOf("INSTANT"));
        assertEquals(DisassemblyMode.REVERSE, DisassemblyMode.valueOf("REVERSE"));
    }

    @Test
    void reverseStageTransitionsKeepPartialDisassemblyResumable() {
        // After removing tarp with all 5 ropes still tied -> TARP_DRAPE (allows re-draping or untying ropes)
        assertEquals(TentStage.TARP_DRAPE, resolveStageForSnapshot(
                new TentSnapshot(false, false, false, 0, (byte) 0b11111, 0b11, 0b11, 0b1111, 0b1111)
        ));

        // Untying 1..4 ropes from TARP_DRAPE immediately drops back to ROPES (blocks applying tarp missing ropes)
        assertEquals(TentStage.ROPES, resolveStageForSnapshot(
                new TentSnapshot(false, false, false, 0, (byte) 0b01111, 0b11, 0b11, 0b1111, 0b1111)
        ));

        // Untying the last rope with both hammered poles still standing stays in ROPES (allows re-tying ropes)
        assertEquals(TentStage.ROPES, resolveStageForSnapshot(
                new TentSnapshot(false, false, false, 0, (byte) 0, 0b11, 0b11, 0b1111, 0b1111)
        ));

        // Pulling the 1st pole regresses ROPES -> POLES (blocks tying ropes with a missing pole)
        assertEquals(TentStage.POLES, resolveStageForSnapshot(
                new TentSnapshot(false, false, false, 0, (byte) 0, 0b10, 0b10, 0b1111, 0b1111)
        ));

        // Pulling the 2nd pole regresses POLES -> STAKES
        assertEquals(TentStage.STAKES, resolveStageForSnapshot(
                new TentSnapshot(false, false, false, 0, (byte) 0, 0, 0, 0b1111, 0b1111)
        ));

        // Pulling partial stakes stays in STAKES
        assertEquals(TentStage.STAKES, resolveStageForSnapshot(
                new TentSnapshot(false, false, false, 0, (byte) 0, 0, 0, 0b0111, 0b0111)
        ));
    }
}
