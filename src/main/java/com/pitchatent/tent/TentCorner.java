package com.pitchatent.tent;

import net.minecraft.util.StringRepresentable;

public enum TentCorner implements StringRepresentable {
    FL("fl", 0),
    FR("fr", 1),
    BL("bl", 2),
    BR("br", 3);

    private final String serializedName;
    private final int index;

    TentCorner(String serializedName, int index) {
        this.serializedName = serializedName;
        this.index = index;
    }

    @Override
    public String getSerializedName() {
        return this.serializedName;
    }

    public int getIndex() {
        return this.index;
    }

    public static TentCorner byIndex(int index) {
        TentCorner[] values = values();
        return values[Math.floorMod(index, values.length)];
    }
}
