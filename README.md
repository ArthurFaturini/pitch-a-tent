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

- **Step-by-Step Tactile Pitching:** Walk around the footprint to place and hammer 4 corner stakes, raise and drive 2 center poles, tie 5 manual 3D ropes (1 ridgeline + 4 guy-lines), drape the canvas tarp, and tension all 4 corners.
- **Open 3×2 Interior:** No custom beds or chests forced on you — the interior stays pure air so you can place vanilla beds, sleeping bags from mods like *Comforts*, chests, crafting tables, or campfires freely.
- **16 Dyeable Colors + Cauldron Washing:** Craft a `Canvas Tarp` directly from matching colored wool, re-dye it in a crafting table with any `#forge:dyes`, or wash the dye off in a water cauldron to return to natural olive. All variants are stored via NBT (no item bloat).
- **Interactive Front & Rear Doors:** Right-Click the front or back doorway independently to cycle between `OPEN`, `PARTIAL`, and `CLOSED` (with dynamic collision blocking mobs and players when closed).
- **Ridge Lantern Support:** Hang vanilla `Lantern` or `Soul Lantern` directly underneath the interior ridge; packing up the tent safely drops the lantern without deleting it.
- **Calibrated A-Frame Collision:** Crouch (`Shift`) to duck inside cleanly without head clipping through the sloped canvas, while walking unobstructed around the exterior.
- **Clean Pack-Up:** `Shift + Right-Click` any part of the tent with a Camping Hammer (even with a shield, torch, or food in your offhand) or an empty hand to pack it up and recover every stake, pole, exact rope item, and colored tarp.
- **Modded Rope Support:** Accepts `#forge:ropes` automatically (*Supplementaries*, *Farmer's Delight*, etc.), with configurable fallback to vanilla `minecraft:string`.

---

## How to Craft & Pitch

### Items
- **Camping Hammer** (`PLP / _S_ / _S_` — planks, log, sticks): Drives stakes and poles into the ground and packs up tents.
- **Tent Stake** (`P / S` — plank over stick, crafts 4): Anchors the 4 corners of the `5×4×3` footprint.
- **Tent Pole** (`S / S / S` — 3 sticks, crafts 2): Forms the front and rear A-Frame ridge supports.
- **Canvas Tarp** (`WWW / SWS` — wool + string): Covers the roped frame. Use matching colored wool to craft a dyed tarp directly, or mixed wool for natural olive.

### Pitching Flow
1. **Stakes (4):** Right-Click flat, unobstructed ground with a `Tent Stake` to lock the blueprint, place the remaining 3 stakes on the corner markers, and hammer all 4 with the `Camping Hammer`.
2. **Poles (2):** Place `Tent Poles` on the front and rear center markers and hammer both into the ground.
3. **Ropes (5):** Holding rope (`#forge:ropes` or `minecraft:string`), Right-Click one anchor and walk to the target to tie the ridgeline (front pole ↔ rear pole) and all 4 corner guy-lines (pole ↔ stake).
4. **Canvas & Tensioning:** Right-Click the frame with a `Canvas Tarp`, then Right-Click each of the 4 corner stakes to pull the tarp tight.
5. **Use & Pack-Up:** Right-Click the front or rear door flaps to cycle `OPEN` → `PARTIAL` → `CLOSED`. `Shift + Right-Click` any tent block (with hammer or empty hand) to disassemble and retrieve all items.

---

## Compatibility & Shaders

- **Minecraft / Forge:** `1.20.1` with Forge `[47,)` (compatible across all Forge 47.x builds, both Singleplayer and Dedicated Servers).
- **Recipe Discovery:** Full vanilla **Recipe Book** unlock advancements and **JEI** support for all items and 16 colored tarp variants.
- **Rope Mods:** Native `#forge:ropes` tag compatibility (plus server-synced `pitchatent-server.toml` config for `stringFallbackMode` and hammer durability).
- **Embeddium + Oculus (Shaders):** Fully compatible. Because the continuous A-Frame canvas is rendered via a `BlockEntityRenderer`, enable **Block Entity Shadows** in your shaderpack settings if you want the canvas to cast real-time shadows.

---

## Project Links

- [Roadmap](ROADMAP.md) — Completed phases and planned versions (`v1.1` through `v3.0`).
- [Contributing](CONTRIBUTING.md) — Development setup, branch conventions, and PR guidelines.
- [License](LICENSE.txt) — Released under the **MIT License**.
