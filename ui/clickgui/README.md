# ClickGUI View

Clean, isolated path for the in-game overlay menu (ClickGUI) rendering code.

- Source root: `src/dev/aac/game/ui/ClickGuiView.java`
- Build: `modules/aac-game/build.gradle.kts` adds this directory as an extra main source set.
- Integration: `OverlayRenderer` (in `modules/aac-game/.../OverlayRenderer.java`) implements
  `ClickGuiView.Host` (drawing primitives, text measurement, hit registration) and forwards input
  events; `ClickGuiView` contains layout, palette, typography, and drawing with responsive full (832x492) / compact (504x276) virtual layouts that scale to fit (Astra 2026-12-30 redesign: persistent category rail + single module list + settings inspector).
- Reference material: `reference/` (`CLICKGUI_STYLE.md`, `current_smooth.png`, `REFERENCES.md`).
- Task prompt: `PROMPT.md`.

Only `ClickGuiView.java` needs to be edited for visual/layout work; it has no LWJGL or reflection imports.
Keep `ClickGuiView.Host`, the public `HIT_*` constants, and the `render(...)` signature stable.

Reference material now includes downloaded screenshots and short video clips under `reference/external/`, brand assets under `reference/branding/`, and a full source index in `reference/REFERENCES.md`.

Input integration (2026-12-30): `OverlayRenderer` forwards mouse wheel deltas via `Mouse.getDWheel()` to scroll the module list and the settings window (`ClickGuiState.visibleSettingsWindow`), ESC no longer closes ClickGUI while searching/capturing keybinds and key code 1 is polled so ESC/Delete clear a bind to NONE. `HIT_MENUKEY = 11` adds the footer menu-key pill; existing public `HIT_*` constants 0..10 remain unchanged.
