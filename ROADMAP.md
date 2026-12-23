# Pitch A Tent — Roadmap

A Vanilla+ camping mod for **Minecraft Forge 1.20.1** focused on tactile, step-by-step tent assembly, realistic mechanics, and high customizability.

---

## Completed Phases (v1.0 Core)

### Phase 0 — Foundation
- Mod identity (`pitchatent`), creative tab, 4 base items (`camping_hammer`, `tent_stake`, `tent_pole`, `canvas_tarp`), 16×16 textures, recipes, `en_us` / `pt_br` localization, and rope config.

### Phase 1 — Structure, Ropes & Canvas
- `TentType` and `TentGeometry` (`5×4×3` A-frame footprint) with terrain validation.
- Single-entity-per-tent persistence (`TentCoreBlockEntity`).
- Stake and pole placement, manual 5-rope passing while walking, 3D rope rendering, canvas placement, corner-by-corner tensioning, and safe disassembly returning exact items.

### Phase 2 — Tactile Polish & Edge Cases
- Custom sound feedback, block/terrain blockage particles, localized ActionBar prompts, hammer durability, ridge lantern support, and protection against explosions, pistons, and full inventories.

### Phase 3 — Visuals & Calibrated Collisions
- Continuous 45° canvas rendering via `TentCoreRenderer` (BER) to eliminate AO/Z-fighting issues.
- Thin angled stakes and uniform poles with iron caps.
- Pixel-calibrated `VoxelShape` collisions: crouch (`Shift`) to enter cleanly, zero head clipping through the canvas, and unobstructed walking around the exterior.

### Phase 4 — Colors & Interactive Doors
- 16 `DyeColor` variants via NBT (colored wool crafting visible in Recipe Book/JEI, dye recoloring, creative tab variants, and cauldron water washing).
- Two-layer `canvas_tarp` item icon (tintable cloth + fixed leather straps).
- Independent front and back tent doors with 3 states (`OPEN` → `PARTIAL` → `CLOSED`) and dynamic collision.

### Phase 5 — Canvas Polish & Render Distance
- Seamless low-contrast woven `canvas_base.png` with pixel-consistent UVs (16 px/block), ridge reinforcement seam, hems, and corner grommets.
- Extended BER view distance (`256` blocks) and expanded `AABB` render bounding box to prevent distant disappearing or frustum culling.

---

## Current Milestone — v1.0 Release
- [x] Full code & Dedicated Server safety review (pre-release QA).
- [x] Final `.jar` build (`./gradlew build`) and real modpack testing (JEI, shaders, varied biomes/terrain).
- [x] Open Source GitHub setup (`LICENSE` MIT, `README.md` with GIF/screenshots, `CONTRIBUTING.md`, Issue templates).
- [x] Publish v1.0 on **CurseForge**.

---

## Planned Versions

### v1.1 — Tactile Immersion & In-Game Guide
- [x] **Progressive Hammering:** Stakes and poles require 1–3 hits on soft ground (`#minecraft:mineable/shovel`) and 2–4 hits on hard ground (`#minecraft:mineable/pickaxe`), with progressive sinking, ground-tinted soil ring, and particles/sounds matching the block below.
- [x] **Hammer Tiers:** Wood, Stone, Iron, Gold, and Diamond hammers scaling durability and single-hit drive chance.
- [x] **Groundsheet (Floor Tarp):** Optional dyeable fabric floor inside the tent interior with cauldron washing, BER rendering, and hammer-only tent disassembly.
- [ ] **In-Game Guide:** Guided Advancements tree + low-cost craftable Camping Manual (optional spawn grant via config).

### v1.2 — Advanced Customization & Configs
- **Configurable Disassembly Mode:** `INSTANT` (quick Shift+Right-Click) vs. `REVERSE` (step-by-step untying, removing canvas, ropes, poles, and stakes).
- Expanded configuration file exposing core rules (tool restrictions, rope behavior, hammer odds).

### v2.0 — New Tent Models
- **Compact Tent (`3×2`):** Lightweight, fast-assembly shelter for emergency overnight stops.
- **Expedition / Canadian Tent:** Higher ridge/sidewalls allowing players to stand and walk upright indoors.

### v2.1 — Sleeping Bags
- Portable mod-native sleeping bags designed for tent use without overriding the player's primary respawn point.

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
