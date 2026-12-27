package com.pitchatent.sleepingbag;

import com.pitchatent.tent.TentGeometry;
import com.pitchatent.tent.TentType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class TentStandUpRulesTest {
    private static final TentType TENT = TentType.EXPEDITION_A_FRAME;

    @Test
    void candidatesStrictlyStayOnInteriorFloorNeverRoofOrPolesOrOuterWalls() {
        List<TentStandUpRules.LocalCell> candidates = TentStandUpRules.buildCandidateCells(
                TENT.getMinX(), TENT.getMaxX(), TENT.getMinZ(), TENT.getMaxZ(),
                1, 1, 1, 2
        );

        assertFalse(candidates.isEmpty());
        for (TentStandUpRules.LocalCell cell : candidates) {
            assertEquals(0, cell.y(), "Stand-up candidate must never be on the roof (y >= 1)");
            assertTrue(cell.x() > TENT.getMinX() && cell.x() < TENT.getMaxX(),
                    "Candidate must stay inside outer low walls: " + cell);
            assertTrue(cell.z() >= TENT.getMinZ() && cell.z() <= TENT.getMaxZ(),
                    "Candidate must stay within tent Z bounds: " + cell);
            assertFalse(cell.x() == 0 && (cell.z() == TENT.getMinZ() || cell.z() == TENT.getMaxZ()),
                    "Candidate must exclude front/back center pole columns: " + cell);
        }
    }

    @Test
    void prefersClosestCentralAisleCellForBothLeftAndRightSideBags() {
        // Right side bag with head at (1, 0, 1), foot at (1, 0, 2) -> should stand at central aisle (0, 0, 1)
        Optional<TentStandUpRules.LocalCell> rightFront = TentStandUpRules.selectSafeStandUpCell(
                TENT.getMinX(), TENT.getMaxX(), TENT.getMinZ(), TENT.getMaxZ(),
                1, 1, 1, 2,
                cell -> cell.x() == 0 && (cell.z() == 1 || cell.z() == 2)
        );
        assertEquals(Optional.of(new TentStandUpRules.LocalCell(0, 0, 1)), rightFront);

        // Right side bag with head at (1, 0, 2), foot at (1, 0, 1) -> should stand at central aisle (0, 0, 2)
        Optional<TentStandUpRules.LocalCell> rightBack = TentStandUpRules.selectSafeStandUpCell(
                TENT.getMinX(), TENT.getMaxX(), TENT.getMinZ(), TENT.getMaxZ(),
                1, 2, 1, 1,
                cell -> cell.x() == 0 && (cell.z() == 1 || cell.z() == 2)
        );
        assertEquals(Optional.of(new TentStandUpRules.LocalCell(0, 0, 2)), rightBack);

        // Left side bag with head at (-1, 0, 2), foot at (-1, 0, 1) -> should stand at central aisle (0, 0, 2)
        Optional<TentStandUpRules.LocalCell> leftBack = TentStandUpRules.selectSafeStandUpCell(
                TENT.getMinX(), TENT.getMaxX(), TENT.getMinZ(), TENT.getMaxZ(),
                -1, 2, -1, 1,
                cell -> cell.x() == 0 && (cell.z() == 1 || cell.z() == 2)
        );
        assertEquals(Optional.of(new TentStandUpRules.LocalCell(0, 0, 2)), leftBack);
    }

    @Test
    void fallsBackToOtherCentralAisleCellWhenClosestAisleCellIsBlocked() {
        // Suppose player placed a chest at (0, 0, 1); standing up from right bag (1, 0, 1) must pick (0, 0, 2)
        Set<TentStandUpRules.LocalCell> standable = Set.of(
                new TentStandUpRules.LocalCell(0, 0, 2),
                new TentStandUpRules.LocalCell(1, 0, 0)
        );

        Optional<TentStandUpRules.LocalCell> selected = TentStandUpRules.selectSafeStandUpCell(
                TENT.getMinX(), TENT.getMaxX(), TENT.getMinZ(), TENT.getMaxZ(),
                1, 1, 1, 2,
                standable::contains
        );
        assertEquals(Optional.of(new TentStandUpRules.LocalCell(0, 0, 2)), selected);
    }

    @Test
    void fallsBackToOtherStandableInteriorFloorCellWhenCentralAisleIsFull() {
        // Both central aisle cells (0,0,1) and (0,0,2) obstructed -> falls back to an open doorway floor cell
        Set<TentStandUpRules.LocalCell> standable = Set.of(
                new TentStandUpRules.LocalCell(1, 0, 0),
                new TentStandUpRules.LocalCell(-1, 0, 3)
        );

        Optional<TentStandUpRules.LocalCell> selected = TentStandUpRules.selectSafeStandUpCell(
                TENT.getMinX(), TENT.getMaxX(), TENT.getMinZ(), TENT.getMaxZ(),
                1, 1, 1, 2,
                standable::contains
        );
        assertEquals(Optional.of(new TentStandUpRules.LocalCell(1, 0, 0)), selected);
    }

    @Test
    void returnsEmptyWhenNoInteriorCellHasStandingClearance() {
        Optional<TentStandUpRules.LocalCell> selected = TentStandUpRules.selectSafeStandUpCell(
                TENT.getMinX(), TENT.getMaxX(), TENT.getMinZ(), TENT.getMaxZ(),
                1, 1, 1, 2,
                cell -> false
        );
        assertTrue(selected.isEmpty());
    }

    @Test
    void mapsSelectedCentralAisleCellBackToWorldCoordinatesAcrossAllTentFacings() {
        BlockPos corePos = new BlockPos(100, 64, -50);
        for (Direction facing : new Direction[]{Direction.NORTH, Direction.SOUTH, Direction.EAST, Direction.WEST}) {
            Optional<TentStandUpRules.LocalCell> selected = TentStandUpRules.selectSafeStandUpCell(
                    TENT.getMinX(), TENT.getMaxX(), TENT.getMinZ(), TENT.getMaxZ(),
                    1, 1, 1, 2,
                    cell -> cell.x() == 0 && (cell.z() == 1 || cell.z() == 2)
            );
            assertTrue(selected.isPresent());
            BlockPos worldPos = TentGeometry.toWorldPos(corePos, facing, selected.get().toVec3i());
            assertEquals(corePos.relative(facing, 1), worldPos,
                    "Local (0, 0, 1) must map 1 block forward from core for facing " + facing);
            assertEquals(corePos.getY(), worldPos.getY(),
                    "Stand-up Y must remain on tent floor level for facing " + facing);
        }
    }
}
