package com.pitchatent;

import com.pitchatent.item.HammerTier;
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

    private static final ForgeConfigSpec.BooleanValue PROGRESSIVE_HAMMERING = BUILDER
            .comment(
                    "When true, stakes and poles require multiple hits based on ground hardness",
                    "(1-3 hits on soft ground #minecraft:mineable/shovel, 2-4 hits on hard ground #minecraft:mineable/pickaxe).",
                    "When false, any Camping Hammer drives stakes and poles in a single hit."
            )
            .define("progressiveHammering", true);

    private static final ForgeConfigSpec.BooleanValue GIVE_MANUAL_ON_FIRST_JOIN = BUILDER
            .comment(
                    "When true, players automatically receive 1 Camping Manual the first time they join the world.",
                    "Disabled by default to preserve a Vanilla+ experience (craftable with book + stick + string)."
            )
            .define("giveManualOnFirstJoin", false);

    private static final ForgeConfigSpec.IntValue WOOD_HAMMER_DURABILITY;
    private static final ForgeConfigSpec.IntValue STONE_HAMMER_DURABILITY;
    private static final ForgeConfigSpec.IntValue IRON_HAMMER_DURABILITY;
    private static final ForgeConfigSpec.IntValue GOLDEN_HAMMER_DURABILITY;
    private static final ForgeConfigSpec.IntValue DIAMOND_HAMMER_DURABILITY;

    private static final ForgeConfigSpec.DoubleValue WOOD_HAMMER_SINGLE_HIT_CHANCE;
    private static final ForgeConfigSpec.DoubleValue STONE_HAMMER_SINGLE_HIT_CHANCE;
    private static final ForgeConfigSpec.DoubleValue IRON_HAMMER_SINGLE_HIT_CHANCE;
    private static final ForgeConfigSpec.DoubleValue GOLDEN_HAMMER_SINGLE_HIT_CHANCE;
    private static final ForgeConfigSpec.DoubleValue DIAMOND_HAMMER_SINGLE_HIT_CHANCE;

    static {
        BUILDER.push("hammers");
        WOOD_HAMMER_DURABILITY = BUILDER
                .comment("Durability of the Wooden Camping Hammer (pitchatent:camping_hammer).")
                .defineInRange("woodDurability", HammerTier.WOOD.getDefaultDurability(), 1, 8192);
        STONE_HAMMER_DURABILITY = BUILDER
                .comment("Durability of the Stone Camping Hammer.")
                .defineInRange("stoneDurability", HammerTier.STONE.getDefaultDurability(), 1, 8192);
        IRON_HAMMER_DURABILITY = BUILDER
                .comment("Durability of the Iron Camping Hammer.")
                .defineInRange("ironDurability", HammerTier.IRON.getDefaultDurability(), 1, 8192);
        GOLDEN_HAMMER_DURABILITY = BUILDER
                .comment("Durability of the Golden Camping Hammer.")
                .defineInRange("goldDurability", HammerTier.GOLD.getDefaultDurability(), 1, 8192);
        DIAMOND_HAMMER_DURABILITY = BUILDER
                .comment("Durability of the Diamond Camping Hammer.")
                .defineInRange("diamondDurability", HammerTier.DIAMOND.getDefaultDurability(), 1, 8192);

        WOOD_HAMMER_SINGLE_HIT_CHANCE = BUILDER
                .comment("Probability (0.0 to 1.0) that a Wooden Camping Hammer drives a stake/pole in a single hit.")
                .defineInRange("woodSingleHitChance", HammerTier.WOOD.getDefaultSingleHitChance(), 0.0D, 1.0D);
        STONE_HAMMER_SINGLE_HIT_CHANCE = BUILDER
                .comment("Probability (0.0 to 1.0) that a Stone Camping Hammer drives a stake/pole in a single hit.")
                .defineInRange("stoneSingleHitChance", HammerTier.STONE.getDefaultSingleHitChance(), 0.0D, 1.0D);
        IRON_HAMMER_SINGLE_HIT_CHANCE = BUILDER
                .comment("Probability (0.0 to 1.0) that an Iron Camping Hammer drives a stake/pole in a single hit.")
                .defineInRange("ironSingleHitChance", HammerTier.IRON.getDefaultSingleHitChance(), 0.0D, 1.0D);
        GOLDEN_HAMMER_SINGLE_HIT_CHANCE = BUILDER
                .comment("Probability (0.0 to 1.0) that a Golden Camping Hammer drives a stake/pole in a single hit.")
                .defineInRange("goldSingleHitChance", HammerTier.GOLD.getDefaultSingleHitChance(), 0.0D, 1.0D);
        DIAMOND_HAMMER_SINGLE_HIT_CHANCE = BUILDER
                .comment("Probability (0.0 to 1.0) that a Diamond Camping Hammer drives a stake/pole in a single hit.")
                .defineInRange("diamondSingleHitChance", HammerTier.DIAMOND.getDefaultSingleHitChance(), 0.0D, 1.0D);
        BUILDER.pop();
    }

    public static final ForgeConfigSpec SPEC = BUILDER.build();

    public static StringFallbackMode stringFallbackMode = StringFallbackMode.AUTO;
    public static boolean progressiveHammering = true;
    public static boolean giveManualOnFirstJoin = false;

    private static int woodHammerDurability = HammerTier.WOOD.getDefaultDurability();
    private static int stoneHammerDurability = HammerTier.STONE.getDefaultDurability();
    private static int ironHammerDurability = HammerTier.IRON.getDefaultDurability();
    private static int goldenHammerDurability = HammerTier.GOLD.getDefaultDurability();
    private static int diamondHammerDurability = HammerTier.DIAMOND.getDefaultDurability();

    private static double woodHammerSingleHitChance = HammerTier.WOOD.getDefaultSingleHitChance();
    private static double stoneHammerSingleHitChance = HammerTier.STONE.getDefaultSingleHitChance();
    private static double ironHammerSingleHitChance = HammerTier.IRON.getDefaultSingleHitChance();
    private static double goldenHammerSingleHitChance = HammerTier.GOLD.getDefaultSingleHitChance();
    private static double diamondHammerSingleHitChance = HammerTier.DIAMOND.getDefaultSingleHitChance();

    public static int getHammerDurability(HammerTier tier) {
        return switch (tier) {
            case WOOD -> woodHammerDurability;
            case STONE -> stoneHammerDurability;
            case IRON -> ironHammerDurability;
            case GOLD -> goldenHammerDurability;
            case DIAMOND -> diamondHammerDurability;
        };
    }

    public static double getHammerSingleHitChance(HammerTier tier) {
        return switch (tier) {
            case WOOD -> woodHammerSingleHitChance;
            case STONE -> stoneHammerSingleHitChance;
            case IRON -> ironHammerSingleHitChance;
            case GOLD -> goldenHammerSingleHitChance;
            case DIAMOND -> diamondHammerSingleHitChance;
        };
    }

    private static void bake() {
        stringFallbackMode = STRING_FALLBACK_MODE.get();
        progressiveHammering = PROGRESSIVE_HAMMERING.get();
        giveManualOnFirstJoin = GIVE_MANUAL_ON_FIRST_JOIN.get();

        woodHammerDurability = WOOD_HAMMER_DURABILITY.get();
        stoneHammerDurability = STONE_HAMMER_DURABILITY.get();
        ironHammerDurability = IRON_HAMMER_DURABILITY.get();
        goldenHammerDurability = GOLDEN_HAMMER_DURABILITY.get();
        diamondHammerDurability = DIAMOND_HAMMER_DURABILITY.get();

        woodHammerSingleHitChance = WOOD_HAMMER_SINGLE_HIT_CHANCE.get();
        stoneHammerSingleHitChance = STONE_HAMMER_SINGLE_HIT_CHANCE.get();
        ironHammerSingleHitChance = IRON_HAMMER_SINGLE_HIT_CHANCE.get();
        goldenHammerSingleHitChance = GOLDEN_HAMMER_SINGLE_HIT_CHANCE.get();
        diamondHammerSingleHitChance = DIAMOND_HAMMER_SINGLE_HIT_CHANCE.get();
    }

    private static void resetDefaults() {
        stringFallbackMode = StringFallbackMode.AUTO;
        progressiveHammering = true;
        giveManualOnFirstJoin = false;

        woodHammerDurability = HammerTier.WOOD.getDefaultDurability();
        stoneHammerDurability = HammerTier.STONE.getDefaultDurability();
        ironHammerDurability = HammerTier.IRON.getDefaultDurability();
        goldenHammerDurability = HammerTier.GOLD.getDefaultDurability();
        diamondHammerDurability = HammerTier.DIAMOND.getDefaultDurability();

        woodHammerSingleHitChance = HammerTier.WOOD.getDefaultSingleHitChance();
        stoneHammerSingleHitChance = HammerTier.STONE.getDefaultSingleHitChance();
        ironHammerSingleHitChance = HammerTier.IRON.getDefaultSingleHitChance();
        goldenHammerSingleHitChance = HammerTier.GOLD.getDefaultSingleHitChance();
        diamondHammerSingleHitChance = HammerTier.DIAMOND.getDefaultSingleHitChance();
    }

    @SubscribeEvent
    static void onLoading(final ModConfigEvent.Loading event) {
        if (event.getConfig().getSpec() == SPEC) {
            bake();
        }
    }

    @SubscribeEvent
    static void onReloading(final ModConfigEvent.Reloading event) {
        if (event.getConfig().getSpec() == SPEC) {
            bake();
        }
    }

    @SubscribeEvent
    static void onUnloading(final ModConfigEvent.Unloading event) {
        if (event.getConfig().getSpec() == SPEC) {
            resetDefaults();
        }
    }
}
