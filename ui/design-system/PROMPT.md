# Task: AAC UI Design System & Component Gallery (static front-end, no app logic)

Work ONLY inside this isolated directory `E:\personal\Temp\opencode\aac-design-system`. Do not read or modify any other directory.

## Objective
Using our final AAC Injector desktop UI screenshots (`shots/injector/`) and AAC overlay menu previews (`shots/clickgui/`), plus the AAC brand assets (`branding/`) and Vape/Drip Lite visual reference stills (`references/`, mood/layout only), design and build a polished, self-contained **AAC UI Design System & Component Gallery** as a static HTML/CSS/JS site under `deliverables/`.

This is pure visual/UI design work: no game logic, no injection code, no backend. Original AAC product identity: **AAC / Aether Assist Client**; midnight-blue base (#080C16 / #0B1020 / #0E1422 / #111827), AAC emerald #34D399 -> cyan #67E8F9 -> violet #A78BFA accents, angular A + central diamond mark, rounded tiles, subtle 1px borders, restrained ambient glows. Do not copy third-party trademarks/logos/text.

## Deliverables
1. `deliverables/index.html` + `deliverables/styles.css` + optional `deliverables/app.js` (no external CDN dependency; opens directly from file://):
   - Hero/brand section with AAC logo mark (use SVG from branding/ or inline vector), wordmark, short design principles.
   - **Design tokens** section: color palette swatches (surfaces, text, brand gradient stops, semantic success/warn/danger), typography scale, radii, spacing, elevation/glow, border treatments. Show tokens/copyable variable names.
   - **Component gallery** with real interactive HTML/CSS states (clickable toggles/switches, segmented mode pill, sliders with live value update, buttons primary/secondary/disabled/hover/pressed, client/process row selected/hover/scroll states, status pills, search input with focus, category tabs/rail items, setting cards, keybind pill, toast/error/success/empty/loading-progress states). Match the visual language of our final screenshots rather than inventing a different product.
   - **Screen composition showcase** embedding the actual screenshots from `../shots/injector/` and `../shots/clickgui/` in a clean gallery with captions and annotations of layout hierarchy; include responsive side-by-side/stacked layout.
   - **Motion & accessibility notes**: documented hover/press transitions, focus-visible states, contrast/legibility guidelines, DPI/scaling guidance.
   - Responsive desktop/tablet layout; dark-first (optional light token preview is fine but not required). Must look premium and cohesive, not a generic template.
2. `deliverables/BRAND_ASSETS/`:
   - Clean SVG exports/variants based on our existing logo: full color logo, monochrome/white mark, compact mark with transparent background, wordmark lockup (AAC / Aether Assist Client), and a wide README/social banner SVG. Keep existing palette and angular A + diamond geometry. Include `preview.html` showing them on dark/light backgrounds.
3. `deliverables/DESIGN_SYSTEM.md`:
   - Concise spec documenting palette tokens, typography, spacing/radii, component states, layout guidelines for desktop loader (520x578 logical) and overlay menu (responsive virtual canvas), and do/don't guidelines for future UI work.
4. `deliverables/README.md`: how to open the gallery and list of files.

## Quality bar & verification
- No external network/CDN at runtime; fonts should use safe system stacks (e.g. Segoe UI / Microsoft YaHei UI / system-ui) with optional local font fallback.
- Render and visually inspect the HTML: use a headless browser/screenshot method available on Windows (e.g. Chrome/Edge --headless --screenshot) to capture `deliverables/shots/gallery-desktop.png`, `gallery-mobile.png`, and component closeups; inspect them with your image tool and iterate on visual flaws, spacing, alignment, contrast, responsiveness.
- Verify all local links/assets resolve (relative paths), no JS console errors if possible, keyboard focus visible, and HTML/CSS is well-formed. Do not use external images beyond the local shots/branding.
- Report files created, design decisions, screenshot verification, and any limitations.
