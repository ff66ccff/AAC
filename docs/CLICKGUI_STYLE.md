# AAC ClickGUI style (Raven XD-style floating panels)

The in-game ClickGUI is a set of independent floating panels rather than a fixed single window. Each category panel can be dragged by its header and collapsed/expanded independently; the selected module expands its settings inline. The layout follows Raven XD's panel model while keeping AAC's charcoal/cyan brand palette.

## Layout and input

The [interaction guide](GUI.md) lists the controls and persistence fields. Desktop uses an 820 x 470 canvas, six 124 px floating panels and a 438 x 26 toolbar. At logical widths below 620 or heights below 355, a 412 x 228 canvas keeps three fixed columns on each of two pages. The compact toolbar pins filters and paging above the panels. Desktop positions survive this switch. Use one origin and scale for drawing, pointer input and hit registration.

The bottom strip shows shortcuts, setting labels, numeric bounds and step, capture instructions or binding conflicts. Selected rows retain a rail. Matching rows use an accent underline. Focus uses an outline. An empty result suggests clearing filters. Inactive modes and fixed sliders have no action target. Draw only whole rows. Fade the scroll edges and reduce the wheel step in very short viewports so the tallest setting remains reachable.

Use 140 ms ease-out on hover, 160 ms for panel and settings expansion, 80 ms press feedback and up to 150 ms of deceleration on release. Snap axes independently. Disable travel and shimmer when motion is off. In-game smooth text uses integer scaled sizes of at least 7 logical pixels, with the same metrics for clipping and drawing. Clip by code point and preserve the end of edited text.

## Palette tokens

| Token | ARGB | Use |
| --- | --- | --- |
| scrim | `0x66050709` | Full-screen backdrop |
| panel | `0xF20E1422` | Panel and toolbar fill |
| panel-edge | `0xFF253148` | 1 px outline and dividers |
| header | `0xF5192639` | Panel header strip |
| card | `0xFF151F31` | Key badge, chips |
| input | `0xFF0B1020` | Search, mode, input wells |
| text | `0xFFF2F7FF` | Primary text |
| muted | `0xFFB3C3D9` | Secondary labels |
| dim | `0xFF9BADC8` | Placeholders and disabled chevrons |
| accent | `0xFF67E8F9` | Focus, selection rail, slider fill |
| accent-green | `0xFF34D399` | Enabled dot/tint, gradient start |
| accent-violet | `0xFFA78BFA` | Gradient end |
| selected | `0xFF2A3B4E` | Selected module row |

Accent lines are horizontal emerald → cyan → violet gradients. Text is drawn through `Host.textSmooth` with ellipsis trimming when a label exceeds its slot.

## State and verification

- Category entries in `clickGuiLayout` accept both legacy `[x,y]` and `[x,y,open,scroll]`. Global UI preferences include recent module IDs, favorites, recent ARGB values, motion, sound and theme. Search scroll never replaces the unfiltered offsets.
- `ClickGuiStateTest` and `ClickGuiInteractionTest` cover dragging, snapping, deceleration, persistence, filtering, HSV, alpha, HEX and stepped numbers.
- `ClickGuiInputTest` drives both LWJGL input paths with synthetic events. It covers profile and popup isolation, compact paging, keyboard navigation, binding conflicts, held keys and audio samples.
- `ClickGuiViewTest` advances a deterministic clock, checks text and hit bounds at both locales and measures the warmed headless view over 1,000 frames with 99 modules. The limit is 512 bytes per frame. The probe excludes the GL host, font atlas, real device input and audio.
- Manual checks still required include in-world GL state and blur, perceived animation and sound timing, localized glyph clarity at 2x, Windows DPI and Minecraft GUI Scale 1 through 4. Synthetic logical sizes do not verify physical displays.

## P1.1 manual follow-up

- Localization and scale remain open. Compare Chinese regular and bold glyphs, ellipses, long labels, numeric bubbles and the last visible row at 854 x 480 and 427 x 240. Record actual display DPI and GUI scale for each capture.
- Optional sound remains open for listening tests. The muted default, volume, three distinct 30 ms PCM cues and zero-volume output have automated checks. Check perceived latency, rhythm and device fallback in the client.
- Compare the default brand palette and the three blur levels over bright and dark scenes with a framebuffer. Check the scrim fallback separately on CB.
