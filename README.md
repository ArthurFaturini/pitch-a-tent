# Pitch A Tent

🇺🇸 English | [🇧🇷 Português](README.pt-BR.md)

[![Minecraft 1.20.1](https://img.shields.io/badge/Minecraft-1.20.1-62B47A?style=flat-square)](https://www.minecraft.net/)
[![Forge](https://img.shields.io/badge/Loader-Forge%2047.x-1F2D3D?style=flat-square)](https://files.minecraftforge.net/)
[![License: MIT](https://img.shields.io/badge/License-MIT-blue?style=flat-square)](LICENSE.txt)

A **Vanilla+ tactile camping mod** for Minecraft Forge 1.20.1 focused on hands-on, step-by-step A-Frame tent pitching, realistic shelter mechanics, and clean interoperability with vanilla and modded gear.

<!-- TODO: add gameplay GIF -->
<!-- ![Pitch A Tent Showcase](docs/media/showcase.gif) -->

<!-- TODO: add screenshots -->
<!--
| Pitching Frame | Dyeable Colors | Cozy Interior |
| :---: | :---: | :---: |
| ![Frame](docs/media/frame.png) | ![Colors](docs/media/colors.png) | ![Interior](docs/media/interior.png) |
-->

---

## Features

- **Step-by-Step Tactile Pitching & Progressive Hammering:** Walk around the footprint to place and hammer 4 corner stakes and 2 center poles (1–3 hits on soft soil, 2–4 hits on hard stone, with progressive sinking, ground-tinted soil rings, and block-matched sounds/particles), tie 5 manual 3D ropes, drape the canvas tarp, and tension all 4 corners.
- **5 Camping Hammer Tiers:** Progress from **Wood** → **Stone** → **Iron** → **Gold** → **Diamond** hammers, scaling durability, anvil enchanting (`Unbreaking`/`Mending`), and single-hit drive chance (up to 100% on Diamond).
- **Optional 16-Color Groundsheet (Floor Tarp):** Lay a dyeable interior floor tarp inside any pitched tent without occupying physical blocks — beds, chests, and lanterns sit cleanly on top. `Shift + Right-Click` a pole or sidewall empty-handed to remove only the floor tarp.
- **In-Game Guide (Zero Dependencies):** Includes a guided `Pitch A Tent` Advancements tab and a standalone 9-page **Camping Manual** (`book + stick + string`, optional first-join delivery via config) with live `en_us` / `pt_br` switching.
- **Open Interior & Ridge Lantern Support:** Place vanilla beds, *Comforts* sleeping bags, chests, or hang a `Lantern` / `Soul Lantern` under the center ridge freely.
- **16 Dyeable Colors + Cauldron Washing:** Craft `Canvas Tarp` and `Groundsheet` directly from matching colored wool, re-dye with `#forge:dyes`, or wash dye off in a water cauldron.
- **Interactive Front & Rear Doors:** Right-Click the front or back doorway independently to cycle `OPEN` → `PARTIAL` → `CLOSED` (with dynamic collision blocking mobs and players when closed).
- **Calibrated Collision & Configurable Pack-Up:** Crouch (`Shift`) to enter cleanly without head clipping. `Shift + Right-Click` any tent part with any **Camping Hammer** (or empty hand if configured) to pack up instantly (`INSTANT`) or step-by-step in reverse order (`REVERSE`), recovering every stake, pole, exact rope item, dyed tarp, groundsheet, and lantern.
- **Modded Rope Support:** Accepts `#forge:ropes` automatically (*Supplementaries*, *Farmer's Delight*, etc.), with configurable fallback to vanilla `minecraft:string`.
- **Basic & Insulated Sleeping Bags (16 Colors + Cauldron):** Craft portable `Sleeping Bags` or upgrade them into cold-insulating `Insulated Sleeping Bags` in natural olive + 16 dye colors. Supports `TACTILE` rolled (`1×1`) → unrolled (`2×1`) or `INSTANT` placement, **Temporary Respawn with Fallback** (restoring your primary bed when packed up), and `#pitchatent:sleeping_bags` thermal synergy for third-party mods like *Comforts*.
- **In-Tent Rest Mode & Wall Melee Protection:** Lie down inside a complete tent to enter cozy Rest Mode with contextual ambient thoughts, a subtle heart-timer for gentle health regeneration, chat/HUD access, and a choice to sleep until dawn or stand up. Complete tent sidewalls and closed doors also block external melee attacks.
- **Thermal Microclimate & Survival Mod Compatibility (Optional):** Built-in tent microclimate engine with zero hard dependencies for **Cold Sweat**, **Tough As Nails**, and **Legendary Survival Overhaul** — closing doors + installing a Groundsheet + resting in an Insulated Sleeping Bag insulates against freezing cold, opening doors provides desert shade/ventilation, and hanging/floor lanterns plus nearby campfires (when doors are open/partial) actively warm or cool the interior.

---

## How to Craft & Pitch

### Items
- **Camping Hammers (5 Tiers)** (`MLM / _S_ / _S_` — Wood, Stone, Iron, Gold, or Diamond + log + sticks): Drives stakes/poles progressively and packs up tents.
- **Tent Stake** (`P / S` — plank over stick, crafts 4): Anchors the 4 corners of the `5×4×3` footprint.
- **Tent Pole** (`S / S / S` — 3 sticks, crafts 2): Forms the front and rear A-Frame ridge supports.
- **Canvas Tarp** (`WWW / SWS` — wool + string): Covers the roped frame in natural olive or any of the 16 dye colors.
- **Tent Groundsheet** (`WSW` — 2 wool + 1 string): Optional 16-color interior floor tarp.
- **Sleeping Bag** (`_S_ / WWW / _S_` — 3 wool + 2 string): Portable 16-color sleeping bag with tactile unrolling, in-tent rest mode, and temporary respawn fallback.
- **Insulated Sleeping Bag** (`FLF / LBL / FLF` — 4 feathers + 4 leather + Sleeping Bag): Thermal upgrade preserving color and adding cold-weather insulation.
- **Camping Manual** (`book + stick + string`, shapeless): Standalone illustrated field guide.

### Pitching Flow
1. **Stakes (4):** Right-Click flat, unobstructed ground with a `Tent Stake` to lock the blueprint, place the remaining 3 stakes on the corner markers, and hammer all 4 with the `Camping Hammer`.
2. **Poles (2):** Place `Tent Poles` on the front and rear center markers and hammer both into the ground.
3. **Ropes (5):** Holding rope (`#forge:ropes` or `minecraft:string`), Right-Click one anchor and walk to the target to tie the ridgeline (front pole ↔ rear pole) and all 4 corner guy-lines (pole ↔ stake).
4. **Canvas & Tensioning:** Right-Click the frame with a `Canvas Tarp`, then Right-Click each of the 4 corner stakes to pull the tarp tight.
5. **Use & Pack-Up:** Right-Click the front or rear door flaps to cycle `OPEN` → `PARTIAL` → `CLOSED`. `Shift + Right-Click` any tent block with a **Camping Hammer** to pack up (supports `INSTANT` or step-by-step `REVERSE` teardown via server config).

---

## Compatibility & Shaders

- **Minecraft / Forge:** `1.20.1` with Forge `[47.1.0,)` (compatible across Forge 47.1.0+ builds, both Singleplayer and Dedicated Servers).
- **Recipe Discovery:** Full vanilla **Recipe Book** unlock advancements and **JEI** support for all items and 16 colored tarp variants.
- **Rope Mods & Server Config:** Native `#forge:ropes` and `#pitchatent:sleeping_bags` tag compatibility plus synced `pitchatent-server.toml` config (`stringFallbackMode`, `[hammers]`, `[hammering]`, `[tent]`, `[ropes]`, `[thermal]`, and `[sleeping_bags]`).
- **Thermal Survival Mods (100% Optional):** Soft-dependency integrations for **Cold Sweat**, **Tough As Nails**, and **Legendary Survival Overhaul** with zero runtime cost in vanilla setups.
- **Embeddium + Oculus (Shaders):** Fully compatible. Because the continuous A-Frame canvas is rendered via a `BlockEntityRenderer`, enable **Block Entity Shadows** in your shaderpack settings if you want the canvas to cast real-time shadows.

---

## Project Links

- [Roadmap](ROADMAP.md) — Completed milestones and planned versions (`v1.4.2` through `v2.0`).
- [Changelog](CHANGELOG.md) — Release notes for `v1.4.1`, `v1.4.0`, `v1.3.0`, `v1.2.0`, `v1.1.0`, and `v1.0.0`.
- [Contributing](CONTRIBUTING.md) — Development setup, branch conventions, and PR guidelines.
- [License](LICENSE.txt) — Released under the **MIT License**.
