package com.pitchatent.tent;

import net.minecraft.core.Vec3i;
import net.minecraft.util.StringRepresentable;

import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * Defines tent dimensions, structural offsets, and terrain clearance profiles.
 * Centralizing layout metadata here allows adding new tent sizes (e.g. a compact 3x2)
 * without hardcoding offsets across block or block entity classes.
 */
public enum TentType implements StringRepresentable {
    EXPEDITION_A_FRAME(
            "expedition_a_frame",
            -2, 2,
            0, 2,
            0, 3,
            buildExpeditionCorners(),
            buildExpeditionPoles(),
            buildExpeditionCanvas(),
            buildExpeditionGroundSupport(),
            buildExpeditionClearance()
    );

    private final String serializedName;
    private final int minX;
    private final int maxX;
    private final int minY;
    private final int maxY;
    private final int minZ;
    private final int maxZ;
    private final Map<TentCorner, Vec3i> cornerOffsets;
    private final Map<TentPoleSlot, Vec3i> poleSlotOffsets;
    private final Map<TentCanvasPart, Vec3i> canvasPartOffsets;
    private final List<Vec3i> groundSupportOffsets;
    private final List<Vec3i> clearanceOffsets;

    TentType(
            String serializedName,
            int minX, int maxX,
            int minY, int maxY,
            int minZ, int maxZ,
            Map<TentCorner, Vec3i> cornerOffsets,
            Map<TentPoleSlot, Vec3i> poleSlotOffsets,
            Map<TentCanvasPart, Vec3i> canvasPartOffsets,
            List<Vec3i> groundSupportOffsets,
            List<Vec3i> clearanceOffsets
    ) {
        this.serializedName = serializedName;
        this.minX = minX;
        this.maxX = maxX;
        this.minY = minY;
        this.maxY = maxY;
        this.minZ = minZ;
        this.maxZ = maxZ;
        this.cornerOffsets = Collections.unmodifiableMap(cornerOffsets);
        this.poleSlotOffsets = Collections.unmodifiableMap(poleSlotOffsets);
        this.canvasPartOffsets = Collections.unmodifiableMap(canvasPartOffsets);
        this.groundSupportOffsets = Collections.unmodifiableList(groundSupportOffsets);
        this.clearanceOffsets = Collections.unmodifiableList(clearanceOffsets);
    }

    @Override
    public String getSerializedName() {
        return this.serializedName;
    }

    public int getMinX() {
        return this.minX;
    }

    public int getMaxX() {
        return this.maxX;
    }

    public int getMinY() {
        return this.minY;
    }

    public int getMaxY() {
        return this.maxY;
    }

    public int getMinZ() {
        return this.minZ;
    }

    public int getMaxZ() {
        return this.maxZ;
    }

    public Vec3i getCornerOffset(TentCorner corner) {
        return this.cornerOffsets.get(corner);
    }

    public Map<TentCorner, Vec3i> getCornerOffsets() {
        return this.cornerOffsets;
    }

    public Vec3i getPoleOffset(TentPoleSlot slot) {
        return this.poleSlotOffsets.get(slot);
    }

    public Map<TentPoleSlot, Vec3i> getPoleSlotOffsets() {
        return this.poleSlotOffsets;
    }

    public Vec3i getPoleBaseOffset(TentPoleEnd end) {
        return end == TentPoleEnd.FRONT ? Vec3i.ZERO : this.poleSlotOffsets.get(TentPoleSlot.BACK_BASE);
    }

    public Vec3i getPoleTopOffset(TentPoleEnd end) {
        return end == TentPoleEnd.FRONT
                ? this.poleSlotOffsets.get(TentPoleSlot.FRONT_TOP)
                : this.poleSlotOffsets.get(TentPoleSlot.BACK_TOP);
    }

    public Vec3i getCanvasOffset(TentCanvasPart part) {
        return this.canvasPartOffsets.get(part);
    }

    public Map<TentCanvasPart, Vec3i> getCanvasPartOffsets() {
        return this.canvasPartOffsets;
    }

    public Vec3i getAnchorBlockOffset(TentAnchorNode node) {
        return switch (node) {
            case POLE_FRONT -> getPoleTopOffset(TentPoleEnd.FRONT);
            case POLE_BACK -> getPoleTopOffset(TentPoleEnd.BACK);
            case STAKE_FL -> getCornerOffset(TentCorner.FL);
            case STAKE_FR -> getCornerOffset(TentCorner.FR);
            case STAKE_BL -> getCornerOffset(TentCorner.BL);
            case STAKE_BR -> getCornerOffset(TentCorner.BR);
        };
    }

    public double getAnchorLocalY(TentAnchorNode node) {
        return switch (node) {
            // Forged iron ferrule ring at the top of the hammered pole (y=15.4/16 in dy=1 -> Y=1.9625, snug under ridge)
            case POLE_FRONT, POLE_BACK -> 0.9625;
            // Cord collar of the 22.5-degree angled hammered stake (4.3 * cos(22.5) / 16)
            case STAKE_FL, STAKE_FR, STAKE_BL, STAKE_BR -> 0.25;
        };
    }

    /**
     * Outward horizontal shift (in blocks along local +X) from the anchor block's center,
     * matching the 22.5-degree outward lean of the slim corner stakes.
     */
    public double getAnchorOutwardX(TentAnchorNode node) {
        return switch (node) {
            case STAKE_FL, STAKE_BL -> -0.105;
            case STAKE_FR, STAKE_BR -> 0.105;
            case POLE_FRONT, POLE_BACK -> 0.0;
        };
    }

    public List<Vec3i> getGroundSupportOffsets() {
        return this.groundSupportOffsets;
    }

    public List<Vec3i> getClearanceOffsets() {
        return this.clearanceOffsets;
    }

    public static TentType fromSerializedName(String name) {
        for (TentType type : values()) {
            if (type.serializedName.equals(name)) {
                return type;
            }
        }
        return EXPEDITION_A_FRAME;
    }

    private static Map<TentCorner, Vec3i> buildExpeditionCorners() {
        EnumMap<TentCorner, Vec3i> map = new EnumMap<>(TentCorner.class);
        map.put(TentCorner.FL, new Vec3i(-2, 0, 0));
        map.put(TentCorner.FR, new Vec3i(2, 0, 0));
        map.put(TentCorner.BL, new Vec3i(-2, 0, 3));
        map.put(TentCorner.BR, new Vec3i(2, 0, 3));
        return map;
    }

    private static Map<TentPoleSlot, Vec3i> buildExpeditionPoles() {
        EnumMap<TentPoleSlot, Vec3i> map = new EnumMap<>(TentPoleSlot.class);
        map.put(TentPoleSlot.FRONT_TOP, new Vec3i(0, 1, 0));
        map.put(TentPoleSlot.BACK_BASE, new Vec3i(0, 0, 3));
        map.put(TentPoleSlot.BACK_TOP, new Vec3i(0, 1, 3));
        return map;
    }

    private static Map<TentCanvasPart, Vec3i> buildExpeditionCanvas() {
        EnumMap<TentCanvasPart, Vec3i> map = new EnumMap<>(TentCanvasPart.class);
        map.put(TentCanvasPart.WALL_L1, new Vec3i(-2, 0, 1));
        map.put(TentCanvasPart.WALL_L2, new Vec3i(-2, 0, 2));
        map.put(TentCanvasPart.WALL_R1, new Vec3i(2, 0, 1));
        map.put(TentCanvasPart.WALL_R2, new Vec3i(2, 0, 2));

        map.put(TentCanvasPart.FRONT_L, new Vec3i(-1, 0, 0));
        map.put(TentCanvasPart.FRONT_R, new Vec3i(1, 0, 0));

        map.put(TentCanvasPart.BACK_L, new Vec3i(-1, 0, 3));
        map.put(TentCanvasPart.BACK_R, new Vec3i(1, 0, 3));

        map.put(TentCanvasPart.ROOF_L0, new Vec3i(-1, 1, 0));
        map.put(TentCanvasPart.ROOF_L1, new Vec3i(-1, 1, 1));
        map.put(TentCanvasPart.ROOF_L2, new Vec3i(-1, 1, 2));
        map.put(TentCanvasPart.ROOF_L3, new Vec3i(-1, 1, 3));

        map.put(TentCanvasPart.ROOF_R0, new Vec3i(1, 1, 0));
        map.put(TentCanvasPart.ROOF_R1, new Vec3i(1, 1, 1));
        map.put(TentCanvasPart.ROOF_R2, new Vec3i(1, 1, 2));
        map.put(TentCanvasPart.ROOF_R3, new Vec3i(1, 1, 3));

        map.put(TentCanvasPart.RIDGE_0, new Vec3i(0, 2, 0));
        map.put(TentCanvasPart.RIDGE_1, new Vec3i(0, 2, 1));
        map.put(TentCanvasPart.RIDGE_2, new Vec3i(0, 2, 2));
        map.put(TentCanvasPart.RIDGE_3, new Vec3i(0, 2, 3));
        return map;
    }

    private static List<Vec3i> buildExpeditionGroundSupport() {
        List<Vec3i> list = new ArrayList<>(20);
        for (int z = 0; z <= 3; z++) {
            for (int x = -2; x <= 2; x++) {
                list.add(new Vec3i(x, 0, z));
            }
        }
        return list;
    }

    /**
     * Exact A-Frame triangular prism clearance:
     * y=0: full 5x4 footprint (dx -2..2, dz 0..3)
     * y=1: sloped mid-section (dx -1..1, dz 0..3)
     * y=2: ridge line (dx 0, dz 0..3)
     */
    private static List<Vec3i> buildExpeditionClearance() {
        List<Vec3i> list = new ArrayList<>(36);
        for (int z = 0; z <= 3; z++) {
            for (int x = -2; x <= 2; x++) {
                list.add(new Vec3i(x, 0, z));
            }
            for (int x = -1; x <= 1; x++) {
                list.add(new Vec3i(x, 1, z));
            }
            list.add(new Vec3i(0, 2, z));
        }
        return list;
    }
}
