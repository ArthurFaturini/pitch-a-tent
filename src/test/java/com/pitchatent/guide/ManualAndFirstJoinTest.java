package com.pitchatent.guide;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.pitchatent.advancement.TentActionTrigger;
import net.minecraft.nbt.CompoundTag;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class ManualAndFirstJoinTest {

    private static final Path EN_US = Path.of("src/main/resources/assets/pitchatent/lang/en_us.json");
    private static final Path PT_BR = Path.of("src/main/resources/assets/pitchatent/lang/pt_br.json");

    @Test
    void firstJoinGuardRespectsConfigAndPreventsDuplicatesAcrossReconnectAndClone() {
        CompoundTag persistentData = new CompoundTag();

        // Disabled by default (false): must not grant and must not mark flag
        assertFalse(ManualFirstJoinHelper.shouldGrantAndMark(persistentData, false));
        assertFalse(ManualFirstJoinHelper.hasReceivedManual(persistentData));

        // Enabled: grants exactly once and persists flag inside PlayerPersisted
        assertTrue(ManualFirstJoinHelper.shouldGrantAndMark(persistentData, true));
        assertTrue(ManualFirstJoinHelper.hasReceivedManual(persistentData));

        // Reconnect: never duplicates
        assertFalse(ManualFirstJoinHelper.shouldGrantAndMark(persistentData, true));

        // PlayerEvent.Clone (respawn after death or End return): preserves persisted flag
        CompoundTag clonedData = new CompoundTag();
        ManualFirstJoinHelper.copyPersistedFlag(persistentData, clonedData);
        assertTrue(ManualFirstJoinHelper.hasReceivedManual(clonedData));
        assertFalse(ManualFirstJoinHelper.shouldGrantAndMark(clonedData, true));

        // Cloning a player who never received the manual leaves the clone eligible
        CompoundTag freshOriginal = new CompoundTag();
        CompoundTag freshClone = new CompoundTag();
        ManualFirstJoinHelper.copyPersistedFlag(freshOriginal, freshClone);
        assertFalse(ManualFirstJoinHelper.hasReceivedManual(freshClone));
        assertTrue(ManualFirstJoinHelper.shouldGrantAndMark(freshClone, true));
    }

    @Test
    void manualPagesAreWellFormedAndCompleteInBothLanguagesWithoutOverflow() throws IOException {
        JsonObject enUs = loadLang(EN_US);
        JsonObject ptBr = loadLang(PT_BR);

        assertEquals(10, ManualPages.PAGES.size(), "Expected 10 manual pages");

        // Core item, tooltip, indicator, UI, and advancement translation keys
        List<String> requiredKeys = List.of(
                "item.pitchatent.camping_manual",
                "tooltip.pitchatent.camping_manual",
                "item.pitchatent.sleeping_bag",
                "item.pitchatent.insulated_sleeping_bag",
                "tooltip.pitchatent.sleeping_bag",
                "tooltip.pitchatent.insulated_sleeping_bag",
                "gui.pitchatent.rest.get_up",
                "gui.pitchatent.rest.sleep_until_dawn",
                "manual.pitchatent.page_indicator",
                "advancement.pitchatent.root.title",
                "advancement.pitchatent.root.description",
                "advancement.pitchatent.gather_kit.title",
                "advancement.pitchatent.gather_kit.description",
                "advancement.pitchatent.pitch_first_tent.title",
                "advancement.pitchatent.pitch_first_tent.description",
                "advancement.pitchatent.lay_groundsheet.title",
                "advancement.pitchatent.lay_groundsheet.description",
                "advancement.pitchatent.hang_lantern.title",
                "advancement.pitchatent.hang_lantern.description",
                "advancement.pitchatent.true_colors.title",
                "advancement.pitchatent.true_colors.description",
                "advancement.pitchatent.diamond_hammer.title",
                "advancement.pitchatent.diamond_hammer.description",
                "advancement.pitchatent.roll_out_camp.title",
                "advancement.pitchatent.roll_out_camp.description",
                "advancement.pitchatent.cozy_rest.title",
                "advancement.pitchatent.cozy_rest.description",
                "advancement.pitchatent.insulated_comfort.title",
                "advancement.pitchatent.insulated_comfort.description"
        );
        for (String key : requiredKeys) {
            assertNonBlankKey(enUs, key, "en_us");
            assertNonBlankKey(ptBr, key, "pt_br");
        }

        Set<String> seenIds = new HashSet<>();
        for (ManualPages.PageSpec page : ManualPages.PAGES) {
            assertTrue(seenIds.add(page.id()), "Duplicate page id: " + page.id());
            assertFalse(page.iconItemIds().isEmpty(), "Page must have at least 1 icon: " + page.id());
            assertTrue(page.iconItemIds().size() <= 5, "Too many icons for 114px header on page: " + page.id());

            for (String langName : List.of("en_us", "pt_br")) {
                JsonObject lang = langName.equals("en_us") ? enUs : ptBr;
                String title = assertNonBlankKey(lang, page.titleKey(), langName);
                String body = assertNonBlankKey(lang, page.bodyKey(), langName);

                int titlePx = estimatePixelWidth(title, true);
                assertTrue(
                        titlePx <= ManualPages.TEXT_MAX_WIDTH + 6,
                        langName + " title too wide (" + titlePx + "px) on page " + page.id() + ": " + title
                );

                int wrappedLines = estimateWrappedLines(body, ManualPages.TEXT_MAX_WIDTH);
                assertTrue(
                        wrappedLines <= ManualPages.MAX_BODY_LINES,
                        langName + " body wraps to " + wrappedLines + " lines (max " + ManualPages.MAX_BODY_LINES
                                + ") on page " + page.id() + ": " + body
                );
            }
        }
    }

    @Test
    void tentActionTriggerActionsRoundTripCleanly() {
        for (TentActionTrigger.Action action : TentActionTrigger.Action.values()) {
            assertEquals(action, TentActionTrigger.Action.fromSerializedName(action.getSerializedName()));
        }
        assertNull(TentActionTrigger.Action.fromSerializedName("nonexistent_action"));
    }

    private static JsonObject loadLang(Path path) throws IOException {
        String content = Files.readString(path, StandardCharsets.UTF_8);
        return JsonParser.parseString(content).getAsJsonObject();
    }

    private static String assertNonBlankKey(JsonObject lang, String key, String langName) {
        assertTrue(lang.has(key), "Missing key '" + key + "' in " + langName);
        String value = lang.get(key).getAsString();
        assertFalse(value.isBlank(), "Blank value for key '" + key + "' in " + langName);
        return value;
    }

    /**
     * Conservative Minecraft default-font glyph width estimator (in pixels) used to catch
     * text overflow in headless unit tests across both en_us and pt_br.
     */
    private static int charWidth(char c, boolean bold) {
        int base = switch (c) {
            case 'i', 'l', '!', '.', ',', ':', ';', '|', '\'' -> 2;
            case 'í', 'ì', 't', 'I', '[', ']', ' ' -> 4;
            case 'f', 'k', '(', ')', '{', '}', '<', '>' -> 5;
            default -> 6;
        };
        return bold ? base + 1 : base;
    }

    private static int estimatePixelWidth(String text, boolean bold) {
        int width = 0;
        for (int i = 0; i < text.length(); i++) {
            width += charWidth(text.charAt(i), bold);
        }
        return width;
    }

    private static int estimateWrappedLines(String text, int maxWidth) {
        int totalLines = 0;
        for (String paragraph : text.split("\n", -1)) {
            if (paragraph.isEmpty()) {
                totalLines++;
                continue;
            }
            int currentWidth = 0;
            int linesInParagraph = 1;
            for (String word : paragraph.split(" ")) {
                int wordWidth = estimatePixelWidth(word, false);
                int spaceWidth = currentWidth == 0 ? 0 : charWidth(' ', false);
                if (currentWidth + spaceWidth + wordWidth > maxWidth && currentWidth > 0) {
                    linesInParagraph++;
                    currentWidth = wordWidth;
                } else {
                    currentWidth += spaceWidth + wordWidth;
                }
            }
            totalLines += linesInParagraph;
        }
        return totalLines;
    }
}
