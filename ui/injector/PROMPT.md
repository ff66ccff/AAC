# Task: polish the AAC Injector desktop utility UI

You are working on a small Windows desktop utility launcher in `E:\AAC\ui\injector\`.
The window is a normal dark-mode utility: it lists running local processes, lets the user pick one and launches a helper action. The UI should look like a modern shadcn/ui dashboard: zinc/slate dark palette, subtle borders, rounded 10-14px cards, violet gradient accent, clean Microsoft YaHei UI typography, crisp hover/pressed states, and smooth progress feedback.

## Brand & identity (mandatory)
- Product name: **AAC / Aether Assist Client**; window title and branding must read **AAC Injector** (or AAC Injector · Aether Assist Client).
- Use our logo from `reference/branding/` — `logo-mark.svg`: rounded midnight-blue (`#0B1020`) tile, angular "A" with a central diamond, gradient `#34D399 → #67E8F9 → #A78BFA` and subtle cyan/violet rim; `logo.svg`/`banner.svg` show the full brand art. Render the AAC mark in the window (vector/GDI+ drawing or converted PNG/ICO); do not paste Vape/Drip logos or trademarks.
- Take layout/mood cues from the reference videos/screenshots, but make it feel like an official **AAC** product rather than a copy of someone else's loader.

## Files to study first (downloaded references)
- `ui/injector/reference/REFERENCES.md` (index + source links)
- `reference/external/`: Vape V4 loader frames/clip (`vape_loader_t330.jpg`, `vape_loader_t360.jpg`, `vape_loader_clip.mp4`, `vape_injector_progress_*.jpg`, `vape_injector_progress_clip.mp4`), Drip Lite injection console/mood (`drip_lite_inject_console_t009.jpg`, `drip_lite_inject_clip.mp4`, covers), Vape loader remake mockup (`vape_loader_remake_mockup.png`).
- `reference/branding/` (AAC logo assets), `reference/current_empty.png`, `reference/current_list.png`, `reference/INJECTOR_UI_DESIGN.md`.

## Files to edit
- Edit ONLY `ui/injector/AacInjectorUi.cpp` (and optionally `ui/injector/USAGE.txt`).
- Do not touch backend/helper files under `tools/native_injector/`, `modules/`, or other docs unless a build flag is truly required (then report it instead of changing unrelated logic).

## Functional contract (must keep working)
- Detects recognized local desktop/game client processes, hides unrelated Java processes, refreshes automatically every ~1.5s, preserves selection, supports mouse wheel when more than 4 rows.
- Click a row to select, double-click a row or click the primary button to run the action in a background thread; friendly Chinese status states (empty / scanning / progress / success / error); no raw logs in the main UI; success returns focus to the target window.
- Keep hidden automation modes intact and unchanged in behavior:
  - `AacInjector.exe --list-out <tsv>` writes `name\tpid\tstatus\tdetail` rows and exits 0/1.
  - `AacInjector.exe --inject <pid> --result-out <file>` writes a file starting with `OK` or `FAIL`, exits 0/1.
- Keep `resolveJar`/`aac_inject.cfg`/`aac_inject.log` behavior and Unicode path handling.
- Build via MinGW g++ static from `tools/native_inject.py` (GDI+, `-mwindows`, `-municode`); no external runtime DLLs.

## Redesign goals
- The current layout is functional but feels plain and generic; move toward the focused, premium loader feel shown in the references, adapted to AAC:
  - compact, centered, dark midnight/chrome-free window (e.g. ~520–620px wide, rounded corners, 1px subtle border, soft AAC cyan/violet ambient glow) instead of a wide dashboard if it improves focus;
  - centered or top-left AAC logo mark rendered from our brand assets + "AAC INJECTOR" wordmark + tiny subtitle ("Aether Assist Client · Minecraft 1.8.9"); custom minimize/close icons with hover states;
  - a clean, minimal detected-client selector (cards or rows: client glyph, name, PID, 已注入/未注入 state pill, hover/selected glow) — only recognized Minecraft clients, auto refresh, wheel scroll if >4;
  - one strong primary action button; while injecting resemble the Vape-style minimal progress state: dim rest of window, centered "正在注入…" + thin animated AAC-gradient progress line + phase/status text; success switches to a green check/status and returns focus to the game;
  - support empty/error/admin-required states elegantly, keep Chinese UX copy concise, keep DPI scaling 100%-150% crisp.
- Use AAC brand palette (midnight blue base with emerald/cyan/violet accent from `logo-mark.svg`) rather than copying Vape green or Drip purple verbatim; you may keep dark zinc surfaces for neutrality.
- Keep the current 820x540 layout only if you retain a better experience; changing window size/shape is allowed as long as all states fit without clipping and CLI/automation flags are unchanged.
- Keep strings Chinese + tasteful English labels; make sure text never clips/overlaps at any size.

## Build & verify
- `python tools/native_inject.py --package` (from `E:\AAC`) must succeed and update `dist/AacInjector/`.
- Run `dist/AacInjector/AacInjector.exe --list-out E:\personal\Temp\opencode\gui_list_prompt.tsv` and check exit code 0.
- Optional smoke: start a trivial long-lived Java process and run `--inject <pid> --result-out ...` from an existing test harness if available; otherwise at least confirm `--list-out` and launch/capture the window.
- Run `python tools/test_tools.py` and `python tools/check_all.py`.
- Reply with: files changed, build/test results, any limitations.
