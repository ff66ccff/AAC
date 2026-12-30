# ClickGUI View

Isolated path for the in-game overlay menu (ClickGUI) rendering code.

- `src/dev/aac/game/ui/ClickGuiView.java`: Vape-inspired view with a layered charcoal palette, compact module columns, AAC accent details, and clearer enabled, selected, and settings states.
- `reference/current_vape.png`: representative Java2D preview at 1280x747.
- Additional Java2D previews at 427x240, 640x360, 876x536, and 1920x1080 are in `E:\personal\Temp\opencode\AAC_Vape_Previews\`. The folder also contains Chinese, search, and combat-selection states.
- `reference/external/`: Vape V4 / Drip Lite screenshots and clips used as visual references.

Keep `ClickGuiView.Host`, the public `HIT_*` constants, and the `render(...)` signature stable. `HIT_*` 0..10 retain their original values; newer kinds are `HIT_MENUKEY=11`, `HIT_EXPAND=12`, `HIT_SETTING_KEY=13`, `HIT_PROFILE_NEW=14`, `HIT_COLOR=15`, `HIT_TEXT=16`.

`OverlayRenderer` rebuilds the hit list each frame. `HIT_PANEL=17` marks a panel background and carries an `IntConsumer` for scrolling by rows. The topmost panel under the cursor owns the wheel. The profile dropdown shows up to 15 names and keeps New Profile visible. An outside click dismisses the dropdown without activating the underlying control.

On CB, the overlay consumes queued mouse and keyboard events at tick entry and before drawing while open. Drawing and hit testing share the half-resolution projection and canvas transform. Enter or Escape commits a text edit. Escape cancels key capture or dismisses a dropdown before closing the menu. Right-click restores a setting's default. When a real screen such as chat or inventory opens, the overlay yields without grabbing the cursor.
