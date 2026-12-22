package com.pitchatent.tent;

import net.minecraft.util.StringRepresentable;

/**
 * The 18 structural canvas cells placed during Stage 4 around the 3x2 interior air volume.
 * Each cell maps to one of 4 reusable base shapes (WALL, BACK, ROOF, RIDGE) rotated in blockstates.
 */
public enum TentCanvasPart implements StringRepresentable {
    WALL_L1("wall_l1", ShapeCategory.WALL, false),
    WALL_L2("wall_l2", ShapeCategory.WALL, false),
    WALL_R1("wall_r1", ShapeCategory.WALL, true),
    WALL_R2("wall_r2", ShapeCategory.WALL, true),

    BACK_L("back_l", ShapeCategory.BACK, false),
    BACK_R("back_r", ShapeCategory.BACK, false),

    ROOF_L0("roof_l0", ShapeCategory.ROOF, false),
    ROOF_L1("roof_l1", ShapeCategory.ROOF, false),
    ROOF_L2("roof_l2", ShapeCategory.ROOF, false),
    ROOF_L3("roof_l3", ShapeCategory.ROOF, false),

    ROOF_R0("roof_r0", ShapeCategory.ROOF, true),
    ROOF_R1("roof_r1", ShapeCategory.ROOF, true),
    ROOF_R2("roof_r2", ShapeCategory.ROOF, true),
    ROOF_R3("roof_r3", ShapeCategory.ROOF, true),

    RIDGE_0("ridge_0", ShapeCategory.RIDGE, false),
    RIDGE_1("ridge_1", ShapeCategory.RIDGE, false),
    RIDGE_2("ridge_2", ShapeCategory.RIDGE, false),
    RIDGE_3("ridge_3", ShapeCategory.RIDGE, false);

    public enum ShapeCategory {
        WALL,
        BACK,
        ROOF,
        RIDGE
    }

    private final String serializedName;
    private final ShapeCategory category;
    private final boolean mirroredRight;

    TentCanvasPart(String serializedName, ShapeCategory category, boolean mirroredRight) {
        this.serializedName = serializedName;
        this.category = category;
        this.mirroredRight = mirroredRight;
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
}
