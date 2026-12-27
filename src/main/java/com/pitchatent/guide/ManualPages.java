package com.pitchatent.guide;

import java.util.List;

/**
 * Pure metadata definition of the 10 standalone Camping Manual pages.
 * Keeps translation keys and item icon IDs decoupled from client GUI classes so
 * layout/localization constraints can be verified by headless JUnit 5 tests.
 */
public final class ManualPages {
    public static final int BOOK_WIDTH = 192;
    public static final int BOOK_HEIGHT = 192;
    public static final int TEXT_MAX_WIDTH = 114;
    public static final int MAX_BODY_LINES = 10;

    public record PageSpec(String id, String titleKey, String bodyKey, List<String> iconItemIds) {
    }

    public static final List<PageSpec> PAGES = List.of(
            new PageSpec(
                    "cover",
                    "manual.pitchatent.page.cover.title",
                    "manual.pitchatent.page.cover.body",
                    List.of("pitchatent:camping_hammer", "pitchatent:tent_stake", "pitchatent:tent_pole", "pitchatent:canvas_tarp")
            ),
            new PageSpec(
                    "materials",
                    "manual.pitchatent.page.materials.title",
                    "manual.pitchatent.page.materials.body",
                    List.of("pitchatent:tent_stake", "pitchatent:tent_pole", "minecraft:string", "pitchatent:canvas_tarp")
            ),
            new PageSpec(
                    "stakes",
                    "manual.pitchatent.page.stakes.title",
                    "manual.pitchatent.page.stakes.body",
                    List.of("pitchatent:tent_stake", "pitchatent:camping_hammer")
            ),
            new PageSpec(
                    "hammers",
                    "manual.pitchatent.page.hammers.title",
                    "manual.pitchatent.page.hammers.body",
                    List.of(
                            "pitchatent:camping_hammer",
                            "pitchatent:stone_camping_hammer",
                            "pitchatent:iron_camping_hammer",
                            "pitchatent:golden_camping_hammer",
                            "pitchatent:diamond_camping_hammer"
                    )
            ),
            new PageSpec(
                    "poles_ropes",
                    "manual.pitchatent.page.poles_ropes.title",
                    "manual.pitchatent.page.poles_ropes.body",
                    List.of("pitchatent:tent_pole", "minecraft:string", "pitchatent:tent_stake")
            ),
            new PageSpec(
                    "canvas_colors",
                    "manual.pitchatent.page.canvas_colors.title",
                    "manual.pitchatent.page.canvas_colors.body",
                    List.of("pitchatent:canvas_tarp", "minecraft:red_dye", "minecraft:cauldron")
            ),
            new PageSpec(
                    "doors_lantern",
                    "manual.pitchatent.page.doors_lantern.title",
                    "manual.pitchatent.page.doors_lantern.body",
                    List.of("minecraft:lantern", "minecraft:soul_lantern", "minecraft:red_bed")
            ),
            new PageSpec(
                    "groundsheet",
                    "manual.pitchatent.page.groundsheet.title",
                    "manual.pitchatent.page.groundsheet.body",
                    List.of("pitchatent:groundsheet", "minecraft:chest", "minecraft:cauldron")
            ),
            new PageSpec(
                    "sleeping_bags",
                    "manual.pitchatent.page.sleeping_bags.title",
                    "manual.pitchatent.page.sleeping_bags.body",
                    List.of("pitchatent:sleeping_bag", "pitchatent:insulated_sleeping_bag", "minecraft:feather")
            ),
            new PageSpec(
                    "disassembly",
                    "manual.pitchatent.page.disassembly.title",
                    "manual.pitchatent.page.disassembly.body",
                    List.of("pitchatent:iron_camping_hammer", "pitchatent:canvas_tarp", "pitchatent:groundsheet")
            )
    );

    private ManualPages() {
    }
}
