# AAC UI Design System & Component Gallery

Open index.html directly from the deliverables/ folder in Chrome or Edge. The gallery has no external runtime dependencies.

## Files

- index.html is the accessible gallery and component showcase.
- styles.css contains the tokens, layout, responsive rules, and states.
- app.js adds local interactions for toggles, segmented controls, sliders, client rows, search, feedback, token copying, and screenshot selection.
- BRAND_ASSETS/preview.html previews the local logo variants.
- BRAND_ASSETS/ contains AAC logo and banner SVG exports.
- DESIGN_SYSTEM.md is the concise usage specification.
- shots/ contains verification captures generated for this gallery.

The gallery embeds the supplied AAC screenshots from ../shots/injector/ and ../shots/clickgui/. Reference stills were used for layout and mood study only. No third-party logos, trademarks, text, fonts, or network resources are used at runtime.

## Verification

The page was rendered with headless Chrome at desktop and mobile widths. The visual captures are in shots/gallery-desktop.png, shots/gallery-mobile.png, plus a component closeup. Chrome reported no external network requests and no runtime JavaScript exceptions during the render pass.
