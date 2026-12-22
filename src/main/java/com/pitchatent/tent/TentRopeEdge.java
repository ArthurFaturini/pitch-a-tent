package com.pitchatent.tent;

import org.jetbrains.annotations.Nullable;

/**
 * The 5 taut rope connections required to complete the A-Frame rigging:
 * 1 central ridgeline between poles + 4 corner guy-lines from poles to stakes.
 */
public enum TentRopeEdge {
    RIDGELINE(0, "ridgeline", TentAnchorNode.POLE_FRONT, TentAnchorNode.POLE_BACK),
    GUY_FL(1, "guy_fl", TentAnchorNode.POLE_FRONT, TentAnchorNode.STAKE_FL),
    GUY_FR(2, "guy_fr", TentAnchorNode.POLE_FRONT, TentAnchorNode.STAKE_FR),
    GUY_BL(3, "guy_bl", TentAnchorNode.POLE_BACK, TentAnchorNode.STAKE_BL),
    GUY_BR(4, "guy_br", TentAnchorNode.POLE_BACK, TentAnchorNode.STAKE_BR);

    public static final int TOTAL_EDGES = values().length;
    public static final byte ALL_MASK = (byte) ((1 << TOTAL_EDGES) - 1);

    private final int bitIndex;
    private final String serializedName;
    private final TentAnchorNode start;
    private final TentAnchorNode end;

    TentRopeEdge(int bitIndex, String serializedName, TentAnchorNode start, TentAnchorNode end) {
        this.bitIndex = bitIndex;
        this.serializedName = serializedName;
        this.start = start;
        this.end = end;
    }

    public String getTranslationKey() {
        return "edge.pitchatent." + this.serializedName;
    }

    public int getBitIndex() {
        return this.bitIndex;
    }

    public byte getBitMask() {
        return (byte) (1 << this.bitIndex);
    }

    public TentAnchorNode getStart() {
        return this.start;
    }

    public TentAnchorNode getEnd() {
        return this.end;
    }

    public boolean touches(TentAnchorNode node) {
        return this.start == node || this.end == node;
    }

    @Nullable
    public static TentRopeEdge between(TentAnchorNode a, TentAnchorNode b) {
        if (a == null || b == null || a == b) {
            return null;
        }
        for (TentRopeEdge edge : values()) {
            if ((edge.start == a && edge.end == b) || (edge.start == b && edge.end == a)) {
                return edge;
            }
        }
        return null;
    }
}
