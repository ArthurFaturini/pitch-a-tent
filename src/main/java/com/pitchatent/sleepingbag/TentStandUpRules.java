package com.pitchatent.sleepingbag;

import net.minecraft.core.Vec3i;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.function.Predicate;

/**
 * Pure-Java candidate ordering and selection logic for safe player stand-up / wake-up
 * positioning inside a complete Pitch A Tent shelter (100% JUnit 5 testable).
 *
 * <p>All candidates strictly live on the tent interior floor ({@code localY == 0}),
 * prioritizing the full-headroom central ridge aisle ({@code localX == 0}) closest to
 * the sleeping bag's head, so players never wake up on top of the tent roof or get
 * trapped crawling beneath the sloped side canvas.
 */
public final class TentStandUpRules {
    public record LocalCell(int x, int y, int z) {
        public Vec3i toVec3i() {
            return new Vec3i(this.x, this.y, this.z);
        }
    }

    private TentStandUpRules() {
    }

    /**
     * Builds the ordered list of tent-local floor candidates ({@code y == 0}) for standing up
     * from a sleeping bag inside a tent with footprint bounds {@code [minX..maxX] x [minZ..maxZ]}.
     *
     * <ol>
     *   <li>Tier 0: Central aisle ({@code x == 0}, {@code minZ < z < maxZ}) — full 2-block ridge headroom.</li>
     *   <li>Tier 1: Remaining interior floor ({@code minX < x < maxX, x != 0}, {@code minZ < z < maxZ}).</li>
     *   <li>Tier 2: Doorway floor cells ({@code minX < x < maxX, x != 0}, {@code z == minZ || z == maxZ}),
     *       excluding center pole columns ({@code x == 0}).</li>
     * </ol>
     */
    public static List<LocalCell> buildCandidateCells(
            int minX,
            int maxX,
            int minZ,
            int maxZ,
            int headLocalX,
            int headLocalZ,
            int footLocalX,
            int footLocalZ
    ) {
        int innerMinX = minX + 1;
        int innerMaxX = maxX - 1;
        int innerMinZ = minZ + 1;
        int innerMaxZ = maxZ - 1;

        List<LocalCell> tier0 = new ArrayList<>();
        List<LocalCell> tier1 = new ArrayList<>();
        List<LocalCell> tier2 = new ArrayList<>();

        if (innerMinX <= innerMaxX && innerMinZ <= innerMaxZ) {
            if (0 >= innerMinX && 0 <= innerMaxX) {
                for (int z = innerMinZ; z <= innerMaxZ; z++) {
                    tier0.add(new LocalCell(0, 0, z));
                }
            }

            for (int x = innerMinX; x <= innerMaxX; x++) {
                if (x == 0) {
                    continue;
                }
                for (int z = innerMinZ; z <= innerMaxZ; z++) {
                    tier1.add(new LocalCell(x, 0, z));
                }
            }

            for (int x = innerMinX; x <= innerMaxX; x++) {
                if (x == 0) {
                    continue;
                }
                tier2.add(new LocalCell(x, 0, minZ));
                if (maxZ != minZ) {
                    tier2.add(new LocalCell(x, 0, maxZ));
                }
            }
        }

        Comparator<LocalCell> byProximity = Comparator
                .<LocalCell>comparingInt(c -> Math.abs(c.x()))
                .thenComparingInt(c -> distSq2D(c.x(), c.z(), headLocalX, headLocalZ))
                .thenComparingInt(c -> distSq2D(c.x(), c.z(), footLocalX, footLocalZ))
                .thenComparingInt(LocalCell::z)
                .thenComparingInt(LocalCell::x);

        tier0.sort(byProximity);
        tier1.sort(byProximity);
        tier2.sort(byProximity);

        List<LocalCell> ordered = new ArrayList<>(tier0.size() + tier1.size() + tier2.size());
        ordered.addAll(tier0);
        ordered.addAll(tier1);
        ordered.addAll(tier2);
        return ordered;
    }

    /**
     * Selects the highest-priority interior floor cell that satisfies {@code canStandSafely}.
     */
    public static Optional<LocalCell> selectSafeStandUpCell(
            int minX,
            int maxX,
            int minZ,
            int maxZ,
            int headLocalX,
            int headLocalZ,
            int footLocalX,
            int footLocalZ,
            Predicate<LocalCell> canStandSafely
    ) {
        if (canStandSafely == null) {
            return Optional.empty();
        }
        List<LocalCell> candidates = buildCandidateCells(
                minX, maxX, minZ, maxZ,
                headLocalX, headLocalZ,
                footLocalX, footLocalZ
        );
        for (LocalCell candidate : candidates) {
            if (canStandSafely.test(candidate)) {
                return Optional.of(candidate);
            }
        }
        return Optional.empty();
    }

    private static int distSq2D(int ax, int az, int bx, int bz) {
        int dx = ax - bx;
        int dz = az - bz;
        return dx * dx + dz * dz;
    }
}
