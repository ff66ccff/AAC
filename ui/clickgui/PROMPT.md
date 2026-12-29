# Task: restyle the in-game overlay menu UI (ClickGUI view)

You are working on an in-game overlay settings menu rendered with OpenGL via an abstraction host.
This task is pure UI: layout, palette, typography, motion, responsiveness. Do not touch gameplay/input logic, modules, or rendering backend files.

## Files
- Edit ONLY `ui/clickgui/src/dev/aac/game/ui/ClickGuiView.java`.
- Read reference material first: `ui/clickgui/reference/CLICKGUI_STYLE.md`, `reference/current_smooth.png`, `reference/REFERENCES.md`.
- `modules/aac-game/build.gradle.kts` already includes `ui/clickgui/src` as a main source directory.
- `modules/aac-game/src/main/java/dev/aac/game/OverlayRenderer.java` implements `ClickGuiView.Host` and calls `render(...)`; treat it as read-only.

## Contract (must preserve)
- Keep `public final class ClickGuiView`, `public interface Host` method signatures, `public static final int HIT_*` constants and values, and `public void render(Host host, ClickGuiState gui, boolean listeningBind, boolean searching, int w, int h, long now)`.
- All drawing must go through `Host` (`setTransform`, `rect`, `roundRect`, `gradientRectH`, `textSmooth`, `measureText`, `addHit`). No LWJGL imports, no reflection, no file/network IO.
- Keep hit rectangles registered via `host.addHit(...)` for every clickable element (category, module, bool, mode, slider, search, language, profile, HUD edit, keybind) with correct virtual coordinates.
- Use the 620x400 virtual canvas + uniform scale-to-fit approach (or an improved equivalent) so the panel scales cleanly from small (e.g. logical 427x240) to large (1280x747+) resolutions; keep a minimum readable scale and avoid clipping/overlap.
- Smooth text is provided by the host; fonts use virtual pixel sizes and are scaled by the host transform. Keep text readable at all sizes and clipped via ellipsis where needed.
- Keep all Java source ASCII-only (comments/strings ASCII; UI labels come from i18n).

## Visual direction (target: modern dark client-menu UI, shadcn/ui polish)
- Current reference (`reference/current_smooth.png`) is a first pass; make it feel significantly more refined and cohesive:
  - dark obsidian/zinc surfaces with layered elevation (window, sidebar, cards, inputs), 1px subtle borders, soft violet ambient glow;
  - violet→indigo gradient accent for brand mark, active category indicator, switches/sliders, primary highlights;
  - clear typography hierarchy: brand title/subtitle, header chips/search, category labels, module names, settings title/description, labels/values, footer hint;
  - better spacing/alignment/padding; avoid cramped compact layouts at small scale; maintain good contrast;
  - polished states: selected category pill, selected/hovered module row with accent border and on/off capsule switch, settings cards with segmented mode pill, slim rounded sliders with round knob, keybind chip, ON/OFF badge;
  - subtle motion where cheap (e.g. pulsing cursor in search, smooth hover highlight using `now`), but no heavy per-frame allocations inside loops if avoidable.
  - Optional small vector icons drawn with Host primitives (e.g., chevrons/sliders/search glyph) without extra fonts; keep code clean and maintainable.
- Do not add dependencies or change existing behavior; keep `formatNumber`/selected module resolution semantics.

## Build & verify
- From `E:\AAC`: `E:\personal\Temp\opencode\gradle-8.10.2\gradle-8.10.2\bin\gradle.bat -q :aac-core:test :aac-game:test :aac-agent:test :aac-api:test :aac-mapping:test`
- `python tools/check_all.py` must PASS (Java ASCII check, docs, tests).
- If possible, generate a preview screenshot only if a local harness is available; otherwise explain what changed and list manual visual checks.
- Reply with: design changes, tests run/results, remaining risks.
