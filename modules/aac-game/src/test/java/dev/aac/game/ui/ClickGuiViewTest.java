package dev.aac.game.ui;

import dev.aac.core.RootState;
import dev.aac.core.i18n.I18n;
import dev.aac.core.i18n.Language;
import dev.aac.core.modules.Modules;
import dev.aac.core.state.AacModule;
import dev.aac.core.state.Category;
import dev.aac.core.state.ModuleManager;
import dev.aac.core.state.Setting;
import dev.aac.core.ui.ClickGuiEditor.Popup;
import dev.aac.core.ui.ClickGuiKeys;
import dev.aac.core.ui.ClickGuiState;
import java.lang.management.ManagementFactory;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class ClickGuiViewTest {
    private final ModuleManager modules = RootState.get().modules();
    private final List<AacModule> old = new ArrayList<AacModule>(modules.all());
    private final Language locale = I18n.get().language();
    private final ClickGuiView view = new ClickGuiView();
    private final ClickGuiState gui = new ClickGuiState();
    private final Probe host = new Probe();
    private final Demo demo = new Demo();

    static final class Demo extends AacModule {
        final Setting flag = add(Setting.bool("flag", false));
        final Setting value = add(Setting.number("speed", .5, 0, 1, .001).visibleWhen(flag::asBool));
        final Setting mode = add(Setting.mode("mode", 0));
        final Setting color = add(Setting.color("color", 0xFFFFFFFF));
        @Override public String id() { return "demo"; }
        @Override public Category category() { return Category.COMBAT; }
    }

    static class Probe implements ClickGuiView.Host {
        float scale, tx, ty, x = -1, y = -1, body;
        int sliders, toggles, disabled, modules, hits, color;
        boolean bubble, check, conflict, empty, capture, isPressed;
        int w, h, panelAlpha;
        boolean collisions;
        final List<float[]> labels = new ArrayList<float[]>();
        Setting dragging;

        @Override public void setTransform(float x, float y, float factor) {
            scale = factor; tx = x; ty = y;
        }
        @Override public boolean hasPointer() { return true; }
        @Override public float pointerX() { return x; }
        @Override public float pointerY() { return y; }
        @Override public boolean pressed() { return isPressed; }
        @Override public boolean dragging(Setting s) { return dragging == s; }
        @Override public void rect(float x, float y, float w, float h, int argb) {}
        @Override public void roundRect(float x, float y, float w, float h, float radius, int argb) {
            if (x == 12 && y == 44 && w == 124) panelAlpha = argb >>> 24;
            if (x == 17 && y == 71 && w == 114) color = argb;
            if (y == 122 && h == 16) bubble = true;
        }
        @Override public void gradientRectH(float x, float y, float w, float h, int left, int right) {}
        @Override public float measureText(String s, float size, boolean bold) {
            float result = 0;
            for (int i = 0; i < s.length(); i++) {
                result += size * (s.charAt(i) > 127 ? 1 : bold ? .65f : .58f);
            }
            return result;
        }
        @Override public void textSmooth(String s, float x, float y, float size, boolean bold, int color) {
            if (check) bounds(x, y, measureText(s, size, bold), size);
            if (collisions) {
                float right = x + measureText(s, size, bold);
                for (float[] b : labels) {
                    if (x < b[2] && right > b[0] && y < b[3] && y + size > b[1]) {
                        fail("text collision at " + x + ", " + y);
                    }
                }
                labels.add(new float[]{x, y, right, y + size});
            }
            if (color == 0xFFFF8999) conflict = true;
            if (s.startsWith("No matches")) empty = true;
            if (s.startsWith("Press a key")) capture = true;
        }
        @Override public void addHit(int kind, Object payload, float x, float y, float width, float height) {
            if (check) bounds(x, y, width, height);
            hits++;
            if (kind == ClickGuiView.HIT_PANEL && x == 12) body = height;
            if (kind == ClickGuiView.HIT_SLIDER) sliders++;
            if (kind == ClickGuiView.HIT_BOOL) toggles++;
            if (kind == ClickGuiView.HIT_MODE) disabled++;
            if (kind == ClickGuiView.HIT_MODULE) modules++;
        }
        void bounds(float x, float y, float width, float height) {
            assertTrue(tx + x * scale >= 0 && ty + y * scale >= 0);
            assertTrue(tx + (x + width) * scale <= w + .1f);
            assertTrue(ty + (y + height) * scale <= h + .1f);
        }
    }

    @BeforeEach void setup() {
        for (AacModule m : old) modules.unregister(m.id());
        modules.register(demo);
        I18n.get().setLanguage(Language.EN_US);
        gui.setOpen(true);
    }

    @AfterEach void restore() {
        for (AacModule m : new ArrayList<AacModule>(modules.all())) modules.unregister(m.id());
        for (AacModule m : old) modules.register(m);
        I18n.get().setLanguage(locale);
    }

    private void draw(long time) {
        host.body = 0;
        host.sliders = host.toggles = host.disabled = host.modules = 0;
        view.render(host, gui, false, false, 828, 478, time);
    }

    @Test void easedExpansionAndCollapseOnlyExposeFullyVisibleTargets() {
        draw(0);
        float closed = host.body;
        gui.selectModule(demo.id());
        draw(10);
        assertEquals(0, host.toggles);
        draw(90);
        float middle = host.body;
        draw(170);
        float full = host.body;
        assertTrue(closed < middle && middle < full);
        assertEquals(1, host.toggles);
        assertEquals(0, host.disabled);
        gui.selectModule(null);
        draw(190);
        assertEquals(0, host.toggles);
        draw(270);
        assertTrue(host.body < full && host.body > closed);
        draw(350);
        assertEquals(closed, host.body);
        gui.setCategoryOpen(Category.COMBAT, false);
        draw(380);
        assertEquals(0, host.modules);
        draw(460);
        assertTrue(host.body > 0 && host.body < closed);
        draw(540);
        assertEquals(0, host.body);
        gui.setCategoryOpen(Category.COMBAT, true);
        draw(560);
        draw(720);
        assertEquals(closed, host.body);
    }

    @Test void changingOpacityReachesThePanelWithoutDimmingLabels() {
        draw(0);
        assertEquals(242, host.panelAlpha);
        gui.preferences().setOpacity(70);
        draw(20);
        assertEquals(179, host.panelAlpha);
        gui.preferences().resetTheme();
        draw(40);
        assertEquals(242, host.panelAlpha);
    }

    @Test void hoverUsesEaseOutWithPressCaptureConflictAndEmptyFeedback() {
        draw(0);
        int idle = host.color;
        host.x = 80;
        host.y = 78;
        draw(10);
        draw(80);
        int half = host.color;
        draw(150);
        assertNotEquals(idle, half);
        assertNotEquals(half, host.color);
        int hot = host.color;
        host.isPressed = true;
        draw(180);
        assertNotEquals(hot, host.color);
        demo.setKeybind(RootState.get().menuKey());
        draw(200);
        assertTrue(host.conflict);
        view.render(host, gui, true, false, 828, 478, 220);
        assertTrue(host.capture);
        gui.setSearch("missing");
        draw(240);
        assertTrue(host.empty);
        assertEquals(0, host.modules);
    }

    @Test void retainedRowsRefreshVisibilityValuesLanguageAndRegistryIdentity() {
        gui.selectModule(demo.id());
        ClickGuiRows cache = new ClickGuiRows();
        List<AacModule> all = modules.all();
        cache.update(gui, all, 41, 1);
        ClickGuiRows.Module first = cache.panels[0].modules.get(0);
        ClickGuiRows.Row row = first.details.get(1);
        assertFalse(row.visible);
        String shown = row.value();
        demo.flag.setBool(true);
        gui.scrollColumnBy(Category.COMBAT, 16, 40);
        for (int i = 0; i < 200; i++) cache.update(gui, all, 41, i + 2);
        assertEquals(1, cache.builds);
        assertSame(first, cache.panels[0].modules.get(0));
        assertSame(row, first.details.get(1));
        assertTrue(row.visible);
        assertSame(shown, row.value());
        demo.value.setNumber(.333);
        assertEquals("0.333", row.value());
        I18n.get().cycle();
        cache.update(gui, all, 41, 300);
        assertEquals(2, cache.builds);
        modules.unregister(demo.id());
        modules.register(new Demo());
        cache.update(gui, all, 41, 301);
        assertEquals(3, cache.builds);
        assertNotSame(demo, cache.panels[0].modules.get(0).module);
    }

    @Test void sliderBubbleAndEllipsisHonorSelectionAndWholeCharacters() {
        demo.flag.setBool(true);
        gui.selectModule(demo.id());
        host.dragging = demo.value;
        draw(0);
        assertEquals(1, host.sliders);
        assertTrue(host.bubble);
        TextFit fit = new TextFit();
        fit.begin(host, 1);
        String label = "ABC\uD83D\uDE00DEFGHIJK";
        String clipped = fit.fit(label, 40, 8, true, false);
        assertEquals("ABC...", clipped);
        assertSame(clipped, fit.fit(label, 40, 8, true, false));
        assertTrue(fit.fit(label, 40, 8, true, true).endsWith("JK"));
    }

    @Test void localizedTextAndHitsStayInsideScaledScreensAndBothPages() {
        for (AacModule m : Modules.createAll()) modules.register(m);
        gui.selectModule(demo.id());
        demo.flag.setBool(true);
        host.check = true;
        for (Language language : Language.values()) {
            I18n.get().setLanguage(language);
            for (int[] dims : new int[][]{{854,480}, {427,240}, {300,170}, {1920,1080}, {1280,747}}) {
                for (int scale = 1; scale <= 4; scale++) {
                    host.w = scale == 1 ? dims[0] : Math.max(320, dims[0] / scale);
                    host.h = scale == 1 ? dims[1] : Math.max(240, dims[1] / scale);
                    for (Popup popup : Popup.values()) {
                        gui.editor().open(popup, popup == Popup.COLOR ? demo.color : demo.value);
                        view.render(host, gui, false, true, host.w, host.h, 100);
                    }
                    gui.editor().close();
                    gui.switchPage();
                    view.render(host, gui, false, true, host.w, host.h, 300);
                }
            }
        }
        assertTrue(host.hits > 1000);
        assertTrue(ClickGuiView.canvasScale(427, 240) >= 1);
    }

    @Test void defaultLayoutsKeepTextSlotsSeparateAtDesktopAndCompactWidths() {
        for (AacModule m : Modules.createAll()) modules.register(m);
        gui.selectModule(demo.id());
        demo.flag.setBool(true);
        demo.setKeybind(ClickGuiKeys.CTRL | ClickGuiKeys.SHIFT | 1003);
        host.collisions = true;
        for (Language language : Language.values()) {
            I18n.get().setLanguage(language);
            for (int[] dims : new int[][]{{854, 480}, {427, 240}, {1648, 948}}) {
                for (int i = 0; i < 2; i++) {
                    host.labels.clear();
                    view.render(host, gui, false, true, dims[0], dims[1], 100);
                    assertTrue(host.labels.size() > 20);
                    gui.switchPage();
                }
            }
        }
    }

    @Test void warmedViewKeepsPerFrameAllocationBoundedWithAllRegisteredModules() throws Exception {
        modules.unregister(demo.id());
        for (AacModule m : Modules.createAll()) modules.register(m);
        gui.selectModule(modules.all().get(0).id());
        Object bean = ManagementFactory.getThreadMXBean();
        Class<?> extension = Class.forName("com.sun.management.ThreadMXBean");
        org.junit.jupiter.api.Assumptions.assumeTrue(extension.isInstance(bean)
                && Boolean.TRUE.equals(extension.getMethod("isThreadAllocatedMemoryEnabled").invoke(bean)));
        java.lang.reflect.Method measure = extension.getMethod("getThreadAllocatedBytes", long.class);
        long tid = Thread.currentThread().getId();
        for (int i = 0; i < 1500; i++) draw(i);
        long before = (Long) measure.invoke(bean, tid);
        for (int i = 0; i < 1000; i++) draw(2000 + i);
        long bytes = (Long) measure.invoke(bean, tid) - before;
        System.out.println("ClickGUI headless view bytes/frame = " + bytes / 1000.0);
        assertTrue(host.hits > 100000);
        assertTrue(bytes < 512000, "bytes/frame = " + bytes / 1000.0);
    }
}
