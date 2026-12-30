# AAC ClickGUI style

Design target for the in-game overlay. Use flat charcoal surfaces, fine dividers and compact rows. Let a narrow cyan-to-periwinkle rail mark the current selection. The switch position always tells the player whether the module is running.

## Palette

Colors are straight-alpha `0xAARRGGBB`. Only the backdrop is translucent, so world brightness cannot change text contrast.

| Token | ARGB | Use |
| --- | --- | --- |
| scrim | `0x99000000` | Full screen behind the window |
| root | `0xFF09090B` | Window background, switch thumb |
| sidebar | `0xFF101013` | Category column, footer |
| card | `0xFF18181B` | Header, modules, settings rows |
| card-hover | `0xFF27272A` | Hot row or chip |
| selected | `0xFF202E39` | Current category and module |
| border | `0xFF323238` | Decorative 1 px outlines and dividers |
| input | `0xFF111115` | Search, mode and bind wells |
| text | `0xFFFAFAFA` | Primary names, labels and values |
| muted | `0xFFA1A1AA` | Descriptions, hints, inactive labels |
| accent-start | `0xFF67E8F9` | Gradient start, focus ring |
| accent-end | `0xFFA5B4FC` | Gradient end |
| switch-on | `0xFF67E8F9` | Enabled track |
| switch-off | `0xFF82828E` | Off track, slider remainder, control edges |

## Type and shape

- Use the game's pixel font at 1x. Body, values, hints and chips use 9 px regular (400) in a 12 px line. AAC and the module heading use 9 px bold (700) in a 16 px line. Use built-in bold if available, otherwise regular in `text`. No fractional scaling or shadow.
- Center glyphs vertically at `y + floor((h - fontHeight) / 2)`. Measure the styled, localized string with the renderer. Trim whole characters to fit with ASCII `...` and expose the full label in the footer on hover or focus. Scroll typed text horizontally to keep the caret visible.
- Spacing scale in logical px is 2, 4, 6, 8, 12, 16, 24, 32. Use 4 between categories or settings, 6 between modules, 8 between chips and 12 at the outer header edges. Radii are 8 for the shell, 4 for cards and chips, 2 for tracks and half the height for switches and thumbs.

## Reference layout

All rectangles are `(x, y, width, height)` in scaled pixels with a top-left origin and exclusive right and bottom edges. At 1280 x 747 the **screen** rectangle is `(330,173,620,400)`. Floor each half-margin. All rectangles below are **window-local**. Add the origin once for drawing and subtract it once for hit testing. Strokes sit inside bounds.

| Region | Rectangle | Content |
| --- | --- | --- |
| Header | `(0,0,620,44)` | `AAC` and muted `ClickGUI` in `(12,8,96,28)`, 8 px apart |
| Search | `(116,8,244,28)` | Left inset 8, muted `Search...` when idle, 1 px caret when active. Query spans categories |
| HUD chip | `(368,8,44,28)` | Open HUD editor |
| Profile chip | `(420,8,128,28)` | `P: default`, cycle profiles |
| Language chip | `(556,8,52,28)` | Locale ID such as `EN_US`, cycle languages |
| Sidebar | `(0,44,104,324)` | Six categories |
| Modules | `(104,44,168,324)` | Scroll clip `(112,56,152,300)` |
| Settings | `(272,44,348,324)` | Fixed summary, scroll clip `(284,104,324,252)` |
| Footer | `(0,368,620,32)` | Context hint `(12,368,488,32)`, right-aligned `MENU: ~` key pill, then brand string |

Draw 1 px dividers at y = 43 and 368, and at x = 103 and 271 within the body. Center chip text with 8 px horizontal padding. Search and chips use their full rectangles as targets.

### Lists and settings

Use zero-based indices. Subtract the respective pane's pixel scroll only from its rows. Clamp each offset to `0..max(0, contentHeight - clipHeight)`, excluding the last gap. Clip both pixels and targets to that pane. Wheel over a pane scrolls it independently.

- **Categories** use `(8,56 + 36i,88,32)` in Combat, Movement, Render, World, Inventory, HUD order. Inset names 12 from the left and 8 from the right. Click selects.
- **Modules** use `(112,y,152,28)` where `y = 56 + 34i - moduleScroll`. Nine fit at rest. Place the name in `(124,y,98,28)` and switch at `(230,y+7,26,14)`. Hover selects and keeps the details visible when the pointer leaves. Left-click anywhere in the row toggles once. Show `No matches` in the first slot for an empty list.
- **Summary** uses title `(284,56,224,16)`, muted description `(284,76,324,16)` and bind chip `(516,52,92,24)`. Replace the key name with `Press key...` during capture. Without a selection show `Select a module` in the title slot and omit controls.

Start `y = 104 - settingsScroll`. Traverse visible settings in registration order, advancing by row height + 4. The following control rectangles share the window origin.

| Kind | Card and label | Control and hit area |
| --- | --- | --- |
| Bool | `(284,y,324,32)`, label `(296,y,266,32)` | Switch `(570,y+9,26,14)`. Click row to toggle |
| Mode | `(284,y,324,32)`, label `(296,y,176,32)` | Center value in `(480,y+4,116,24)`. Click row to cycle. Show muted `-` and disable if empty |
| Number | `(284,y,324,52)`, label `(296,y+4,204,20)` | Right-align value in `(508,y+4,88,20)`. Track `(296,y+34,300,4)`, drag target `(292,y+24,308,24)` |

Map x = 296..596 to min..max, clamp and snap to the setting step. Fill to `c = 296 + round(300 * fraction)`. Draw a `text` thumb with a 1 px `root` rim at `(c-5,y+31,10,10)`. Lock at the left if max <= min. Right-click any active setting target to reset it. Show the matching action in the footer, for example `Drag to adjust / RMB reset`.

## States and rendering checks

- Idle categories have a transparent fill. Header action chips use `input` with a 1 px `border`. Idle module and setting rows use `card`. Hover uses `card-hover` and primary text. Selection keeps `selected` plus a vertical gradient rail `(x+4,y+6,2,h-12)`, even on hover. Add a 1 px inner `switch-off` outline on selected hover. Focus or capture takes priority with a 2 px `accent-start` outline. Give inputs a 1 px `switch-off` edge at rest.
- For either switch at `(s,t)`, use a 10 x 10 dark thumb at `(s+2,t+2)` when off and `(s+14,t+2)` when on. Use the matching solid track. Off modules use muted names until hovered or selected. Selection never changes the thumb.
- Limit gradients to selection rails (top to bottom) and slider fill (left to right). Draw untextured GL11 quads with smooth vertex colors or 1 px interpolated strips. Approximate corners with mirrored, inset horizontal strips. Use integer edges, straight-alpha blending and a scissor per scroll clip. Restore texture, color, shade, blend and scissor state after drawing. Use text and quads only.
- Target at least 4.5:1 for text and 3:1 for essential controls. On `selected`, text measures 13.31:1, muted 5.42:1 and the off track 3.66:1. The dark thumb reaches 5.24:1 when off and 13.73:1 when on. Verify focus, rail and thumb position in grayscale, long localized names, slider endpoints and the last scrolled row over both bright and dark worlds.
