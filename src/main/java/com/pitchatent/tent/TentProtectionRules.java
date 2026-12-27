package com.pitchatent.tent;

import com.pitchatent.thermal.TentThermalRules;

/**
 * Pure-Java melee line-of-sight protection rules for complete A-Frame tents.
 * Blocks external mobs from hitting players through sloped canvas walls, roof panels,
 * or closed doors, while allowing normal combat if the mob is inside the tent or
 * reaching straight through an OPEN/PARTIAL doorway.
 */
public final class TentProtectionRules {
    public static final double OPEN_DOOR_HALF_WIDTH = 0.95D;
    public static final double PARTIAL_DOOR_HALF_WIDTH = 0.60D;
    public static final double DOOR_MAX_Y = 1.65D;

    private TentProtectionRules() {
    }

    public static double doorOpeningHalfWidth(TentDoorState state) {
        if (state == null) {
            return 0.0D;
        }
        return switch (state) {
            case OPEN -> OPEN_DOOR_HALF_WIDTH;
            case PARTIAL -> PARTIAL_DOOR_HALF_WIDTH;
            case CLOSED -> 0.0D;
        };
    }

    /**
     * Returns {@code true} when a melee attack from an external mob against a victim
     * inside a COMPLETE tent must be blocked because it passes through closed canvas walls/doors.
     */
    public static boolean shouldBlockExternalMeleeAttack(
            double attackerLocalX,
            double attackerLocalY,
            double attackerLocalZ,
            double victimLocalX,
            double victimLocalY,
            double victimLocalZ,
            TentDoorState frontDoor,
            TentDoorState backDoor
    ) {
        if (!Double.isFinite(attackerLocalX) || !Double.isFinite(attackerLocalY) || !Double.isFinite(attackerLocalZ)
                || !Double.isFinite(victimLocalX) || !Double.isFinite(victimLocalY) || !Double.isFinite(victimLocalZ)) {
            return false;
        }

        // Only protect victims that are actually inside the tent interior
        if (!TentThermalRules.isLocalPointInsideInterior(victimLocalX, victimLocalY, victimLocalZ)) {
            return false;
        }

        // If the attacker already entered the tent interior, allow melee normally
        if (TentThermalRules.isLocalPointInsideInterior(attackerLocalX, attackerLocalY, attackerLocalZ)) {
            return false;
        }

        // Allow attacks passing cleanly through an OPEN or PARTIAL front doorway
        if (passesThroughDoorway(
                attackerLocalX, attackerLocalY, attackerLocalZ,
                victimLocalX, victimLocalY, victimLocalZ,
                TentThermalRules.INTERIOR_MIN_Z,
                true,
                frontDoor
        )) {
            return false;
        }

        // Allow attacks passing cleanly through an OPEN or PARTIAL rear doorway
        if (passesThroughDoorway(
                attackerLocalX, attackerLocalY, attackerLocalZ,
                victimLocalX, victimLocalY, victimLocalZ,
                TentThermalRules.INTERIOR_MAX_Z,
                false,
                backDoor
        )) {
            return false;
        }

        // Otherwise the attack is reaching through sloped sidewalls, roof, corners, or a closed door
        return true;
    }

    private static boolean passesThroughDoorway(
            double ax, double ay, double az,
            double vx, double vy, double vz,
            double doorPlaneZ,
            boolean isFrontDoor,
            TentDoorState doorState
    ) {
        double halfWidth = doorOpeningHalfWidth(doorState);
        if (halfWidth <= 0.0D) {
            return false;
        }

        boolean outsideThisDoor = isFrontDoor ? (az <= doorPlaneZ && vz > doorPlaneZ)
                : (az >= doorPlaneZ && vz < doorPlaneZ);
        if (!outsideThisDoor) {
            return false;
        }

        double dz = vz - az;
        if (Math.abs(dz) < 1.0E-6D) {
            return false;
        }

        double t = (doorPlaneZ - az) / dz;
        if (t < 0.0D || t > 1.0D) {
            return false;
        }

        double xAtDoor = ax + t * (vx - ax);
        double yAtDoor = ay + t * (vy - ay);

        return Math.abs(xAtDoor) <= halfWidth
                && yAtDoor >= TentThermalRules.INTERIOR_MIN_Y
                && yAtDoor <= DOOR_MAX_Y;
    }
}
