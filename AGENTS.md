---
description: Mandatory Git workflow, commit hygiene, and token-efficiency rules for Pitch A Tent.
---

# Mandatory Agent Rules

All agents working in this repository MUST follow these rules without exception:

## Git Workflow
1. **Feature Branches:** Never work on or commit directly to `main`. Use a dedicated branch per phase/fix (e.g., `feat/v1.2-reverse-disassembly`, `fix/rope-render`).
2. **No Auto-Commit:** Never run `git commit` automatically. Stop at the checkpoint after a green build, list only created/modified files, and wait for manual validation via `.\gradlew.bat runClient`.
3. **Atomic Commits:** Only commit after explicit user authorization, using Conventional Commits (`feat:`, `fix:`, `chore:`, `refactor:`, `docs:`, `test:`) with short English messages.
4. **Safe Remote Ops:** Never run `git push`, `git reset --hard`, or `git merge` into `main` without a direct command.
5. **Working Tree Hygiene:** Run `git status --short` before committing to ensure no temporary/generated files (`run/`, `build/`, `.vscode/`, `serverconfig/`) leaked into tracking.
6. **Phase-Gated Execution:** For multi-phase plans, implement **only one phase at a time**. Stop immediately after the phase's green build/tests, list changed files, and wait for user validation and commit authorization before starting the next phase. Never batch multiple phases into a single uncommitted diff.

## Token & Execution Efficiency
6. **Targeted Reads Only:** Never scan the whole repository. Read only the files directly needed for the task (or `git diff` during reviews). Never re-read files already in context.
7. **Minimal Gradle Runs:** Run `.\gradlew.bat test --console=plain` and `.\gradlew.bat build --console=plain` only once after finishing all edits (not after every single file). Always use `--console=plain`.
8. **Concise Output:** Do not paste full files or narrate obvious steps. Return only short bullet summaries (files changed, build/test result, blockers).