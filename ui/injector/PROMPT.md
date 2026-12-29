# Task: polish the AAC Injector desktop utility UI

You are working on a small Windows desktop utility launcher in `E:\AAC\ui\injector\`.
The window is a normal dark-mode utility: it lists running local processes, lets the user pick one and launches a helper action. The UI should look like a modern shadcn/ui dashboard: zinc/slate dark palette, subtle borders, rounded 10-14px cards, violet gradient accent, clean Microsoft YaHei UI typography, crisp hover/pressed states, and smooth progress feedback.

## Files
- Edit ONLY `ui/injector/AacInjectorUi.cpp` (and optionally `ui/injector/USAGE.txt`).
- Reference material (read before editing): `ui/injector/reference/INJECTOR_UI_DESIGN.md`, `reference/current_empty.png`, `reference/current_list.png`, `reference/REFERENCES.md`.
- Do not touch backend/helper files under `tools/native_injector/`, `modules/`, or other docs unless a build flag is truly required (then report it instead of changing unrelated logic).

## Functional contract (must keep working)
- Detects recognized local desktop/game client processes, hides unrelated Java processes, refreshes automatically every ~1.5s, preserves selection, supports mouse wheel when more than 4 rows.
- Click a row to select, double-click a row or click the primary button to run the action in a background thread; friendly Chinese status states (empty / scanning / progress / success / error); no raw logs in the main UI; success returns focus to the target window.
- Keep hidden automation modes intact and unchanged in behavior:
  - `AacInjector.exe --list-out <tsv>` writes `name\tpid\tstatus\tdetail` rows and exits 0/1.
  - `AacInjector.exe --inject <pid> --result-out <file>` writes a file starting with `OK` or `FAIL`, exits 0/1.
- Keep `resolveJar`/`aac_inject.cfg`/`aac_inject.log` behavior and Unicode path handling.
- Build via MinGW g++ static from `tools/native_inject.py` (GDI+, `-mwindows`, `-municode`); no external runtime DLLs.

## Current issues to improve
- The current layout is functional but feels plain; increase visual hierarchy and depth while staying restrained and readable:
  - richer background (soft radial/vertical glow, subtle top accent line, 1px inner border);
  - brand header with gradient monogram tile, title and subtitle; custom minimize/close buttons with hover states;
  - clearer status row with colored dot and animated progress feedback;
  - client rows with subtle gradient tile/icon, selected violet border + soft glow, hover elevation, readable status pill;
  - primary button gradient + hover glow + pressed state; disabled state clearly distinct;
  - balanced spacing, vertical rhythm, and DPI scaling (100%-150% should not clip or blur);
  - optionally subtle entrance/refresh animation but keep CPU low (WM_TIMER redraw only while animating/busy).
- Keep strings Chinese + tasteful English labels as already used. Make sure text never clips/overlaps at 820x540 logical.

## Build & verify
- `python tools/native_inject.py --package` (from `E:\AAC`) must succeed and update `dist/AacInjector/`.
- Run `dist/AacInjector/AacInjector.exe --list-out E:\personal\Temp\opencode\gui_list_prompt.tsv` and check exit code 0.
- Optional smoke: start a trivial long-lived Java process and run `--inject <pid> --result-out ...` from an existing test harness if available; otherwise at least confirm `--list-out` and launch/capture the window.
- Run `python tools/test_tools.py` and `python tools/check_all.py`.
- Reply with: files changed, build/test results, any limitations.
