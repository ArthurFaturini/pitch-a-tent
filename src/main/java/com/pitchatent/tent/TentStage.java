package com.pitchatent.tent;

import net.minecraft.util.StringRepresentable;

public enum TentStage implements StringRepresentable {
    STAKES("stakes"),
    POLES("poles"),
    ROPES("ropes"),
    TARP_DRAPE("tarp_drape"),
    TARP_TENSION("tarp_tension"),
    COMPLETE("complete");

    private final String serializedName;

    TentStage(String serializedName) {
        this.serializedName = serializedName;
    }

    @Override
    public String getSerializedName() {
        return this.serializedName;
    }

    public static TentStage fromSerializedName(String name) {
        for (TentStage stage : values()) {
            if (stage.serializedName.equals(name)) {
                return stage;
            }
        }
        return STAKES;
    }
}
