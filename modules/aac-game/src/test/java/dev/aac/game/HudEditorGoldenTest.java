package dev.aac.game;

import dev.aac.core.i18n.I18n;
import dev.aac.core.i18n.Language;
import dev.aac.core.modules.hud.HudLayout;
import dev.aac.core.ui.HudEditorState;
import dev.aac.core.ui.HudRenderLayout;
import dev.aac.core.ui.HudSnapModel;
import dev.aac.core.ui.HudWidgetRegistry;
import dev.aac.game.ui.ClickGuiView;
import org.junit.jupiter.api.Test;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Locale;

import static dev.aac.core.ui.HudEditorState.CLOCK;
import static dev.aac.core.ui.HudEditorState.COMPASS;
import static dev.aac.core.ui.HudEditorState.COORDS;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Ordered drawing inputs, before rasterization. Review changes to each UTF-8 fixture as text. */
final class HudEditorGoldenTest {
    private static final int WIDTH = 480;
    private static final int HEIGHT = 270;
    private final HudEditorState state = new HudEditorState();

    @Test
    void english() throws IOException {
        Frame frame = new Frame(WIDTH, HEIGHT, Language.EN_US);
        frame.widget(CLOCK, 1);
        frame.widget(COMPASS, 1);
        frame.matches("en_us");
    }

    @Test
    void chinese() throws IOException {
        Frame frame = new Frame(WIDTH, HEIGHT, Language.ZH_CN);
        frame.widget(CLOCK, 1);
        frame.widget(COMPASS, 1);
        frame.matches("zh_cn");
    }

    @Test
    void fractionalScale() throws IOException {
        Frame frame = new Frame(WIDTH, HEIGHT, Language.EN_US);
        frame.widget(CLOCK, 1.5);
        frame.widget(COMPASS, 1.5);
        frame.matches("scaled");
    }

    @Test
    void selectedBeforeMovement() throws IOException {
        pressClock(WIDTH, HEIGHT);
        clockFrame().matches("selected");
    }

    @Test
    void dragPreservesPointerOffset() throws IOException {
        dragClock(197, 96, WIDTH, HEIGHT);
        clockFrame().matches("dragging");
    }

    @Test
    void releaseKeepsPosition() throws IOException {
        dragClock(197, 96, WIDTH, HEIGHT);
        state.endDrag();
        clockFrame().matches("released");
    }

    @Test
    void smallScreenClampsDrag() throws IOException {
        dragClock(500, 28, 320, 120);
        Frame frame = new Frame(320, 120, Language.EN_US);
        frame.widget(CLOCK, 1);
        frame.widget(COORDS, 1.5);
        frame.matches("small");
    }

    @Test
    void emptyAfterReset() throws IOException {
        dragClock(197, 96, WIDTH, HEIGHT);
        state.reset();
        new Frame(WIDTH, HEIGHT, Language.EN_US).matches("empty");
    }

    @Test
    void bothCenterGuidesAtThreshold() throws IOException {
        // With the (11, 5) grab offset, (232, 134) centers the 38x12 clock.
        snapPreview(238, 128).matches("center-guides");
    }

    @Test
    void onePixelPastXThresholdDropsVerticalGuide() throws IOException {
        snapPreview(239, 128).matches("horizontal-guide");
    }

    private OverlayRenderer.Hit pressClock(int width, int height) {
        Frame frame = new Frame(width, height, Language.EN_US);
        OverlayRenderer.Hit hit = frame.widget(CLOCK, 1);
        assertTrue(hit.contains(151, 25));
        assertTrue(state.beginDrag((String) hit.payload, 151, 25,
                (int) hit.x, (int) hit.y, (int) hit.w, (int) hit.h));
        return hit;
    }

    private OverlayRenderer.Hit dragClock(int x, int y, int width, int height) {
        OverlayRenderer.Hit hit = pressClock(width, height);
        assertTrue(state.drag(x, y, (int) hit.w, (int) hit.h, width, height));
        return hit;
    }

    private Frame clockFrame() {
        Frame frame = new Frame(WIDTH, HEIGHT, Language.EN_US);
        frame.widget(CLOCK, 1);
        return frame;
    }

    // The editor currently drags freely. Derive preview guides from the separate snap model.
    private Frame snapPreview(int pointerX, int pointerY) {
        OverlayRenderer.Hit hit = dragClock(pointerX, pointerY, WIDTH, HEIGHT);
        int w = (int) hit.w;
        int h = (int) hit.h;
        int[] raw = state.position(CLOCK);
        int[] snapped = HudSnapModel.position(raw[0], raw[1], w, h, WIDTH, HEIGHT, HudSnapModel.THRESHOLD);
        state.place(CLOCK, snapped[0], snapped[1], w, h, WIDTH, HEIGHT);
        Frame frame = clockFrame();
        frame.record("unsnapped %d %d", raw[0], raw[1]);
        HudLayout.Box center = HudLayout.center(WIDTH, HEIGHT, w, h);
        if (snapped[0] == center.x) frame.record("guide-x %d 0 %d", WIDTH / 2, HEIGHT);
        if (snapped[1] == center.y) frame.record("guide-y %d 0 %d", HEIGHT / 2, WIDTH);
        return frame;
    }

    private final class Frame implements ClickGuiView.Host {
        private final StringBuilder commands = new StringBuilder();
        private final int width;
        private final int height;
        private final Language language;

        Frame(int width, int height, Language language) {
            this.width = width;
            this.height = height;
            this.language = language;
            record("viewport %dx%d %s active=%s layoutEmpty=%s", width, height, language.id(),
                    state.dragging(), state.isEmpty());
        }

        // Stable localized sample content replaces live widget data.
        OverlayRenderer.Hit widget(String id, double scale) {
            HudWidgetRegistry.Widget widget = HudWidgetRegistry.byId(id);
            String label = I18n.get().tr(language, "hud." + id);
            float size = OverlayRenderer.hudTextSize(10, 10, scale);
            HudRenderLayout.Slot slot = HudRenderLayout.textLine(widget.defaultX, widget.defaultY,
                    Math.round(measureText(label, size, false)), OverlayRenderer.hudLineHeight(size));
            HudLayout.Box box = OverlayRenderer.placeWidget(state, id, width, height,
                    slot.width, slot.height, slot.x, slot.y, null, 0, 0);
            OverlayRenderer.Hit hit = OverlayRenderer.drawWidgetOutline(this, id, box.x, box.y, box.width, box.height);
            record("hit %d %s %s %s %s %s", hit.kind, hit.payload, hit.x, hit.y, hit.w, hit.h);
            record("label %s %s", size, label);
            return hit;
        }

        void matches(String name) throws IOException {
            OverlayRenderer.drawHudEditorHint(this, width, height, "F4");
            String path = "/golden/hud-editor/" + name + ".txt";
            InputStream stream = getClass().getResourceAsStream(path);
            assertNotNull(stream, path);
            StringBuilder expected = new StringBuilder();
            try (BufferedReader reader = new BufferedReader(new InputStreamReader(stream, StandardCharsets.UTF_8))) {
                String line;
                while ((line = reader.readLine()) != null) expected.append(line).append('\n');
            }
            assertEquals(expected.toString(), commands.toString(), path);
        }

        void record(String pattern, Object... args) {
            commands.append(String.format(Locale.ROOT, pattern, args)).append('\n');
        }

        @Override
        public float measureText(String text, float size, boolean bold) {
            // At 9px, ASCII advances 6px and CJK 9px. No system font or antialiasing.
            return text.codePoints().map(c -> c < 128 ? 6 : 9).sum() * size / 9f;
        }

        @Override
        public void rect(float x, float y, float w, float h, int color) {
            record("rect %s %s %s %s #%08X", x, y, w, h, color);
        }

        @Override
        public void textSmooth(String s, float x, float y, float size, boolean bold, int color) {
            record("text %s %s %s bold=%s #%08X %s", x, y, size, bold, color, s);
        }

        @Override
        public void addHit(int kind, Object payload, float x, float y, float w, float h) {
            throw new AssertionError("Unexpected transformed hit");
        }

        @Override
        public void setTransform(float tx, float ty, float scale) {
            throw new AssertionError("Unexpected transform");
        }

        @Override
        public void roundRect(float x, float y, float w, float h, float radius, int color) {
            throw new AssertionError("Unexpected rounded rectangle");
        }

        @Override
        public void gradientRectH(float x, float y, float w, float h, int left, int right) {
            throw new AssertionError("Unexpected gradient");
        }
    }
}
