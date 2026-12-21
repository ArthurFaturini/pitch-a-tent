---
description: Mandatory Git workflow and commit hygiene rules for the Pitch A Tent repository.
---

# Mandatory Git Workflow Rules

All agents working in this repository MUST follow these Git rules without exception:

1. **Feature Branches:** Never work on or commit directly to `main`. Every phase, feature, or fix must happen on its own dedicated branch (e.g., `feat/phase-0-setup`, `feat/phase-1a-structure`, `fix/rope-render`).
2. **No Auto-Commit:** Never run `git commit` automatically when finishing a task. Always stop at the checkpoint after confirming the build is green (`.\gradlew.bat build`), list created/modified files, and wait for the user's manual validation via `.\gradlew.bat runClient`.
3. **Atomic Commits (Conventional Commits):** Only commit after explicit user authorization, grouping cohesive changes into atomic commits using Conventional Commits (`feat:`, `fix:`, `chore:`, `refactor:`, `docs:`, `test:`) with short, objective messages in English.
4. **Safe Remote Operations:** Never run `git push`, `git reset --hard`, or `git merge` into `main` without a direct command from the user.
5. **Working Tree Hygiene:** Before suggesting or executing any commit, run `git status` to verify that no temporary or generated files (`run/`, `build/`, `.vscode/`, logs, etc.) leaked into tracking.
