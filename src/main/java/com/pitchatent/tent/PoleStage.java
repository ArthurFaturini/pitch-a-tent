package com.pitchatent.tent;

import net.minecraft.util.StringRepresentable;

public enum PoleStage implements StringRepresentable {
    EMPTY("empty", 0),
    MARKER("marker", 1),
    LOOSE("loose", 2),
    HAMMERED("hammered", 3);

    private final String serializedName;
    private final int id;

    PoleStage(String serializedName, int id) {
        this.serializedName = serializedName;
        this.id = id;
    }

    @Override
    public String getSerializedName() {
        return this.serializedName;
    }

    public int getId() {
        return this.id;
    }

    public boolean hasPhysicalPole() {
        return this == LOOSE || this == HAMMERED;
    }

    public static PoleStage byId(int id) {
        for (PoleStage stage : values()) {
            if (stage.id == id) {
                return stage;
            }
        }
        return EMPTY;
    }
}
