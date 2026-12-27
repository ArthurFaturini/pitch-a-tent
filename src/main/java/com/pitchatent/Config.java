package com.pitchatent;

import com.pitchatent.item.HammerTier;
import com.pitchatent.sleepingbag.SleepingBagRules;
import com.pitchatent.tent.HammeringRules;
import com.pitchatent.tent.ReverseDisassemblyRules;
import com.pitchatent.thermal.TentThermalRules;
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

    // Preserved top-level keys from v1.0 / v1.1 for full backwards compatibility with existing saves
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
                    "(configured under [hammering]).",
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

    private static final ForgeConfigSpec.IntValue SOFT_GROUND_MIN_HITS;
    private static final ForgeConfigSpec.IntValue SOFT_GROUND_MAX_HITS;
    private static final ForgeConfigSpec.IntValue HARD_GROUND_MIN_HITS;
    private static final ForgeConfigSpec.IntValue HARD_GROUND_MAX_HITS;
    private static final ForgeConfigSpec.IntValue DEFAULT_GROUND_MIN_HITS;
    private static final ForgeConfigSpec.IntValue DEFAULT_GROUND_MAX_HITS;
    private static final ForgeConfigSpec.BooleanValue CONSUME_HAMMER_DURABILITY;

    private static final ForgeConfigSpec.BooleanValue REQUIRE_HAMMER_TO_DISASSEMBLE;
    private static final ForgeConfigSpec.EnumValue<ReverseDisassemblyRules.DisassemblyMode> DISASSEMBLY_MODE;
    private static final ForgeConfigSpec.DoubleValue MAX_ROPE_STRETCH_DISTANCE;

    private static final ForgeConfigSpec.BooleanValue THERMAL_ENABLED;
    private static final ForgeConfigSpec.IntValue THERMAL_CAMPFIRE_SEARCH_RADIUS;
    private static final ForgeConfigSpec.DoubleValue THERMAL_INTENSITY_SCALE;

    private static final ForgeConfigSpec.EnumValue<SleepingBagRules.PlacementMode> SLEEPING_BAG_PLACEMENT_MODE;
    private static final ForgeConfigSpec.EnumValue<SleepingBagRules.RespawnMode> SLEEPING_BAG_RESPAWN_MODE;
    private static final ForgeConfigSpec.BooleanValue REST_REGEN_ENABLED;
    private static final ForgeConfigSpec.IntValue REST_REGEN_INTERVAL_TICKS;
    private static final ForgeConfigSpec.IntValue REST_REGEN_MIN_FOOD_LEVEL;
    private static final ForgeConfigSpec.DoubleValue INSULATED_SLEEPING_BAG_COLD_BONUS;
    private static final ForgeConfigSpec.DoubleValue THIRD_PARTY_SLEEPING_BAG_TENT_SYNERGY;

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

        BUILDER.push("hammering");
        SOFT_GROUND_MIN_HITS = BUILDER
                .comment("Minimum hits required on soft ground (#minecraft:mineable/shovel) when progressiveHammering is enabled.")
                .defineInRange("softGroundMinHits", 1, HammeringRules.MIN_ALLOWED_HITS, HammeringRules.MAX_ALLOWED_HITS);
        SOFT_GROUND_MAX_HITS = BUILDER
                .comment("Maximum hits required on soft ground (#minecraft:mineable/shovel). Safely normalized if min > max.")
                .defineInRange("softGroundMaxHits", 3, HammeringRules.MIN_ALLOWED_HITS, HammeringRules.MAX_ALLOWED_HITS);
        HARD_GROUND_MIN_HITS = BUILDER
                .comment("Minimum hits required on hard ground (#minecraft:mineable/pickaxe) when progressiveHammering is enabled.")
                .defineInRange("hardGroundMinHits", 2, HammeringRules.MIN_ALLOWED_HITS, HammeringRules.MAX_ALLOWED_HITS);
        HARD_GROUND_MAX_HITS = BUILDER
                .comment("Maximum hits required on hard ground (#minecraft:mineable/pickaxe). Safely normalized if min > max.")
                .defineInRange("hardGroundMaxHits", 4, HammeringRules.MIN_ALLOWED_HITS, HammeringRules.MAX_ALLOWED_HITS);
        DEFAULT_GROUND_MIN_HITS = BUILDER
                .comment("Minimum hits required on other solid blocks (neither shovel- nor pickaxe-mineable).")
                .defineInRange("defaultGroundMinHits", 2, HammeringRules.MIN_ALLOWED_HITS, HammeringRules.MAX_ALLOWED_HITS);
        DEFAULT_GROUND_MAX_HITS = BUILDER
                .comment("Maximum hits required on other solid blocks. Safely normalized if min > max.")
                .defineInRange("defaultGroundMaxHits", 3, HammeringRules.MIN_ALLOWED_HITS, HammeringRules.MAX_ALLOWED_HITS);
        CONSUME_HAMMER_DURABILITY = BUILDER
                .comment("When true (default), hammering stakes and poles consumes 1 hammer durability in Survival. Set false for unbreakable hammering.")
                .define("consumeHammerDurability", true);
        BUILDER.pop();

        BUILDER.push("tent");
        REQUIRE_HAMMER_TO_DISASSEMBLE = BUILDER
                .comment(
                        "When true (default), packing up a tent with Shift + Right-Click strictly requires a Camping Hammer.",
                        "When false, Shift + Right-Click with an empty main hand can also disassemble a tent",
                        "(if a Groundsheet is installed, the first Shift + Right-Click on any tent part removes only the Groundsheet)."
                )
                .define("requireHammerToDisassemble", true);
        DISASSEMBLY_MODE = BUILDER
                .comment(
                        "Controls how tents are packed up with Shift + Right-Click.",
                        "INSTANT = pack the entire tent in a single click (default).",
                        "REVERSE = step-by-step teardown in reverse order (groundsheet/lantern -> 4 corners -> tarp -> 5 ropes -> 2 poles -> 4 stakes)."
                )
                .defineEnum("disassemblyMode", ReverseDisassemblyRules.DisassemblyMode.INSTANT);
        BUILDER.pop();

        BUILDER.push("ropes");
        MAX_ROPE_STRETCH_DISTANCE = BUILDER
                .comment(
                        "Maximum distance in blocks a player can walk away from an anchor while stretching a tent rope before cancelling.",
                        "Minimum 6.0 guarantees comfortable diagonal traversal across the 5x4 tent footprint."
                )
                .defineInRange(
                        "maxRopeStretchDistance",
                        HammeringRules.DEFAULT_ROPE_STRETCH_DISTANCE,
                        HammeringRules.MIN_ROPE_STRETCH_DISTANCE,
                        HammeringRules.MAX_ROPE_STRETCH_DISTANCE
                );
        BUILDER.pop();

        BUILDER.push("thermal");
        THERMAL_ENABLED = BUILDER
                .comment(
                        "Enables Pitch A Tent's thermal microclimate engine for supported temperature mods.",
                        "Has zero gameplay effect and zero tick cost when no supported thermal mod is loaded."
                )
                .define("enabled", TentThermalRules.DEFAULT_ENABLED);
        THERMAL_CAMPFIRE_SEARCH_RADIUS = BUILDER
                .comment(
                        "Horizontal search radius in blocks measured outward from a complete tent's perimeter for lit Campfires and Soul Campfires (vertical scan is bounded to dy in [-2, +3]).",
                        "Only affects the interior when at least one tent door is OPEN or PARTIAL."
                )
                .defineInRange(
                        "campfireSearchRadius",
                        TentThermalRules.DEFAULT_CAMPFIRE_SEARCH_RADIUS,
                        TentThermalRules.MIN_CAMPFIRE_SEARCH_RADIUS,
                        TentThermalRules.MAX_CAMPFIRE_SEARCH_RADIUS
                );
        THERMAL_INTENSITY_SCALE = BUILDER
                .comment(
                        "Global intensity multiplier for tent thermal insulation, shade relief, lantern, and campfire effects.",
                        "Set to 0.0 to neutralize thermal effects."
                )
                .defineInRange(
                        "thermalIntensityScale",
                        TentThermalRules.DEFAULT_INTENSITY_SCALE,
                        TentThermalRules.MIN_INTENSITY_SCALE,
                        TentThermalRules.MAX_INTENSITY_SCALE
                );
        BUILDER.pop();

        BUILDER.push("sleeping_bags");
        SLEEPING_BAG_PLACEMENT_MODE = BUILDER
                .comment(
                        "Controls how sleeping bags are placed and packed.",
                        "TACTILE = place rolled (1x1), Right-Click to unroll (2x1), Shift+RMB empty-handed to roll back up then pick up (default).",
                        "INSTANT = place unrolled (2x1) immediately if space is valid; Shift+RMB empty-handed picks up directly."
                )
                .defineEnum("placementMode", SleepingBagRules.DEFAULT_PLACEMENT_MODE);
        SLEEPING_BAG_RESPAWN_MODE = BUILDER
                .comment(
                        "Controls how sleeping bags interact with the player's respawn point.",
                        "TEMPORARY_FALLBACK = sets the sleeping bag as a temporary respawn while placed; automatically restores your previous primary bed when rolled up, picked up, or broken (default).",
                        "NEVER_OVERRIDE = sleeping bags never modify the player's respawn point."
                )
                .defineEnum("respawnMode", SleepingBagRules.DEFAULT_RESPAWN_MODE);
        REST_REGEN_ENABLED = BUILDER
                .comment(
                        "When true (default), resting on a sleeping bag inside a complete tent gently restores health",
                        "without applying the Regeneration potion effect (requires no nearby monsters and enough food)."
                )
                .define("restRegenerationEnabled", SleepingBagRules.DEFAULT_REST_REGEN_ENABLED);
        REST_REGEN_INTERVAL_TICKS = BUILDER
                .comment("Ticks between each 0.5-heart rest heal inside a complete tent (20 ticks = 1 second, default 80 = 4s).")
                .defineInRange(
                        "restRegenerationIntervalTicks",
                        SleepingBagRules.DEFAULT_REST_REGEN_INTERVAL_TICKS,
                        SleepingBagRules.MIN_REST_REGEN_INTERVAL_TICKS,
                        SleepingBagRules.MAX_REST_REGEN_INTERVAL_TICKS
                );
        REST_REGEN_MIN_FOOD_LEVEL = BUILDER
                .comment("Minimum food level (0..20) required for gentle rest regeneration inside a complete tent.")
                .defineInRange(
                        "restRegenerationMinFoodLevel",
                        SleepingBagRules.DEFAULT_REST_REGEN_FOOD_LEVEL,
                        SleepingBagRules.MIN_REST_REGEN_FOOD_LEVEL,
                        SleepingBagRules.MAX_REST_REGEN_FOOD_LEVEL
                );
        INSULATED_SLEEPING_BAG_COLD_BONUS = BUILDER
                .comment(
                        "Cold insulation bonus granted while resting or sleeping in an Insulated Sleeping Bag.",
                        "Applied at full strength inside a complete tent and at reduced strength outdoors (scaled by [thermal].thermalIntensityScale)."
                )
                .defineInRange(
                        "insulatedColdBonus",
                        SleepingBagRules.DEFAULT_INSULATED_COLD_BONUS,
                        SleepingBagRules.MIN_INSULATED_COLD_BONUS,
                        SleepingBagRules.MAX_INSULATED_COLD_BONUS
                );
        THIRD_PARTY_SLEEPING_BAG_TENT_SYNERGY = BUILDER
                .comment(
                        "Extra cold insulation synergy granted when sleeping in a third-party #pitchatent:sleeping_bags block",
                        "(e.g. Comforts) inside a complete Pitch A Tent tent."
                )
                .defineInRange(
                        "thirdPartySleepingBagTentSynergy",
                        SleepingBagRules.DEFAULT_THIRD_PARTY_TENT_SYNERGY,
                        SleepingBagRules.MIN_THIRD_PARTY_TENT_SYNERGY,
                        SleepingBagRules.MAX_THIRD_PARTY_TENT_SYNERGY
                );
        BUILDER.pop();
    }

    public static final ForgeConfigSpec SPEC = BUILDER.build();

    public static StringFallbackMode stringFallbackMode = StringFallbackMode.AUTO;
    public static boolean progressiveHammering = true;
    public static boolean giveManualOnFirstJoin = false;

    public static int softGroundMinHits = 1;
    public static int softGroundMaxHits = 3;
    public static int hardGroundMinHits = 2;
    public static int hardGroundMaxHits = 4;
    public static int defaultGroundMinHits = 2;
    public static int defaultGroundMaxHits = 3;
    public static boolean consumeHammerDurability = true;

    public static boolean requireHammerToDisassemble = true;
    public static ReverseDisassemblyRules.DisassemblyMode disassemblyMode = ReverseDisassemblyRules.DisassemblyMode.INSTANT;
    public static double maxRopeStretchDistance = HammeringRules.DEFAULT_ROPE_STRETCH_DISTANCE;

    public static boolean thermalEnabled = TentThermalRules.DEFAULT_ENABLED;
    public static int thermalCampfireSearchRadius = TentThermalRules.DEFAULT_CAMPFIRE_SEARCH_RADIUS;
    public static double thermalIntensityScale = TentThermalRules.DEFAULT_INTENSITY_SCALE;

    public static SleepingBagRules.PlacementMode sleepingBagPlacementMode = SleepingBagRules.DEFAULT_PLACEMENT_MODE;
    public static SleepingBagRules.RespawnMode sleepingBagRespawnMode = SleepingBagRules.DEFAULT_RESPAWN_MODE;
    public static boolean restRegenerationEnabled = SleepingBagRules.DEFAULT_REST_REGEN_ENABLED;
    public static int restRegenerationIntervalTicks = SleepingBagRules.DEFAULT_REST_REGEN_INTERVAL_TICKS;
    public static int restRegenerationMinFoodLevel = SleepingBagRules.DEFAULT_REST_REGEN_FOOD_LEVEL;
    public static double insulatedSleepingBagColdBonus = SleepingBagRules.DEFAULT_INSULATED_COLD_BONUS;
    public static double thirdPartySleepingBagTentSynergy = SleepingBagRules.DEFAULT_THIRD_PARTY_TENT_SYNERGY;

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

        softGroundMinHits = SOFT_GROUND_MIN_HITS.get();
        softGroundMaxHits = SOFT_GROUND_MAX_HITS.get();
        hardGroundMinHits = HARD_GROUND_MIN_HITS.get();
        hardGroundMaxHits = HARD_GROUND_MAX_HITS.get();
        defaultGroundMinHits = DEFAULT_GROUND_MIN_HITS.get();
        defaultGroundMaxHits = DEFAULT_GROUND_MAX_HITS.get();
        consumeHammerDurability = CONSUME_HAMMER_DURABILITY.get();

        requireHammerToDisassemble = REQUIRE_HAMMER_TO_DISASSEMBLE.get();
        disassemblyMode = DISASSEMBLY_MODE.get();
        maxRopeStretchDistance = HammeringRules.clampRopeStretchDistance(MAX_ROPE_STRETCH_DISTANCE.get());

        thermalEnabled = THERMAL_ENABLED.get();
        thermalCampfireSearchRadius = TentThermalRules.clampCampfireSearchRadius(THERMAL_CAMPFIRE_SEARCH_RADIUS.get());
        thermalIntensityScale = TentThermalRules.clampIntensityScale(THERMAL_INTENSITY_SCALE.get());

        sleepingBagPlacementMode = SLEEPING_BAG_PLACEMENT_MODE.get();
        sleepingBagRespawnMode = SLEEPING_BAG_RESPAWN_MODE.get();
        restRegenerationEnabled = REST_REGEN_ENABLED.get();
        restRegenerationIntervalTicks = SleepingBagRules.clampRestRegenInterval(REST_REGEN_INTERVAL_TICKS.get());
        restRegenerationMinFoodLevel = SleepingBagRules.clampRestRegenMinFood(REST_REGEN_MIN_FOOD_LEVEL.get());
        insulatedSleepingBagColdBonus = SleepingBagRules.clampInsulatedColdBonus(INSULATED_SLEEPING_BAG_COLD_BONUS.get());
        thirdPartySleepingBagTentSynergy = SleepingBagRules.clampThirdPartyTentSynergy(THIRD_PARTY_SLEEPING_BAG_TENT_SYNERGY.get());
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

        softGroundMinHits = 1;
        softGroundMaxHits = 3;
        hardGroundMinHits = 2;
        hardGroundMaxHits = 4;
        defaultGroundMinHits = 2;
        defaultGroundMaxHits = 3;
        consumeHammerDurability = true;

        requireHammerToDisassemble = true;
        disassemblyMode = ReverseDisassemblyRules.DisassemblyMode.INSTANT;
        maxRopeStretchDistance = HammeringRules.DEFAULT_ROPE_STRETCH_DISTANCE;

        thermalEnabled = TentThermalRules.DEFAULT_ENABLED;
        thermalCampfireSearchRadius = TentThermalRules.DEFAULT_CAMPFIRE_SEARCH_RADIUS;
        thermalIntensityScale = TentThermalRules.DEFAULT_INTENSITY_SCALE;

        sleepingBagPlacementMode = SleepingBagRules.DEFAULT_PLACEMENT_MODE;
        sleepingBagRespawnMode = SleepingBagRules.DEFAULT_RESPAWN_MODE;
        restRegenerationEnabled = SleepingBagRules.DEFAULT_REST_REGEN_ENABLED;
        restRegenerationIntervalTicks = SleepingBagRules.DEFAULT_REST_REGEN_INTERVAL_TICKS;
        restRegenerationMinFoodLevel = SleepingBagRules.DEFAULT_REST_REGEN_FOOD_LEVEL;
        insulatedSleepingBagColdBonus = SleepingBagRules.DEFAULT_INSULATED_COLD_BONUS;
        thirdPartySleepingBagTentSynergy = SleepingBagRules.DEFAULT_THIRD_PARTY_TENT_SYNERGY;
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
