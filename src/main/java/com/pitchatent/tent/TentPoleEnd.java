package com.pitchatent.tent;

import net.minecraft.util.StringRepresentable;

public enum TentPoleEnd implements StringRepresentable {
    FRONT("front", 0),
    BACK("back", 1);

    private final String serializedName;
    private final int index;

    TentPoleEnd(String serializedName, int index) {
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
}
