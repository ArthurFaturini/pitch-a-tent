# Pitch A Tent — Roadmap

A Vanilla+ camping mod for **Minecraft Forge 1.20.1** focused on tactile, step-by-step tent assembly, realistic mechanics, and high customizability.

---

## Completed Milestones

### v1.0.0 — Core A-Frame Tent Release
- **Foundation:** Mod identity (`pitchatent`), creative tab, base items (`camping_hammer`, `tent_stake`, `tent_pole`, `canvas_tarp`), 16×16 textures, recipes, `en_us` / `pt_br` localization, and server-synced rope config (`#forge:ropes` + string fallback).
- **Tactile Pitching:** `5×4×3` A-Frame footprint with terrain validation, single-entity persistence (`TentCoreBlockEntity`), 4 corner stakes, 2 center poles, manual 5-rope passing with 3D BER rendering, canvas draping, corner-by-corner tensioning, and safe disassembly returning exact items.
- **Visuals, Collisions & Doors:** Continuous 45° BER canvas with 1:1 world UVs, hems, grommets, 256-block view distance, pixel-calibrated crouch-entry `VoxelShape`s, ridge lantern support, 16 `DyeColor` variants via NBT + cauldron washing, and independent 3-state front/back doors (`OPEN` → `PARTIAL` → `CLOSED`).
- **Release Readiness:** Full Dedicated Server safety QA, Recipe Book advancements, MIT open-source setup, and v1.0.0 release build.

### v1.1.0 — Tactile Immersion & In-Game Guide
- **Progressive Hammering:** Stakes and poles require 1–3 hits on soft ground (`#minecraft:mineable/shovel`) and 2–4 hits on hard ground (`#minecraft:mineable/pickaxe`), with progressive visual sinking, ground-tinted soil base (`BlockColor`, Embeddium + Oculus safe), and particles/sounds matching the block below.
- **Hammer Tiers:** Wood (`camping_hammer`), Stone, Iron, Gold, and Diamond hammers scaling durability, anvil repair/enchanting (`Unbreaking`/`Mending`), and single-hit drive chance (all configurable via synced server config).
- **Groundsheet (Floor Tarp):** Optional dyeable 16-color interior floor tarp rendered via BER (zero physical block conflict with beds, chests, or lanterns), with cauldron washing, hammer-only tent disassembly, and empty-hand `Shift + Right-Click` removal on poles/sidewalls.
- **In-Game Guide:** Guided `Pitch A Tent` Advancements tab (7 advancements with custom `pitchatent:tent_action` trigger) + standalone, zero-dependency 9-page **Camping Manual** book screen (live `en_us` / `pt_br` switching, item icons, keyboard navigation, and optional `giveManualOnFirstJoin` server config).

### v1.2.0 — Advanced Customization & Configs
- **Expanded Server Configs:** Server-synced configuration exposing progressive hammering hit ranges (soft/hard/default ground), hammer durability consumption toggle, hammer-required disassembly toggle, and max rope stretch distance.
- **Configurable Disassembly Mode:** `INSTANT` (quick `Shift + Right-Click` with hammer, default) vs. `REVERSE` (step-by-step teardown in physical order — groundsheet, hanging ridge lantern, 4 corner tensions, canvas tarp, 5 ropes, 2 poles, and 4 stakes — with selective durability on hammered parts and resumable partial disassembly).

### v1.3.0 — Thermal & Survival Mod Compatibility
- **Thermal Microclimate Engine (`[thermal]` config):** Pure on-demand shelter calculation factoring door states (`OPEN` / `PARTIAL` / `CLOSED`), installed Groundsheet, hanging ridge or floor-standing `Lantern` / `Soul Lantern`, and nearby lit `Campfire` / `Soul Campfire` with synced server config (`enabled`, `campfireSearchRadius`, `thermalIntensityScale`).
- **Soft-Dependency Integrations:** Classloading-isolated, zero-hard-dependency adapters for **Cold Sweat**, **Tough As Nails**, and **Legendary Survival Overhaul** (including LSO `ThermometerItem` support) backed by pure-Java JUnit 5 mapper test suites.

---

## Planned Versions

### v2.0 — New Tent Models
- **Compact Tent (`3×2`):** Lightweight, fast-assembly shelter for emergency overnight stops.
- **Expedition / Canadian Tent:** Higher ridge/sidewalls allowing players to stand and walk upright indoors.

### v2.1 — Sleeping Bags & Camp Furnishings
- **Sleeping Bags:** Portable mod-native sleeping bags designed for tent use without overriding the player's primary respawn point.
- **Camp Furnishings:** Compact, realistic in-tent versions of vanilla utility blocks (e.g., folding Crafting Table, low supply Chest/Barrel) that fit inside the tent without clipping through the angled canvas.

---

## Backlog / Future Ideas

### v2.2 — Banner Patterns & Data-Driven Tents
- Loom / banner-style decorative patterns stamped onto tent canvases.
- Data-driven `TentType` definitions allowing players and modpack creators to import custom tent models and textures via Datapacks + Resource Packs.

### v2.3 — Climate Wear & Sewing Patches
- Optional (configurable) tent durability degrading faster during rain/storms, creating visual tears that leak rain indoors.
- Patching mechanics using needle, thread, and colored cloth/wool — rendering visible colored patches on the canvas.

### v3.0 — First-Person Cinematics
- First-person procedural animations for tying knots on stakes/poles, tensioning corners, and sewing patches.

### Platform Support
- **NeoForge 1.21.1 Port:** Dedicated version branch once the core 1.20.1 feature set stabilizes.
