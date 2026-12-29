# Pitch A Tent — Roadmap

A Vanilla+ camping mod for **Minecraft Forge 1.20.1** focused on tactile, step-by-step tent assembly, realistic mechanics, and high customizability.

> **Versioning Policy:** Patch (`1.x.Y`) for fixes and visual/balance polish; Minor (`1.X.0`) for new backwards-compatible features and content; Major (`2.0.0+`) reserved for structural overhauls or high-impact leaps such as first-person 3D animations.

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

### v1.4.0 — Sleeping Bags & Rest Immersion
- **Two Sleeping Bag Tiers:** Basic Sleeping Bag (`pitchatent:sleeping_bag`) and Insulated Sleeping Bag (`pitchatent:insulated_sleeping_bag`) in natural olive + 16 `DyeColor` variants with wool crafting, dye recoloring, color-preserving upgrade crafting, and cauldron washing.
- **Tactile & Instant Placement (`[sleeping_bags].placementMode`):** Place rolled (`1×1`) and right-click to unroll (`2×1`), with a server config toggle for instant 1-click placement/pickup.
- **In-Tent Rest Mode:** Lying down inside a complete tent enters a cozy rest mode with contextual ambient thoughts, a subtle heart-timer for gentle health regeneration, chat/HUD access, and the choice to **Sleep until dawn** (at night/storms) or **Stand up**.
- **Temporary Respawn with Fallback & Wall Protection:** Temporary sleeping bag respawn that automatically restores the player's previous primary bed upon pack-up or break (`TEMPORARY_FALLBACK` | `NEVER_OVERRIDE`), plus melee protection across complete tent walls and closed doors.
- **Thermal Synergy & Third-Party Tag:** Cold-weather insulation bonus for Insulated Sleeping Bags across **Cold Sweat**, **Tough As Nails**, and **Legendary Survival Overhaul**, plus the `#pitchatent:sleeping_bags` block tag granting in-tent thermal synergy to sleeping bags from other mods (e.g., *Comforts*).

### v1.4.1 — Hotfix (Forge 1.20.1 Compatibility)
- **Forge 47.1.0+ Compatibility:** Lowered the Forge compilation baseline to `47.1.0`, aligned `forge_version_range` to `[47.1.0,)`, and replaced `EventPriority.MONITOR` with `EventPriority.LOWEST` in `TentInteractionEvents` to prevent startup/runtime crashes on Forge `47.1.x`–`47.4.15` modpacks.

---

## Planned Versions

### v1.4.2 — Hotfix (Tent Hitbox & Multiplayer Rest Polish)
- **Tent Hitbox Refinement:** Fix rain leaking through the tent interior, skeleton arrows passing through tent geometry, and Creeper line-of-sight/detection through tent walls.
- **Multiplayer Rest Nametag Fix:** Fix the player's nametag rendering tilted while lying in In-Tent Rest Mode in multiplayer.

### v1.5 — New Tent Models
- **Expanded Tent Catalog:** Refactored `TentType` architecture introducing multiple distinct tent silhouettes (e.g., `3×2` Compact Tent, stand-up Expedition/Canadian Tent, Lean-To, Tipi, and Sunshade Canopy), each with tailored pitching steps and thermal profiles.

### v1.6 — Camp Furnishings
- **Camp Furnishings:** Compact, realistic in-tent versions of vanilla utility blocks (e.g., folding Crafting Table, low supply Chest/Barrel) that fit inside tents without clipping through angled canvases.

---

## Backlog / Future Ideas

### v1.7 — Banner Patterns & Data-Driven Tents
- Loom / banner-style decorative patterns stamped onto tent canvases.
- Data-driven `TentType` definitions allowing players and modpack creators to import custom tent models and textures via Datapacks + Resource Packs.

### v1.8 — Climate Wear & Sewing Patches
- Optional (configurable) tent durability degrading faster during rain/storms, creating visual tears that leak rain indoors.
- Patching mechanics using needle, thread, and colored cloth/wool — rendering visible colored patches on the canvas.

### v2.0 — First-Person Cinematics
- First-person procedural 3D animations for tying knots on stakes/poles, tensioning corners, and sewing patches.

### Platform Support
- **NeoForge 1.21.1 Port:** Dedicated version branch once the core 1.20.1 feature set stabilizes.