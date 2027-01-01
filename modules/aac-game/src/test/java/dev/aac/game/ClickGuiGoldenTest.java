package dev.aac.game;

import dev.aac.core.RootState;
import dev.aac.core.i18n.I18n;
import dev.aac.core.i18n.Language;
import dev.aac.core.state.AacModule;
import dev.aac.core.state.Category;
import dev.aac.core.state.MenuKeyConfig;
import dev.aac.core.state.Setting;
import dev.aac.core.ui.ClickGuiState;
import dev.aac.game.ui.ClickGuiView;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.parallel.Isolated;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.lang.reflect.Field;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.IntConsumer;

import static org.junit.jupiter.api.Assertions.assertIterableEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Snapshot the real view before rasterization, including draw order and hit targets. */
@Isolated("ClickGuiView reads the shared module registry, profile, menu key and language")
class ClickGuiGoldenTest {
    private final RootState root = RootState.get();
    private final List<AacModule> previousModules = new ArrayList<>(root.modules().all());
    private final String previousProfile = root.activeProfile();
    private final Language previousLanguage = I18n.get().language();
    private Object previousMenuKey;
    private final ClickGuiState gui = new ClickGuiState();
    private final RecordingHost host = new RecordingHost();

    @BeforeEach
    void installFixture() throws ReflectiveOperationException {
        previousMenuKey = rootField("menuKeyConfig").get(root);
        rootField("menuKeyConfig").set(root, MenuKeyConfig.inMemory());
        rootField("activeProfile").set(root, "default");
        for (AacModule module : previousModules) root.modules().unregister(module.id());

        // Use existing translation keys with local test data only.
        Sample clock = new Sample("clock", Category.RENDER,
                Setting.bool("shadow", true),
                Setting.number("scale", 1.25, 0.5, 2, 0.25),
                Setting.mode("theme", 0, "Light", "Dark"),
                Setting.color("color", 0xFF3388DD),
                Setting.key("shortcut", 19),
                Setting.text("text", "A long sample label that will be truncated"));
        clock.setEnabled(true);
        root.modules().register(clock);
        root.modules().register(new Sample("watermark", Category.RENDER));
        root.modules().register(new Sample("timer", Category.HUD));
        gui.setOpen(true);
    }

    @AfterEach
    void restoreFixture() throws ReflectiveOperationException {
        for (AacModule module : new ArrayList<>(root.modules().all())) root.modules().unregister(module.id());
        for (AacModule module : previousModules) root.modules().register(module);
        rootField("activeProfile").set(root, previousProfile);
        rootField("menuKeyConfig").set(root, previousMenuKey);
        I18n.get().setLanguage(previousLanguage);
    }

    private static Field rootField(String name) throws NoSuchFieldException {
        Field field = RootState.class.getDeclaredField(name);
        field.setAccessible(true);
        return field;
    }

    @Test
    void expandedSettings() throws IOException {
        gui.selectModule("clock");
        checkFrame("expanded", Language.EN_US, 828, 478);
    }

    @Test
    void collapsedPanelHidesSelection() throws IOException {
        gui.selectModule("clock");
        gui.toggleCategoryOpen(Category.RENDER);
        checkFrame("collapsed", Language.EN_US, 828, 478);
    }

    @Test
    void draggedPanelOverlapsAnotherPanel() throws IOException {
        gui.bringToFront(Category.RENDER);
        gui.beginPanelDrag(Category.RENDER.id(), 330, 55);
        gui.dragPanel(706, 72);
        assertTrue(gui.endPanelDrag());
        checkFrame("dragged", Language.EN_US, 828, 478);
    }

    @Test
    void hoverSecondRow() throws IOException {
        // Canvas coordinates inside the unselected second row, away from its chevron.
        host.x = 340;
        host.y = 97;
        checkFrame("hover", Language.EN_US, 828, 478);
    }

    @Test
    void translatedSearchReopensCollapsedPanel() throws IOException {
        gui.setCategoryOpen(Category.RENDER, false);
        gui.setSearch("\u65f6\u949f");
        checkFrame("search", Language.ZH_CN, 828, 478);
    }

    @Test
    void smallScreenWithChineseLabels() throws IOException {
        gui.selectModule("clock");
        checkFrame("small", Language.ZH_CN, 360, 240);
    }

    private void checkFrame(String scene, Language language, int width, int height) throws IOException {
        I18n.get().setLanguage(language);
        // At time zero the accent pulse is centered and the search caret is visible.
        new ClickGuiView().render(host, gui, false, !gui.search().isEmpty(), width, height, 0L);
        assertGolden(scene + "-" + language.id() + ".txt", host.lines);
    }

    private static void assertGolden(String name, List<String> actual) throws IOException {
        Path recorded = Paths.get("build", "clickgui", name);
        List<String> expected = new ArrayList<>();
        try (InputStream stream = ClickGuiGoldenTest.class.getResourceAsStream("/clickgui/" + name)) {
            if (stream != null) {
                BufferedReader reader = new BufferedReader(new InputStreamReader(stream, StandardCharsets.UTF_8));
                for (String line; (line = reader.readLine()) != null; ) expected.add(line);
            }
            // Keep mismatches for review under build/ without rewriting the checked-in goldens.
            if (stream == null || !expected.equals(actual)) {
                Files.createDirectories(recorded.getParent());
                Files.write(recorded, (String.join("\n", actual) + "\n").getBytes(StandardCharsets.UTF_8));
            }
            assertNotNull(stream, "Missing golden for " + recorded);
        }
        assertIterableEquals(expected, actual, "Compare with " + recorded);
    }

    private static final class Sample extends AacModule {
        private final String id;
        private final Category category;

        Sample(String id, Category category, Setting... settings) {
            this.id = id;
            this.category = category;
            for (Setting setting : settings) add(setting);
        }

        @Override public String id() { return id; }
        @Override public Category category() { return category; }
    }

    private static final class RecordingHost implements ClickGuiView.Host {
        final List<String> lines = new ArrayList<>();
        float x = -1, y = -1;

        @Override public boolean hasPointer() { return x >= 0 && y >= 0; }
        @Override public float pointerX() { return x; }
        @Override public float pointerY() { return y; }

        @Override
        public float measureText(String text, float size, boolean bold) {
            // Fixed advances in em units. No system fonts, antialiasing or window are involved.
            float width = 0;
            for (int i = 0; i < text.length(); i++) {
                width += text.charAt(i) < 128 ? (bold ? 0.6f : 0.55f) : 1f;
            }
            return width * size;
        }

        private void record(String format, Object... args) {
            lines.add(String.format(Locale.ROOT, format, args));
        }

        @Override
        public void setTransform(float tx, float ty, float scale) {
            record("transform %.3f %.3f %.6f", tx, ty, scale);
        }

        @Override
        public void rect(float x, float y, float w, float h, int argb) {
            record("rect %.3f %.3f %.3f %.3f #%08X", x, y, w, h, argb);
        }

        @Override
        public void roundRect(float x, float y, float w, float h, float radius, int argb) {
            record("round %.3f %.3f %.3f %.3f %.3f #%08X", x, y, w, h, radius, argb);
        }

        @Override
        public void gradientRectH(float x, float y, float w, float h, int left, int right) {
            record("gradient %.3f %.3f %.3f %.3f #%08X #%08X", x, y, w, h, left, right);
        }

        @Override
        public void textSmooth(String s, float x, float y, float size, boolean bold, int color) {
            record("text %.3f %.3f %.3f %s #%08X %s", x, y, size, bold ? "bold" : "regular", color, s);
        }

        @Override
        public void addHit(int kind, Object payload, float x, float y, float w, float h) {
            record("hit %d %.3f %.3f %.3f %.3f %s", kind, x, y, w, h, target(payload));
        }

        private static String target(Object payload) {
            if (payload == null) return "-";
            if (payload instanceof String) return (String) payload;
            if (payload instanceof Category) return ((Category) payload).id();
            if (payload instanceof AacModule) return ((AacModule) payload).id();
            if (payload instanceof Setting) return ((Setting) payload).id();
            if (payload instanceof IntConsumer) return "scroll";
            throw new AssertionError("Unknown hit target");
        }
    }
}
