package com.pitchatent;

import net.minecraftforge.common.ForgeConfigSpec;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.config.ModConfigEvent;

@Mod.EventBusSubscriber(modid = PitchATentMod.MOD_ID, bus = Mod.EventBusSubscriber.Bus.MOD)
public class Config {
    public enum StringFallbackMode {
        /** Accept minecraft:string only when no items are registered in the forge:ropes tag. */
        AUTO,
        /** Always accept minecraft:string in addition to forge:ropes. */
        ALWAYS,
        /** Require an item in forge:ropes; never accept vanilla string. */
        NEVER
    }

    private static final ForgeConfigSpec.Builder BUILDER = new ForgeConfigSpec.Builder();

    private static final ForgeConfigSpec.EnumValue<StringFallbackMode> STRING_FALLBACK_MODE = BUILDER
            .comment(
                    "Controls whether vanilla minecraft:string can be used as tent rope.",
                    "AUTO = allow string when no mod provides items in #forge:ropes (default).",
                    "ALWAYS = always allow string alongside #forge:ropes.",
                    "NEVER = strictly require items in #forge:ropes."
            )
            .defineEnum("stringFallbackMode", StringFallbackMode.AUTO);

    private static final ForgeConfigSpec.IntValue CAMPING_HAMMER_DURABILITY = BUILDER
            .comment("Durability of the Camping Hammer.")
            .defineInRange("campingHammerDurability", 128, 1, 4096);

    public static final ForgeConfigSpec SPEC = BUILDER.build();

    public static StringFallbackMode stringFallbackMode = StringFallbackMode.AUTO;
    public static int campingHammerDurability = 128;

    @SubscribeEvent
    static void onLoad(final ModConfigEvent event) {
        if (event.getConfig().getSpec() != SPEC) {
            return;
        }
        stringFallbackMode = STRING_FALLBACK_MODE.get();
        campingHammerDurability = CAMPING_HAMMER_DURABILITY.get();
    }
}
