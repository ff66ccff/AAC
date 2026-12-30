# ClickGUI View

Isolated path for the in-game overlay menu (ClickGUI) rendering code.

- `src/dev/aac/game/ui/ClickGuiView.java`: the Vape V4 style view (2026-12-30 rewrite): fixed dark sidebar (brand, search, category toggles, profile dropdown, HUD/language/menu-key), category module columns, and a floating module settings panel.
- `reference/current_vape.png`: Java2D preview at 1280x747.
- `reference/external/`: Vape V4 / Drip Lite screenshots and clips used as visual references.

Keep `ClickGuiView.Host`, the public `HIT_*` constants, and the `render(...)` signature stable. `HIT_*` 0..10 retain their original values; newer kinds are `HIT_MENUKEY=11`, `HIT_EXPAND=12`, `HIT_SETTING_KEY=13`, `HIT_PROFILE_NEW=14`, `HIT_COLOR=15`, `HIT_TEXT=16`.

Input integration: `OverlayRenderer` handles sidebar category toggles, module/expand clicks, profile switch/new, `MENU` key capture, search typing, setting text editing, setting key capture, color cycling and slider dragging. While the ClickGUI is open, CB/Vanilla focus and cursor state are suppressed so mouse movement does not rotate the camera.
