package com.pitchatent.sleepingbag;

import net.minecraft.util.StringRepresentable;
import net.minecraft.world.item.DyeColor;
import org.jetbrains.annotations.Nullable;

/**
 * BlockState color property for SleepingBagBlock supporting the natural expedition
 * olive default plus all 16 Minecraft DyeColors without needing a BlockEntity.
 *
 * <p>Avoids referencing {@link DyeColor} enum constants during static initialization so
 * enum lookup remains 100% unit-testable in headless JUnit 5 without Minecraft bootstrap.
 */
public enum SleepingBagColor implements StringRepresentable {
    NATURAL("natural"),
    WHITE("white"),
    ORANGE("orange"),
    MAGENTA("magenta"),
    LIGHT_BLUE("light_blue"),
    YELLOW("yellow"),
    LIME("lime"),
    PINK("pink"),
    GRAY("gray"),
    LIGHT_GRAY("light_gray"),
    CYAN("cyan"),
    PURPLE("purple"),
    BLUE("blue"),
    BROWN("brown"),
    GREEN("green"),
    RED("red"),
    BLACK("black");

    private final String serializedName;

    SleepingBagColor(String serializedName) {
        this.serializedName = serializedName;
    }

    @Override
    public String getSerializedName() {
        return this.serializedName;
    }

    @Nullable
    public DyeColor toDyeColor() {
        if (this == NATURAL) {
            return null;
        }
        return DyeColor.byName(this.serializedName, null);
    }

    public static SleepingBagColor fromDyeColor(@Nullable DyeColor color) {
        return color == null ? NATURAL : fromName(color.getName());
    }

    public static SleepingBagColor fromName(@Nullable String name) {
        if (name == null || name.isBlank()) {
            return NATURAL;
        }
        for (SleepingBagColor candidate : values()) {
            if (candidate.serializedName.equals(name)) {
                return candidate;
            }
        }
        return NATURAL;
    }
}
