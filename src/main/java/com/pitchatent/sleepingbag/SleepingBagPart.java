package com.pitchatent.sleepingbag;

import net.minecraft.util.StringRepresentable;

/**
 * Physical state/part of a placed SleepingBagBlock:
 * - ROLLED: compact 1x1 bedroll before unrolling (TACTILE mode) or after rolling back up.
 * - HEAD: pillow/head half of an unrolled 2x1 sleeping bag.
 * - FOOT: foot half of an unrolled 2x1 sleeping bag.
 */
public enum SleepingBagPart implements StringRepresentable {
    ROLLED("rolled"),
    HEAD("head"),
    FOOT("foot");

    private final String serializedName;

    SleepingBagPart(String serializedName) {
        this.serializedName = serializedName;
    }

    @Override
    public String getSerializedName() {
        return this.serializedName;
    }

    public boolean isUnrolled() {
        return this != ROLLED;
    }
}
