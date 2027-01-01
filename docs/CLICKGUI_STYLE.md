# AAC ClickGUI style (Raven XD-style floating panels)

The in-game ClickGUI is a set of independent floating panels rather than a fixed single window. Each category panel can be dragged by its header and collapsed/expanded independently; the selected module expands its settings inline. The layout follows Raven XD's panel model while keeping AAC's charcoal/cyan brand palette.

## Canvas and scale

- Logical canvas: `820 x 470`, top-left origin. Uniform scale is `min(2, (w - 8) / 820, (h - 8) / 470)` and the canvas is centered in the scaled screen; a `0x66050709` scrim covers the full screen behind it.
- All coordinates below are canvas coordinates. Input layers convert mouse pixels with the same origin/scale before starting a drag, while hit rectangles are registered in the same transform as drawing.

## Floating toolbar

- Default rectangle `(12, 6, 344, 26)`, rounded 3, draggable from any non-control area.
- Content, left to right: AAC mark + `AAC`; search field `(x+48, y+4, 86, 18)`; profile chip `(x+138, 4, 74, 18)` showing active profile; language chip `(x+216, 4, 26, 18)`; `HUD` chip `(x+246, 4, 30, 18)`; menu-key chip `(x+280, 4, 30, 18)`; `R` reset-positions chip `(x+314, 4, 14, 18)`.
- The profile dropdown opens under the profile chip (clamped inside the canvas), shows up to 8 sorted profiles with wheel scrolling, then `+ New Profile` and a `MENU: <key>` row. Clicking outside dismisses it without activating anything behind it.

## Category panels

- Default positions: `x = 12 + 134 * categoryIndex`, `y = 44`, in `COMBAT, MOVEMENT, RENDER, WORLD, INVENTORY, HUD` order. Positions are clamped so a panel never leaves the canvas; the toolbar clamps to `820 - 344` by `470 - 26`.
- Width `124`, header height `22`. An open panel's body height is `min(contentHeight, 470 - y - 22 - 12)`; a collapsed panel is header-only.
- Header: chevron at `px + 10`, category icon at `px + 20`, localized name from `px + 35`, `enabled/total` count right-aligned. The chevron (`px + 2 .. px + 20`) toggles collapse; the rest of the header is a drag surface. Right-clicking a header also toggles collapse. Collapsing a category clears its selected module.
- When the header is dragged past ~2.5 px the panel follows the pointer offset and stays clamped; a press that does not move is treated as a click and leaves the panel in place.
- Body rows start at `y + 26` with `5 px` side padding (`bodyWidth = 114`). Wheel over a panel scrolls its rows by 16 px steps and is clamped to `ceil(contentHeight - viewport)`; a 1 px accent thumb tracks the scroll at the right edge. Panels only register hits for fully visible rows.
- Overlapping panels stack in category order; the panel drawn later owns clicks in the overlap.

## Module rows and inline settings

- Module rows are 17 px high with a 2 px gap. Running modules show a green dot and tinted row; the selected module uses the `selected` fill with a 2 px accent rail. Key-bound modules show a compact key badge before the right chevron.
- Left-click a module row toggles the module; clicking its right chevron (`x + w - 15 .. x + w`) selects or deselects it without toggling. Right-clicking a module selects it.
- The selected module renders directly below its row: a key-binding row first, then every visible setting in registration order, then a 4 px spacer. Row heights: boolean/mode/key/color `17`, text `25`, number `27`.
- Boolean: label + 18x9 capsule switch. Mode: label + 40 px pill that cycles modes. Number: label/value plus a full-body-width 3 px track with the same drag mapping as before (right-click resets). Key: capture pill (`Press key...` while listening). Color: swatch + hex plus palette cycling. Text: inline input box with `|` caret while editing.
- Text and key captures are exclusive; Escape cancels capture before it can close the menu.
- Panels stack in `ClickGuiState.panelOrder()`. Dragging a panel raises it to the front (last in draw order), so it receives clicks above panels it overlaps. Reset restores the default category order.
- While the search box contains text, panels with matching modules render expanded even if the player collapsed them; clearing the search restores the previous collapsed state.
- Panel positions keep at least `PANEL_BOTTOM_RESERVE = 48 px` below the header, so an open panel cannot spill past the canvas bottom.
- Hovering a panel header, toolbar chip, module row, inline setting row or dropdown row brightens that element's surface/edge/label. Pointer coordinates come from optional `Host.hasPointer()/pointerX()/pointerY()` default hooks, so preview and headless hosts need no change.

## Palette tokens

| Token | ARGB | Use |
| --- | --- | --- |
| scrim | `0x66050709` | Full-screen backdrop |
| panel | `0xF2111828` | Panel and toolbar fill |
| panel-edge | `0xFF26344C` | 1 px outline and dividers |
| header | `0xF5192639` | Panel header strip |
| card | `0xFF17243A` | Key badge, chips |
| input | `0xFF0B1020` | Search, mode, input wells |
| text | `0xFFF2F7FF` | Primary text |
| muted | `0xFFB3C3D9` | Secondary labels |
| dim | `0xFF7F93AD` | Placeholders and disabled chevrons |
| accent | `0xFF67E8F9` | Focus, selection rail, slider fill |
| accent-green | `0xFF34D399` | Enabled dot/tint, gradient start |
| accent-violet | `0xFFA78BFA` | Gradient end |
| selected | `0xD92A3B4E` | Selected module row |

Accent lines are horizontal emerald → cyan → violet gradients. Text is drawn through `Host.textSmooth` with ellipsis trimming when a label exceeds its slot.

## Layout persistence

- `ClickGuiState.layoutToMap()` serializes `{"toolbar":[x,y],"combat":[x,y],...}`. `OverlayRenderer` stores it under the `clickGuiLayout` key in `<aac.home>/config.json` while preserving other keys such as `menuKey`.
- Saves are debounced (600 ms after the last drag) while the menu stays open, with an immediate save on release of the reset chip and when the menu closes. Positions load the next time the menu opens; malformed or unknown entries are ignored and clamped.
- The `R` toolbar chip restores every panel and the toolbar to defaults.

## Verification

- `ClickGuiStateTest` covers default/clamped positions, drag threshold and grab offset, toolbar clamping, right-click-independent reset and JSON round-trip.
- `ClickGuiInputTest` drives the real view/input path: fractional-scale dragging and hit testing, header drag and chevron/right-click collapse, overlap ordering, inline settings editing/slider drag, independent panel/profile scrolling, reset and config persistence.
- Java2D previews (`oob=0` hit bounds) exercise 300x170 up to 1280x747, Chinese labels, search filtering, scrolled lists and expanded modules.
