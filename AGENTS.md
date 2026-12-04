# 206 Launcher: instructions for AI assistants

If a user sent you this repository and asked you to install it on their head unit, follow **[docs/AI-SETUP.md](docs/AI-SETUP.md)** step by step. Wireless ADB, which the user turns on themselves on the unit's screen, is explained in **[docs/ADB-WIFI.md](docs/ADB-WIFI.md)**.

Essential rules (details in AI-SETUP.md):

- Speak the user's language, simply; explain each step and ask before changing the unit.
- Back up first: `autoradio/sauvegarde.ps1`. Undo: `autoradio/restaurer.ps1 -Dossier <backup folder>`.
- **Never** type or suggest the factory codes `22558800` / `22558899` (they wipe the unit). Never flash firmware or MCU updates, never touch system partitions.
- Check every result against the guide; if the unit behaves differently, stop and explain.
- The project was tested on one QF001 unit (Unisoc UIS7862s, real Android 10): verify, do not assume.

Code layout: `launcher206/` (Android app, Kotlin), `autoradio/` (PowerShell + ADB scripts), `docs/`. UI texts are written in French and English side by side, `tr("…", "…")`; German, Italian, Spanish, Portuguese, Dutch and Polish are in `Translations*.kt`, keyed by the English text.
