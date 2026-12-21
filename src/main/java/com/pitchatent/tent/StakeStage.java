package com.pitchatent.tent;

import net.minecraft.util.StringRepresentable;

public enum StakeStage implements StringRepresentable {
    MARKER("marker", 0),
    LOOSE("loose", 1),
    HAMMERED("hammered", 2),
    TARP_LOOSE("tarp_loose", 3),
    TARP_TIGHT("tarp_tight", 4);

    private final String serializedName;
    private final int id;

    StakeStage(String serializedName, int id) {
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

    public boolean hasPhysicalStake() {
        return this != MARKER;
    }

    public boolean isHammeredOrBeyond() {
        return this.id >= HAMMERED.id;
    }

    public static StakeStage byId(int id) {
        for (StakeStage stage : values()) {
            if (stage.id == id) {
                return stage;
            }
        }
        return MARKER;
    }
}
