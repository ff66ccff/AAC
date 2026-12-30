# AAC UI Design System

## Identity

AAC stands for **Aether Assist Client**. The visual language combines midnight-blue application surfaces, rounded tiles, angular linework, and a restrained emerald-to-cyan-to-violet accent.

Use the existing geometry in BRAND_ASSETS/logo-mark.svg for the angular A and central diamond. Use logo.svg for full-color product surfaces. The asset exports in BRAND_ASSETS are local and require no font or network dependency.

## Palette

| Token | Value | Use |
| --- | --- | --- |
| --canvas | #080C16 | Page or virtual-canvas background |
| --shell | #0B1020 | Loader shell, search field, empty-state panel |
| --panel | #0E1422 | Cards and settings groups |
| --tile | #111827 | Token tiles and raised controls |
| --control | #151F31 | Inputs, secondary buttons, setting rows |
| --text | #F2F7FF | Primary text |
| --body | #CDD9ED | Descriptions and labels |
| --muted | #9BADC8 | Supporting text |
| --emerald | #34D399 | Brand gradient start and enabled state |
| --cyan | #67E8F9 | Focus, active labels, interactive accent |
| --violet | #A78BFA | Brand gradient end and keybind accents |
| --success | #64EBC0 | Connected, selected, completed |
| --warning | #F7C56B | Pending or caution |
| --danger | #FF8999 | Error state |

The brand gradient is linear-gradient(105deg, #34D399, #67E8F9 52%, #A78BFA). Use it for primary actions and selected outlines. Keep glows localized to an edge or icon.

## Typography

Use "Segoe UI", "Microsoft YaHei UI", system-ui, sans-serif for interface copy. Use Consolas, "SFMono-Regular", monospace for variables and numeric values.

- Display 56 px desktop, 38 px mobile
- Section title 26 px desktop, 21 px mobile
- Component title 17 px
- Body 14 px
- Caption 12 px

Use semibold weight for titles and controls. Keep supporting copy at normal weight and a muted color.

## Geometry

- Spacing follows a 4 px base. Common steps are 4, 8, 12, 16, 20, 24, 32, and 48 px.
- Small controls use 6 px radius.
- Fields and rows use 10 px radius.
- Cards use 16 px radius.
- Pills use 999 px radius.
- Borders are 1 px and low-contrast. Use #253148 as the default line.
- Shadows are broad and quiet. Avoid hard black outlines around every child.

## Components

### Toggle

A 38 × 21 px track has a 15 px thumb. Enabled uses the emerald-cyan ramp. Disabled uses a slate track. The thumb travels 17 px. Provide role="switch", aria-checked, and a visible text label.

### Segmented control

Group options in a dark inset track with one active option. The active option uses a cyan label and a slightly lighter surface. Use aria-pressed per option.

### Slider

Use a 4 px track, a 14 px circular thumb, a gradient fill, and an adjacent value output. Keep the output width stable so rows do not jump as the value changes. Provide a label and a readable value.

### Client or process row

Rows are at least 64 px tall with a rounded tile, a leading icon or cube, a two-line label, and a trailing status. Hover lifts the border and background. Selected rows use a gradient border and a 3 px leading stripe. Keep the selected state readable without color alone.

### Status pill

Pair a short label with a 6 px dot. Use green, slate, amber, and red variants. Keep the pill compact and avoid using it for long messages.

### Search field

Use a 40 px field with the icon inside the left edge. Focus changes the border to cyan and adds a restrained glow. The search input should remain the first interaction in a dense overlay.

### Feedback states

Loading uses a determinate bar and percentage. Empty states use an icon and a next step. Success uses a check and one completion action. Error uses a clear explanation and a recovery action. Toasts confirm local actions without moving the layout.

## Layout guidance

### Desktop loader

Use **520 × 578 logical pixels** as the design reference. Place the identity and close action in the top area, the landscape behind the header, and the client list under a clear heading. Rows should remain readable at 100%, 125%, and 150% display scaling. Put the full-width primary action at the bottom and reserve a compact summary strip immediately above it.

### Overlay menu

Treat the overlay as a responsive virtual canvas. Keep the category rail, module list, and settings panel in that order. Search spans the top. The selected module title, enabled state, decorative plane mark, settings heading, and keybind should remain together. Let the center module list scroll while the rail and footer stay stable. At compact widths, stack or shorten secondary labels while preserving the interaction order.

## Motion and accessibility

- Hover border changes complete in 140 ms.
- Press feedback moves an action 1 px for 80 ms.
- Toggles travel in 160 ms.
- Use a 2 px cyan :focus-visible ring with a 3 px offset.
- Keep normal text at a minimum 4.5:1 contrast. Essential large text and control edges should reach 3:1.
- Pair status color with a label, icon, or shape.
- Respect prefers-reduced-motion by removing travel, shimmer, and smooth scrolling.
- Test keyboard navigation through every sample. Keep the menu button and focused element visible on mobile.

## Do and do not

### Do

- Use midnight surfaces with one clear accent family.
- Reuse the angular A and diamond geometry.
- Keep cards rounded and borders subtle.
- Make selection, focus, loading, and error states explicit.
- Use consistent spacing and stable value columns.
- Check the loader at 520 × 578 logical pixels and the overlay at a compact virtual canvas.

### Do not

- Introduce third-party logos, trademarks, or copied interface text.
- Add network fonts, CDN scripts, or runtime image dependencies.
- Stack multiple bright glows around every component.
- Use color as the only state signal.
- Let labels shift the primary action or keybind position.
- Hide recovery actions inside a toast.

## Files

The gallery in index.html is self-contained in styles.css and app.js. Screenshots are loaded from the supplied shots/ directory. Brand exports and a local preview are in BRAND_ASSETS/.
