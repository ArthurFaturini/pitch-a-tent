package com.pitchatent.sleepingbag;

import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.function.IntUnaryOperator;

/**
 * Pure-Java ambient thought catalog and biome/context-aware selector for Cozy Rest Mode.
 * All 36 translation keys are verified against both {@code en_us.json} and {@code pt_br.json}
 * in headless JUnit 5 tests.
 */
public final class RestThoughtRules {
    public static final float COLD_BIOME_MAX_TEMP = 0.25F;
    public static final float HOT_BIOME_MIN_TEMP = 0.95F;

    public enum BiomeClimate {
        COLD,
        TEMPERATE,
        HOT
    }

    public static final List<String> RAIN_THOUGHTS = List.of(
            "thought.pitchatent.rain_1",
            "thought.pitchatent.rain_2",
            "thought.pitchatent.rain_3",
            "thought.pitchatent.rain_4",
            "thought.pitchatent.rain_5",
            "thought.pitchatent.rain_6"
    );

    public static final List<String> NIGHT_THOUGHTS = List.of(
            "thought.pitchatent.night_1",
            "thought.pitchatent.night_2",
            "thought.pitchatent.night_3",
            "thought.pitchatent.night_4",
            "thought.pitchatent.night_5",
            "thought.pitchatent.night_6"
    );

    public static final List<String> COLD_SHELTER_THOUGHTS = List.of(
            "thought.pitchatent.cold_1",
            "thought.pitchatent.cold_2",
            "thought.pitchatent.cold_3",
            "thought.pitchatent.cold_4",
            "thought.pitchatent.cold_5",
            "thought.pitchatent.cold_6"
    );

    public static final List<String> HOT_SHELTER_THOUGHTS = List.of(
            "thought.pitchatent.hot_1",
            "thought.pitchatent.hot_2",
            "thought.pitchatent.hot_3",
            "thought.pitchatent.hot_4",
            "thought.pitchatent.hot_5",
            "thought.pitchatent.hot_6"
    );

    public static final List<String> COZY_GENERAL_THOUGHTS = List.of(
            "thought.pitchatent.cozy_1",
            "thought.pitchatent.cozy_2",
            "thought.pitchatent.cozy_3",
            "thought.pitchatent.cozy_4",
            "thought.pitchatent.cozy_5",
            "thought.pitchatent.cozy_6"
    );

    public static final List<String> TRAVEL_THOUGHTS = List.of(
            "thought.pitchatent.travel_1",
            "thought.pitchatent.travel_2",
            "thought.pitchatent.travel_3",
            "thought.pitchatent.travel_4",
            "thought.pitchatent.travel_5",
            "thought.pitchatent.travel_6"
    );

    private static final List<String> ALL_THOUGHTS;

    static {
        List<String> combined = new ArrayList<>(36);
        combined.addAll(RAIN_THOUGHTS);
        combined.addAll(NIGHT_THOUGHTS);
        combined.addAll(COLD_SHELTER_THOUGHTS);
        combined.addAll(HOT_SHELTER_THOUGHTS);
        combined.addAll(COZY_GENERAL_THOUGHTS);
        combined.addAll(TRAVEL_THOUGHTS);
        ALL_THOUGHTS = Collections.unmodifiableList(combined);
    }

    private RestThoughtRules() {
    }

    public record ThoughtContext(
            boolean raining,
            boolean thundering,
            boolean nightTime,
            boolean insulatedBag,
            boolean hasGroundsheet,
            BiomeClimate climate
    ) {
        public ThoughtContext {
            climate = climate != null ? climate : BiomeClimate.TEMPERATE;
        }
    }

    public static BiomeClimate classifyBiomeTemperature(float baseTemperature) {
        if (!Float.isFinite(baseTemperature)) {
            return BiomeClimate.TEMPERATE;
        }
        if (baseTemperature <= COLD_BIOME_MAX_TEMP) {
            return BiomeClimate.COLD;
        }
        if (baseTemperature >= HOT_BIOME_MIN_TEMP) {
            return BiomeClimate.HOT;
        }
        return BiomeClimate.TEMPERATE;
    }

    public static List<String> allThoughtKeys() {
        return ALL_THOUGHTS;
    }

    /**
     * Builds the contextual candidate pool for the player's current weather, time,
     * biome climate, and shelter state. Cold-climate thoughts never appear in hot or
     * mild biomes, and hot-climate thoughts only appear in hot biomes.
     */
    public static List<String> buildCandidatePool(@Nullable ThoughtContext context) {
        if (context == null) {
            return COZY_GENERAL_THOUGHTS;
        }
        List<String> pool = new ArrayList<>(24);
        if (context.raining() || context.thundering()) {
            pool.addAll(RAIN_THOUGHTS);
        }
        if (context.nightTime()) {
            pool.addAll(NIGHT_THOUGHTS);
        }
        if (context.climate() == BiomeClimate.COLD) {
            pool.addAll(COLD_SHELTER_THOUGHTS);
        } else if (context.climate() == BiomeClimate.HOT) {
            pool.addAll(HOT_SHELTER_THOUGHTS);
        }
        pool.addAll(COZY_GENERAL_THOUGHTS);
        pool.addAll(TRAVEL_THOUGHTS);
        return Collections.unmodifiableList(pool);
    }

    /**
     * Picks the next ambient thought key from the contextual pool without repeating
     * {@code lastKey} back-to-back whenever more than one candidate is available.
     */
    public static String pickNextKey(
            @Nullable ThoughtContext context,
            @Nullable String lastKey,
            IntUnaryOperator randomBound
    ) {
        List<String> pool = buildCandidatePool(context);
        if (pool.isEmpty()) {
            return COZY_GENERAL_THOUGHTS.get(0);
        }
        List<String> filtered = pool;
        if (lastKey != null && pool.size() > 1) {
            List<String> withoutLast = new ArrayList<>(pool.size());
            for (String key : pool) {
                if (!key.equals(lastKey)) {
                    withoutLast.add(key);
                }
            }
            if (!withoutLast.isEmpty()) {
                filtered = withoutLast;
            }
        }
        int bound = filtered.size();
        int rawIndex = randomBound != null ? randomBound.applyAsInt(bound) : 0;
        int index = Math.floorMod(rawIndex, bound);
        return filtered.get(index);
    }
}
