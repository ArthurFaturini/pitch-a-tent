package com.pitchatent.tent;

import net.minecraft.util.StringRepresentable;

/**
 * The 20 structural canvas cells placed during Stage 4 around the 3x2 interior air volume
 * (side walls, front/back interactive doors, sloped roofs, and center ridge).
 */
public enum TentCanvasPart implements StringRepresentable {
    WALL_L1("wall_l1", ShapeCategory.WALL, false, false),
    WALL_L2("wall_l2", ShapeCategory.WALL, false, false),
    WALL_R1("wall_r1", ShapeCategory.WALL, true, false),
    WALL_R2("wall_r2", ShapeCategory.WALL, true, false),

    FRONT_L("front_l", ShapeCategory.DOOR, false, true),
    FRONT_R("front_r", ShapeCategory.DOOR, true, true),

    BACK_L("back_l", ShapeCategory.DOOR, false, false),
    BACK_R("back_r", ShapeCategory.DOOR, true, false),

    ROOF_L0("roof_l0", ShapeCategory.ROOF, false, false),
    ROOF_L1("roof_l1", ShapeCategory.ROOF, false, false),
    ROOF_L2("roof_l2", ShapeCategory.ROOF, false, false),
    ROOF_L3("roof_l3", ShapeCategory.ROOF, false, false),

    ROOF_R0("roof_r0", ShapeCategory.ROOF, true, false),
    ROOF_R1("roof_r1", ShapeCategory.ROOF, true, false),
    ROOF_R2("roof_r2", ShapeCategory.ROOF, true, false),
    ROOF_R3("roof_r3", ShapeCategory.ROOF, true, false),

    RIDGE_0("ridge_0", ShapeCategory.RIDGE, false, false),
    RIDGE_1("ridge_1", ShapeCategory.RIDGE, false, false),
    RIDGE_2("ridge_2", ShapeCategory.RIDGE, false, false),
    RIDGE_3("ridge_3", ShapeCategory.RIDGE, false, false);

    public enum ShapeCategory {
        WALL,
        DOOR,
        ROOF,
        RIDGE
    }

    private final String serializedName;
    private final ShapeCategory category;
    private final boolean mirroredRight;
    private final boolean frontDoor;

    TentCanvasPart(String serializedName, ShapeCategory category, boolean mirroredRight, boolean frontDoor) {
        this.serializedName = serializedName;
        this.category = category;
        this.mirroredRight = mirroredRight;
        this.frontDoor = frontDoor;
    }

    @Override
    public String getSerializedName() {
        return this.serializedName;
    }

    public ShapeCategory getCategory() {
        return this.category;
    }

    public boolean isMirroredRight() {
        return this.mirroredRight;
    }

    public boolean isDoor() {
        return this.category == ShapeCategory.DOOR;
    }

    public boolean isFrontDoor() {
        return this.frontDoor;
    }
}
