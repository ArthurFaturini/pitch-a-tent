package com.pitchatent.tent;

import net.minecraft.util.StringRepresentable;

/**
 * The 6 structural attachment nodes on an A-Frame tent where ropes can be anchored.
 */
public enum TentAnchorNode implements StringRepresentable {
    POLE_FRONT("pole_front"),
    POLE_BACK("pole_back"),
    STAKE_FL("stake_fl"),
    STAKE_FR("stake_fr"),
    STAKE_BL("stake_bl"),
    STAKE_BR("stake_br");

    private final String serializedName;

    TentAnchorNode(String serializedName) {
        this.serializedName = serializedName;
    }

    @Override
    public String getSerializedName() {
        return this.serializedName;
    }

    public String getTranslationKey() {
        return "node.pitchatent." + this.serializedName;
    }

    public static TentAnchorNode fromPoleEnd(TentPoleEnd end) {
        return end == TentPoleEnd.FRONT ? POLE_FRONT : POLE_BACK;
    }

    public static TentAnchorNode fromCorner(TentCorner corner) {
        return switch (corner) {
            case FL -> STAKE_FL;
            case FR -> STAKE_FR;
            case BL -> STAKE_BL;
            case BR -> STAKE_BR;
        };
    }

    public static TentAnchorNode fromSerializedName(String name) {
        for (TentAnchorNode node : values()) {
            if (node.serializedName.equals(name)) {
                return node;
            }
        }
        return null;
    }
}
