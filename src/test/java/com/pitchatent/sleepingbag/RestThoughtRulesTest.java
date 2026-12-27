package com.pitchatent.sleepingbag;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class RestThoughtRulesTest {
    private static final Path EN_US = Path.of("src/main/resources/assets/pitchatent/lang/en_us.json");
    private static final Path PT_BR = Path.of("src/main/resources/assets/pitchatent/lang/pt_br.json");

    @Test
    void biomeTemperatureClassificationDistinguishesColdTemperateAndHot() {
        assertEquals(RestThoughtRules.BiomeClimate.COLD, RestThoughtRules.classifyBiomeTemperature(-0.5F));
        assertEquals(RestThoughtRules.BiomeClimate.COLD, RestThoughtRules.classifyBiomeTemperature(0.0F));
        assertEquals(RestThoughtRules.BiomeClimate.COLD, RestThoughtRules.classifyBiomeTemperature(0.25F));
        assertEquals(RestThoughtRules.BiomeClimate.TEMPERATE, RestThoughtRules.classifyBiomeTemperature(0.7F));
        assertEquals(RestThoughtRules.BiomeClimate.TEMPERATE, RestThoughtRules.classifyBiomeTemperature(0.8F));
        assertEquals(RestThoughtRules.BiomeClimate.HOT, RestThoughtRules.classifyBiomeTemperature(0.95F));
        assertEquals(RestThoughtRules.BiomeClimate.HOT, RestThoughtRules.classifyBiomeTemperature(2.0F));
        assertEquals(RestThoughtRules.BiomeClimate.TEMPERATE, RestThoughtRules.classifyBiomeTemperature(Float.NaN));
    }

    @Test
    void contextualPoolsRespectBiomeClimateWeatherAndNight() {
        List<String> desertDay = RestThoughtRules.buildCandidatePool(
                new RestThoughtRules.ThoughtContext(false, false, false, true, true, RestThoughtRules.BiomeClimate.HOT)
        );
        assertTrue(desertDay.containsAll(RestThoughtRules.HOT_SHELTER_THOUGHTS));
        assertTrue(desertDay.containsAll(RestThoughtRules.COZY_GENERAL_THOUGHTS));
        assertTrue(desertDay.containsAll(RestThoughtRules.TRAVEL_THOUGHTS));
        assertTrue(desertDay.stream().noneMatch(RestThoughtRules.COLD_SHELTER_THOUGHTS::contains),
                "Cold thoughts must never appear in hot biomes");
        assertTrue(desertDay.stream().noneMatch(RestThoughtRules.RAIN_THOUGHTS::contains));

        List<String> snowyNight = RestThoughtRules.buildCandidatePool(
                new RestThoughtRules.ThoughtContext(false, false, true, true, true, RestThoughtRules.BiomeClimate.COLD)
        );
        assertTrue(snowyNight.containsAll(RestThoughtRules.COLD_SHELTER_THOUGHTS));
        assertTrue(snowyNight.containsAll(RestThoughtRules.NIGHT_THOUGHTS));
        assertTrue(snowyNight.stream().noneMatch(RestThoughtRules.HOT_SHELTER_THOUGHTS::contains),
                "Hot thoughts must never appear in cold biomes");

        List<String> rainyTemperate = RestThoughtRules.buildCandidatePool(
                new RestThoughtRules.ThoughtContext(true, false, false, false, false, RestThoughtRules.BiomeClimate.TEMPERATE)
        );
        assertTrue(rainyTemperate.containsAll(RestThoughtRules.RAIN_THOUGHTS));
        assertTrue(rainyTemperate.stream().noneMatch(RestThoughtRules.COLD_SHELTER_THOUGHTS::contains));
        assertTrue(rainyTemperate.stream().noneMatch(RestThoughtRules.HOT_SHELTER_THOUGHTS::contains));
    }

    @Test
    void pickNextKeyNeverRepeatsLastThoughtBackToBack() {
        RestThoughtRules.ThoughtContext ctx = new RestThoughtRules.ThoughtContext(
                true, false, false, false, false, RestThoughtRules.BiomeClimate.TEMPERATE
        );
        String first = RestThoughtRules.pickNextKey(ctx, null, bound -> 0);
        String second = RestThoughtRules.pickNextKey(ctx, first, bound -> 0);
        assertNotEquals(first, second);
    }

    @Test
    void allThirtySixAmbientThoughtsExistInEnglishAndBrazilianPortuguese() throws IOException {
        JsonObject enUs = JsonParser.parseString(Files.readString(EN_US, StandardCharsets.UTF_8)).getAsJsonObject();
        JsonObject ptBr = JsonParser.parseString(Files.readString(PT_BR, StandardCharsets.UTF_8)).getAsJsonObject();

        List<String> all = RestThoughtRules.allThoughtKeys();
        assertEquals(36, all.size());
        for (String key : all) {
            assertTrue(enUs.has(key), "Missing thought key in en_us.json: " + key);
            assertFalse(enUs.get(key).getAsString().isBlank(), "Blank en_us thought: " + key);
            assertTrue(ptBr.has(key), "Missing thought key in pt_br.json: " + key);
            assertFalse(ptBr.get(key).getAsString().isBlank(), "Blank pt_br thought: " + key);
        }
    }
}
