# Contributing to Pitch A Tent

Thank you for your interest in contributing to **Pitch A Tent**! This project aims to keep a cohesive **Vanilla+** feel with clean, server-safe Forge 1.20.1 code.

---

## Prerequisites

- **JDK 17** (Eclipse Temurin / Adoptium recommended)
- **Git**
- Minecraft **1.20.1** / Forge **47.x** (handled automatically by the Gradle wrapper)

---

## Local Development Setup

Clone the repository and run the Gradle wrapper from the project root:

```bash
# Build and validate the mod JAR
./gradlew build

# Launch a local Minecraft test client
./gradlew runClient
```

On Windows PowerShell:

```powershell
.\gradlew.bat build
.\gradlew.bat runClient
```

> **Note:** Do not hardcode local paths (such as `org.gradle.java.home`) in the repository's `gradle.properties`. Configure machine-specific JDK overrides in your user-level `~/.gradle/gradle.properties` instead.

---

## Branching & Commit Conventions

1. **Feature / Fix Branches:** Never commit directly to `main`. Create a dedicated branch from the latest `main`:
   - `feat/<short-description>` for new features
   - `fix/<short-description>` for bug fixes
   - `docs/<short-description>` for documentation updates
2. **Conventional Commits:** Use concise, atomic commits in English:
   - `feat:` new functionality
   - `fix:` bug fix
   - `refactor:` code restructuring without behavior changes
   - `docs:` documentation updates
   - `chore:` build, metadata, or tooling maintenance
   - `test:` test additions or adjustments
3. **Dedicated Server Safety:** Never reference client-only classes (`net.minecraft.client.*`, `com.mojang.blaze3d.*`) outside `com.pitchatent.client` or without proper `Dist.CLIENT` isolation.
4. **Localization:** Any new translation key must be added to both `en_us.json` and `pt_br.json`.

---

## Opening Issues & Pull Requests

- **Bug Reports:** Use the **Bug Report** issue template and include your mod version, Forge version, relevant modpack/shaders, reproduction steps, and `logs/latest.log`.
- **Feature Requests:** Check [ROADMAP.md](ROADMAP.md) first to see if the idea is already planned, then use the **Feature Request** template.
- **Pull Requests:**
  1. Ensure `./gradlew build` completes cleanly with zero errors.
  2. Test your changes in `./gradlew runClient` (and Dedicated Server if touching networking, configs, or block entities).
  3. Keep the PR focused on a single feature or fix and clearly describe what was tested.
