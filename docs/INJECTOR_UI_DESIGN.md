# AAC desktop utility design

Use an **820 x 540 client area** at 96 DPI, inside the native Windows frame. Keep native window controls. Lay out in device-independent pixels and round shared edges after DPI scaling. Show the selected client and its PID next to the action so the user can verify the target at a glance.

## Visual system

Share the [ClickGUI palette](CLICKGUI_STYLE.md) in straight-alpha ARGB. Keep the page flat, with one outlined card per client and a single bright action.

| Tokens | ARGB in order |
| --- | --- |
| root / sidebar / card | `0xFF09090B` / `0xFF101013` / `0xFF18181B` |
| card-hover / selected | `0xFF27272A` / `0xFF202E39` |
| border / input / control edge | `0xFF323238` / `0xFF111115` / `0xFF82828E` |
| text / muted | `0xFFFAFAFA` / `0xFFA1A1AA` |
| accent-start / accent-end | `0xFF67E8F9` / `0xFFA5B4FC` |
| success / error | `0xFF6EE7B7` / `0xFFFDA4AF` |

Use Segoe UI with system fallback for Chinese. Title 20/28 px semibold, section and client names 16/24 semibold, buttons 14/20 semibold, body 14/20 regular, PID and status 12/16 regular. Semibold is 600 and regular is 400. Use the existing UI language throughout. English labels below illustrate content.

Use a 4 px base, 8 px row gaps, 12 px control padding, 16 px card padding and 24 px outer gutters. Use 10 px card radii, 8 px button radii, fully rounded pills and 1 px inset borders.

## Layout

Rectangles are `(x, y, width, height)` from the client area's top left. Center single-line content vertically. All state changes keep the same geometry.

| Region | Bounds | Content |
| --- | --- | --- |
| Header | `(0,0,820,64)` | `sidebar` fill. Title `AAC / Injector` at `(24,18,500,28)`. Global status pill `(652,18,144,28)` |
| List heading | `(24,84,620,32)` | `Detected clients (3)`. Set count from the list. Secondary `Refresh (F5)` button `(660,84,136,32)` |
| List viewport | `(24,128,772,232)` | Three 72 px cards with two 8 px gaps. Scroll within this area only |
| Activity | `(24,376,772,76)` | `input` fill. Result summary `(40,384,740,20)`, selectable scrollable log `(40,408,740,36)` |
| Action bar | `(0,468,820,72)` | `sidebar` fill and top divider. Selected name and PID `(24,484,552,40)`. Primary `Inject selected` button `(596,484,200,40)` |

**Client cards.** For zero-based row i, use `y = 128 + 80i - scroll` and card `(24,y,760,72)`. Reserve the rightmost 12 px of the viewport for scrolling. Clamp scroll to `0..max(0, 80 * count - 240)`. Clip drawing and hit testing to the viewport.

- Use a 16 px radio marker at `(40,y+28)`, client name `(72,y+12,524,24)`, muted `PID 12345` at `(72,y+40,524,16)` and reported client status in `(612,y+22,156,28)`. Truncate long names with an ellipsis and expose the full name on hover and focus. Keep the PID visible.
- Click the whole card to select one client. Idle uses `card` and `border`, hover uses `card-hover`. Selection persists on hover with `selected`, a filled radio center and a 3 px vertical accent gradient at `(28,y+12,3,48)`. The global pill describes the utility and the row pill describes that client.
- Keep selection by PID across automatic refreshes. Initially select the first detected client. If the selected client disappears, clear the selection, show `Select a client` and disable the action until the user selects again.

## Feedback and controls

Use `input` pills with a 6 px dot and an explicit label in the same semantic color. Keep the latest result in the activity area across background refreshes. Include the relevant PID in each result.

| State | Global pill | List and activity | Primary action |
| --- | --- | --- | --- |
| Initial loading | Scanning, accent-start | Three static placeholder cards, `Looking for clients...` | Disabled |
| Empty | No clients, muted | Center `No clients detected` and `Open Minecraft, then refresh.` in the viewport. Keep Refresh available | Disabled |
| Ready | Ready, accent-start | Show cards and mirror the selected name and PID in the action bar | Enable with a valid selection |
| Working | Working, accent-start | Hold selection and PID steady. Disable refresh and selection changes while busy | Disabled, `Working...` |
| Success | Complete, success | Keep the target visible. Show `Completed for PID 12345. Return to the game and press Home.` | `Done`, disabled for the completed target |
| Error | Failed, error | Keep the list and log. Show a short reason and recovery hint. Use `Refresh failed` for a scan error | `Retry` only for a still-valid failed action. Use Refresh for scan errors |

Draw the primary button with a left-to-right accent gradient and `root` text. Hover adds a 1 px light inner stroke. Press moves the label down 1 px. Disabled uses solid `card` and `muted` text. Refresh uses `input` with a control edge and `card-hover` on hover. Focus adds a 2 px cyan ring separated by a 2 px dark gap, inset where the viewport clips.

Tab through Refresh, list, log and action. Arrow keys move selection and scroll it into view. Enter or Space activates the focused button. Expose selection, button availability and status changes to assistive technology. Check at 100%, 125% and 150% DPI with long Chinese and English names. Dark button text reaches at least 9.98:1 across the gradient. Muted text on cards reaches 6.91:1. Confirm that labels, radio position and focus remain readable in grayscale.
