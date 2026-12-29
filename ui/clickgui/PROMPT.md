# Task: restyle the in-game overlay menu UI (ClickGUI view)

You are working on an in-game overlay settings menu rendered with OpenGL via an abstraction host.
This task is pure UI: layout, palette, typography, motion, responsiveness. Do not touch gameplay/input logic, modules, or rendering backend files.

## Brand & identity (mandatory)
- Product name: **AAC / Aether Assist Client**. The menu header/brand area must carry AAC branding — use `reference/branding/logo-mark.svg` (rounded midnight-blue `#0B1020` tile, angular "A" with central diamond, gradient `#34D399 → #67E8F9 → #A78BFA`, cyan/violet rim) and the text "AAC" / "Aether Assist"; `logo.svg`/`banner.svg` have full brand art. Since the view uses Host primitives, approximate the mark with vector primitives (tile + angular A strokes + small tilted diamond/rhombus + gradient chunks) or simple layered shapes; do not paste Vape/Drip logos or trademarks.
- Take layout/visual cues from the reference videos/screenshots below, but adapt them into an original **AAC** design rather than copying someone else's GUI 1:1.

## Files to study first (downloaded references)
- `ui/clickgui/reference/REFERENCES.md` (index + source links)
- Vape V4 ClickGUI: `reference/external/vape_clickgui_t144.jpg`, `t156.jpg`, `t180.jpg`, `t204.jpg`, `t216.jpg`, `vape_clickgui_clip.mp4`
- Drip Lite ClickGUI/panel: `reference/external/drip_lite_clickgui_t010.jpg`, `t012.jpg`, `t014.jpg`, `drip_lite_clickgui_clip.mp4`, `drip_lite_panel_t008.jpg`, `t012.jpg`, `drip_lite_web_panel_clip.mp4`, `drip_lite_gameplay_hud.png`
- Brand assets: `reference/branding/`
- Current baseline: `reference/current_smooth.png`, `reference/CLICKGUI_STYLE.md`

## Files to edit
- Edit ONLY `ui/clickgui/src/dev/aac/game/ui/ClickGuiView.java`.
- `modules/aac-game/build.gradle.kts` already includes `ui/clickgui/src` as a main source directory.
- `modules/aac-game/src/main/java/dev/aac/game/OverlayRenderer.java` implements `ClickGuiView.Host` and calls `render(...)`; treat it as read-only.

## Contract (must preserve)
- Keep `public final class ClickGuiView`, `public interface Host` method signatures, `public static final int HIT_*` constants and values, and `public void render(Host host, ClickGuiState gui, boolean listeningBind, boolean searching, int w, int h, long now)`.
- All drawing must go through `Host` (`setTransform`, `rect`, `roundRect`, `gradientRectH`, `textSmooth`, `measureText`, `addHit`). No LWJGL imports, no reflection, no file/network IO.
- Keep hit rectangles registered via `host.addHit(...)` for every clickable element (category, module, bool, mode, slider, search, language, profile, HUD edit, keybind) with correct virtual coordinates.
- Use the 620x400 virtual canvas + uniform scale-to-fit approach (or an improved equivalent) so the panel scales cleanly from small (e.g. logical 427x240) to large (1280x747+) resolutions; keep a minimum readable scale and avoid clipping/overlap.
- Smooth text is provided by the host; fonts use virtual pixel sizes and are scaled by the host transform. Keep text readable at all sizes and clipped via ellipsis where needed.
- Keep all Java source ASCII-only (comments/strings ASCII; UI labels come from i18n).

## Redesign goals (imitate the references, rebranded as AAC)
- Current screenshot (`reference/current_smooth.png`) is a first pass; make it feel like a real polished client menu inspired by the two references:
  - **Structure**: study Vape's dense dark in-world ClickGUI (top header, category tabs/columns, compact aligned lists, clean separators, small secondary text, panel-based settings; reference `vape_clickgui_t*.jpg` / clip) and Drip Lite's modern web-panel organization (strong top-level tab bar, wide category content area, grouped module cards, muted secondary labels; reference `drip_lite_clickgui_t012.jpg` / clip). Combine the best into one cohesive AAC layout for our 620x400 virtual canvas (or adjust virtual size if needed while keeping scale-to-fit).
  - **Palette**: dark midnight/zinc surfaces (`#09090B`/`#0B1020`/`#111827`) with layered cards and 1px subtle borders; AAC brand accent gradient emerald `#34D399` → cyan `#67E8F9` → violet `#A78BFA` for brand tile, active category bar, toggle on-state, slider fill, keybind chips, focus rings. Avoid neon overload; keep text high-contrast.
  - **Typography & density**: clear hierarchy — brand/title, tab/category labels, module rows, settings labels/values, muted descriptions/footer; balanced padding and alignment; avoid truncated-to-".." labels at normal sizes; use `Host.measureText` + ellipsis only as fallback.
  - **Components**: AAC logo mark (drawn with Host primitives) + "AAC" / "Aether Assist" header; search field; category tabs/sidebar; module cards/rows with glyph/dot, name, capsule toggle; settings pane/cards with ON/OFF or enable badge, description, keybind pill, switches, mode pill/segmented control, slim sliders with round knob; footer hint.
  - **Interactions/states**: clear hover/selected/active/on/off/focus states; use `now` for cheap subtle motion (search caret pulse, selected glow pulse, fade/hover highlight) with no heavy allocations; wheel/mouse hover selection already handled outside — just render states well.
  - Optional small vector glyphs drawn via Host primitives (chevrons, sliders/search glyph, dismiss) without extra fonts.
- Do not add dependencies or change input/behavior; keep `formatNumber`/selected module resolution and all `host.addHit` registrations correct in scaled coordinates.

## Build & verify
- From `E:\AAC`: `E:\personal\Temp\opencode\gradle-8.10.2\gradle-8.10.2\bin\gradle.bat -q :aac-core:test :aac-game:test :aac-agent:test :aac-api:test :aac-mapping:test`
- `python tools/check_all.py` must PASS (Java ASCII check, docs, tests).
- If possible, generate a preview screenshot only if a local harness is available; otherwise explain what changed and list manual visual checks.
- Reply with: design changes, tests run/results, remaining risks.
