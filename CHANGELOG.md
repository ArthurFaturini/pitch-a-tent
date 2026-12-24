# Changelog

All notable changes to **Pitch A Tent** (Minecraft Forge 1.20.1) are documented in this file.

---

## [1.3.0] — 2026-12-24

### Added
- **Tent Thermal Microclimate Core (`[thermal]` config):** Added an on-demand, zero-tick-overhead thermal microclimate engine (`TentThermalRules`, `TentThermalProfile`, `TentThermalService`) that evaluates complete tent interiors from door states (`OPEN` / `PARTIAL` / `CLOSED`), installed Groundsheet, hanging ridge or floor-standing `Lantern` / `Soul Lantern`, and nearby lit `Campfire` / `Soul Campfire` (gated by door openness). Configurable via synced `pitchatent-server.toml` (`[thermal]`: `enabled`, `campfireSearchRadius`, `thermalIntensityScale`).
- **Cold Sweat Soft-Dependency Integration (`cold_sweat`):** Added classloading-isolated `ColdSweatCompat`, `TentTempModifier` (10-tick refresh), and pure-Java `ColdSweatThermalMapper` translating tent cold insulation, desert shade/ventilation, and active lantern/campfire deltas into Cold Sweat's MC temperature scale.
- **Tough As Nails Soft-Dependency Integration (`toughasnails`):** Added classloading-isolated `TanCompat` (registered via `FMLCommonSetupEvent#enqueueWork` with 10-tick per-player throttle cache and logout/shutdown cleanup) and pure-Java `TanThermalMapper` calibrated for TAN's discrete 5-level scale (`ICY`..`HOT`) without double-counting TAN's native campfire/lantern proximity modifier.
- **Legendary Survival Overhaul Soft-Dependency Integration (`legendarysurvivaloverhaul`):** Added classloading-isolated `LsoCompat` with a two-pass design — `TentLsoActiveModifier` (`ModifierBase`) for active lantern/campfire heating/cooling and `TentLsoModifier` (`DynamicModifierBase`) for passive shelter attenuation toward `NORMAL (20.0)` — plus positional `ThermometerItem` support and pure-Java `LsoThermalMapper`.
- **Automated Test Suite:** Added JUnit 5 test suites covering `TentThermalRules`, `ColdSweatThermalMapper`, `TanThermalMapper`, and `LsoThermalMapper` (56 tests total).

### Changed
- **Zero Hard Dependencies:** All three thermal mod integrations are `compileOnly` soft dependencies guarded by `ModList.get().isLoaded(...)` with zero runtime overhead or classloading when absent.

---

## [1.2.0] — 2026-12-23

### Added
- **Expanded Server Configuration (`pitchatent-server.toml`):** Added dedicated `[hammering]`, `[tent]`, and `[ropes]` sections while preserving full backwards compatibility with `v1.0`/`v1.1` top-level keys:
  - `[hammering]`: Configurable hit ranges (`softGroundMinHits`/`MaxHits`, `hardGroundMinHits`/`MaxHits`, `defaultGroundMinHits`/`MaxHits` with safe min/max normalization) and `consumeHammerDurability`.
  - `[tent]`: `requireHammerToDisassemble` toggle (optionally re-enabling empty-hand sneak disassembly while keeping Groundsheet-first removal) and `disassemblyMode` (`INSTANT` | `REVERSE`).
  - `[ropes]`: Configurable `maxRopeStretchDistance` (clamped safely with a `6.0`-block minimum).
- **Reverse Step-by-Step Disassembly (`disassemblyMode = REVERSE`):** Added an optional immersive teardown mode where `Shift + Right-Click` dismantles the tent in reverse order (`Groundsheet` / `Lantern` → 4 tensioned corners → `Canvas Tarp` → 5 ropes → 2 poles → 4 stakes), returning exact stored items (dyed tarp/groundsheet, exact rope items, lantern) at each step with `en_us` / `pt_br` feedback.
- **Automated Test Suite:** Added JUnit 5 test suites covering `HammeringRules`, sneak disassembly policy, and `ReverseDisassemblyRules`.

### Changed
- **Configurable Disassembly & Hammering Rules:** Progressive hammering hit ranges, durability consumption, rope stretch limit, and sneak disassembly requirements are now driven by synced server config (defaulting to `v1.1` behavior: `requireHammerToDisassemble = true`, `disassemblyMode = INSTANT`).

---

## [1.1.0] — 2026-12-23

### Added
- **5 Camping Hammer Tiers:** Added **Stone**, **Iron**, **Golden**, and **Diamond** Camping Hammers alongside the original Wooden Camping Hammer (`pitchatent:camping_hammer`, preserved for 100% v1.0 save compatibility). Higher tiers scale durability, anvil repair/enchanting (`Unbreaking` & `Mending`), and first-strike single-hit drive chance (up to 100% on Diamond).
- **Progressive Hammering:** Stakes and poles now require **1–3 hits** on soft ground (`#minecraft:mineable/shovel`) and **2–4 hits** on hard ground (`#minecraft:mineable/pickaxe`), featuring progressive visual sinking (`DRIVE_LEVEL` 0–3), ground-tinted disturbed soil rings (`BlockColor`, Embeddium + Oculus safe), block-matched impact sounds/particles, and subtle completion chimes.
- **Groundsheet (Floor Tarp):** Added optional dyeable interior floor tarp (`pitchatent:groundsheet`, crafted with `WSW`) in natural olive + all 16 Minecraft dye colors, with Recipe Book/JEI support, dye recoloring, and water cauldron washing. Rendered seamlessly via `TentCoreRenderer` with zero physical block conflicts so beds, chests, and lanterns work normally on top.
- **Guided Advancements Tree:** Added a dedicated `Pitch A Tent` Advancements tab with 7 progressive advancements (`root`, `gather_kit`, `pitch_first_tent`, `lay_groundsheet`, `hang_lantern`, `true_colors`, `diamond_hammer`) powered by a custom `pitchatent:tent_action` criterion trigger.
- **Standalone Camping Manual:** Added `pitchatent:camping_manual` (`book + stick + string`, zero external dependencies) opening a 9-page illustrated book screen (`book.png`) with live `en_us` / `pt_br` language switching, item icon headers with tooltips, and `Left`/`Right` keyboard navigation.
- **Synced Server Config Options:** Added `progressiveHammering`, per-tier hammer durability & single-hit chance settings, and `giveManualOnFirstJoin` (default `false`, with `PlayerPersisted` anti-duplication guard across reconnects, deaths, and End returns).
- **Automated Test Suite:** Added JUnit 5 tests covering Groundsheet NBT persistence/sync, cauldron washing, sneak disassembly policy, first-join manual persistence, and manual page overflow validation in `en_us` and `pt_br`.

### Changed
- **Hammer-Only Tent Disassembly:** `Shift + Right-Click` with an empty hand no longer disassembles the entire tent — disassembling now strictly requires any **Camping Hammer** (`MAIN_HAND`). `Shift + Right-Click` with an empty hand on a pole or sidewall of a completed tent removes only the installed Groundsheet (works even with an item in the offhand).
- **Cleaner Hammering Feedback:** Removed intermediate hit-count spam from the ActionBar in favor of diegetic visual sinking, sound, and particle feedback.

---

## [1.0.0] — 2026-12-22

### Added
- Initial release of **Pitch A Tent** for Minecraft Forge 1.20.1 (`[47,)`).
- Step-by-step tactile `5×4×3` A-Frame tent pitching: terrain validation, 4 corner stakes, 2 center poles, manual 5-rope 3D passing (`#forge:ropes` + configurable `minecraft:string` fallback), continuous 45° BER canvas draping, and corner tensioning.
- 16 dyeable `Canvas Tarp` colors via NBT, water cauldron washing, 3-state independent front/rear doors (`OPEN` / `PARTIAL` / `CLOSED`), ridge lantern support, calibrated crouch-entry collisions, full `en_us` / `pt_br` localization, and Recipe Book / JEI support.
