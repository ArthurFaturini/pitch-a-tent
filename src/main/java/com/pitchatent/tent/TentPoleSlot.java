package com.pitchatent.tent;

import net.minecraft.util.StringRepresentable;

/**
 * Non-core block cells belonging to the 2-block-tall front and back poles.
 * The front pole base (0, 0, 0) is represented directly by TentCoreBlock.
 */
public enum TentPoleSlot implements StringRepresentable {
    FRONT_TOP("front_top", TentPoleEnd.FRONT, true),
    BACK_BASE("back_base", TentPoleEnd.BACK, false),
    BACK_TOP("back_top", TentPoleEnd.BACK, true);

    private final String serializedName;
    private final TentPoleEnd end;
    private final boolean top;

    TentPoleSlot(String serializedName, TentPoleEnd end, boolean top) {
        this.serializedName = serializedName;
        this.end = end;
        this.top = top;
    }

    @Override
    public String getSerializedName() {
        return this.serializedName;
    }

    public TentPoleEnd getEnd() {
        return this.end;
    }

    public boolean isTop() {
        return this.top;
    }
}
