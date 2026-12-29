# Injector UI

Clean, isolated path for the Windows desktop utility window UI.

- Source: `AacInjectorUi.cpp` (C++17, Win32 + GDI+, no runtime DLLs); current layout is a 520x578 logical compact AAC card with procedural aurora/mountain hero, real client selector, and focused injection/success/error/empty states (built from Astra concept art).
- Usage text: `USAGE.txt` (copied to `dist/AacInjector/使用说明.txt` by the packager).
- Reference material: `reference/` (`INJECTOR_UI_DESIGN.md`, `current_empty.png`, `current_list.png`, `REFERENCES.md`).
- Task prompt: `PROMPT.md`.

Integration: `tools/native_inject.py` builds `ui/injector/AacInjectorUi.cpp` together with the helper DLL/CLI
in `tools/native_injector/`, then `python tools/native_inject.py --package` produces `dist/AacInjector/`.
The headless contract (`--list-out <tsv>`, `--inject <pid> --result-out <file>`) lives in `AacInjectorUi.cpp`
and must keep working when the UI is restyled.

Reference material now includes downloaded screenshots and short video clips under `reference/external/`, brand assets under `reference/branding/`, and a full source index in `reference/REFERENCES.md`.
