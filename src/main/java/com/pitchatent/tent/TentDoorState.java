package com.pitchatent.tent;

import net.minecraft.util.StringRepresentable;

public enum TentDoorState implements StringRepresentable {
    OPEN("open"),
    PARTIAL("partial"),
    CLOSED("closed");

    private final String serializedName;

    TentDoorState(String serializedName) {
        this.serializedName = serializedName;
    }

    @Override
    public String getSerializedName() {
        return this.serializedName;
    }

    public TentDoorState next() {
        return switch (this) {
            case OPEN -> PARTIAL;
            case PARTIAL -> CLOSED;
            case CLOSED -> OPEN;
        };
    }

    public String getTranslationKey() {
        return "door_state.pitchatent." + this.serializedName;
    }

    public static TentDoorState fromSerializedName(String name, TentDoorState fallback) {
        for (TentDoorState state : values()) {
            if (state.serializedName.equals(name)) {
                return state;
            }
        }
        return fallback;
    }
}
