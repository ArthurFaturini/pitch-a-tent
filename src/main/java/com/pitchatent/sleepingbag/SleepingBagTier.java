package com.pitchatent.sleepingbag;

/**
 * Tier definitions for Pitch A Tent sleeping bags.
 * Pure Java enum with no Minecraft/Forge runtime dependencies so rules and
 * thermal math remain 100% JUnit 5 testable.
 */
public enum SleepingBagTier {
    /** Portable resting & sleeping bag without thermal cold insulation bonus. */
    BASIC("basic", 2.25D / 16.0D, 0.265D),

    /** Quilted, thicker sleeping bag providing cold insulation (stronger inside a complete tent). */
    INSULATED("insulated", 3.25D / 16.0D, 0.328D);

    private final String serializedName;
    private final double lyingSurfaceY;
    private final double lyingRenderY;

    SleepingBagTier(String serializedName, double lyingSurfaceY, double lyingRenderY) {
        this.serializedName = serializedName;
        this.lyingSurfaceY = lyingSurfaceY;
        this.lyingRenderY = lyingRenderY;
    }

    public String getSerializedName() {
        return this.serializedName;
    }

    /** Block-local Y height of the sleeping bag's top lying surface. */
    public double getLyingSurfaceY() {
        return this.lyingSurfaceY;
    }

    /**
     * Block-local target Y for the player's rendered entity origin while lying on their back
     * (torso back sits 0.125 below entity origin, head back 0.25 below), placing the sleeper
     * flush on top of the sleeping bag with zero floor clipping or floating.
     */
    public double getLyingRenderY() {
        return this.lyingRenderY;
    }

    /**
     * First-person eye height in Cozy Rest Mode so the camera sits naturally above the pillow
     * matching vanilla bed camera height relative to the sleeping bag surface.
     */
    public float getRestEyeHeight() {
        return (float) (this.lyingRenderY + 0.24D);
    }

    /**
     * First-person eye height during Vanilla Sleep on a collision-free sleeping bag.
     * Because the bag has empty collision, the sleeping entity settles at {@code headPos.Y}
     * while the rendered model is lifted to {@code lyingRenderY} (head+hat top at
     * {@code lyingRenderY + 0.28125}). Vanilla's {@code Camera.setup} adds {@code +0.30}
     * above {@code eyeHeight}, so returning {@code lyingRenderY + 0.20} yields the exact
     * vanilla bed clearance ({@code +0.21875} blocks above head+hat) with zero clipping.
     */
    public float getVanillaSleepEyeHeight() {
        return (float) (this.lyingRenderY + 0.20D);
    }

    public boolean isInsulated() {
        return this == INSULATED;
    }

    public static SleepingBagTier byOrdinal(int ordinal) {
        SleepingBagTier[] values = values();
        return (ordinal >= 0 && ordinal < values.length) ? values[ordinal] : BASIC;
    }
}
