import com.sun.management.ThreadMXBean;
import dev.aac.core.modules.hud.HudLayout;
import dev.aac.core.modules.hud.TextGuiModel;
import dev.aac.core.modules.render.RenderMath;
import dev.aac.core.state.AacModule;
import dev.aac.core.state.Category;
import dev.aac.core.ui.ClickGuiState;

import java.lang.management.ManagementFactory;
import java.util.ArrayList;
import java.util.List;
import java.util.function.IntUnaryOperator;

/** Single-threaded UI model workloads. No window, font assets or graphics context. */
public final class UiBenchmark {
    private static final int WIDTH = 1920;
    private static final int HEIGHT = 1080;
    private static final int PAGE = 12;
    private static final int RECTS = 128;
    private static volatile int sink;

    private final ClickGuiState gui = new ClickGuiState();
    private final List<AacModule> rows = new ArrayList<>();
    private final List<int[]> sizes = new ArrayList<>();
    private final List<TextGuiModel.Entry> labels = new ArrayList<>();
    private final TextGuiModel text = new TextGuiModel(false, false, false);
    private final RenderMath.Vec3[] points = new RenderMath.Vec3[128];
    private final float[] view = {1, 0, 0, 0, 0, 1, 0, 0, 0, 0, 1, 0, 0, 0, 0, 1};
    private final float[] projection = {
        0.5625f, 0, 0, 0, 0, 1, 0, 0, 0, 0, -1.002f, -1, 0, 0, -0.2f, 0
    };
    private final int[] vertices = new int[RECTS * 4 * 3];

    private static final class Row extends AacModule {
        private final String id;
        private final Category category;

        Row(int index) {
            id = "row" + index;
            category = index % 4 == 0 ? Category.RENDER : Category.HUD;
        }

        public String id() { return id; }
        public Category category() { return category; }
    }

    private UiBenchmark() {
        gui.selectCategory(Category.HUD);
        for (int i = 0; i < 128; i++) {
            rows.add(new Row(i));
            points[i] = new RenderMath.Vec3(i % 16 - 7.5, i / 16 - 3.5, i % 8 == 0 ? 1 : -6 - i % 5);
        }
        for (int i = 0; i < 24; i++) {
            String name = (i % 3 == 0 ? "Item " : "Line \u5bbd\u5ea6 / sample value ") + i;
            labels.add(new TextGuiModel.Entry(name, "panel", -1));
            sizes.add(new int[] {width(name) + 8, 12 + i % 3});
        }
    }

    private int listScroll(int frame) {
        List<AacModule> visible = gui.visibleModules(rows);
        gui.scrollModulesBy((frame & 32) == 0 ? 3 : -3, visible.size() - PAGE);
        int first = gui.scrollModules();
        int hash = first;
        for (int i = first; i < first + PAGE; i++) {
            hash = hash * 31 + visible.get(i).id().hashCode();
        }
        return hash;
    }

    private int layout(int frame) {
        HudLayout.Anchor anchor = (frame & 1) == 0
                ? HudLayout.Anchor.TOP_RIGHT : HudLayout.Anchor.BOTTOM_LEFT;
        int hash = 0;
        for (HudLayout.Box box : HudLayout.stack(anchor, WIDTH, HEIGHT, sizes, 2, 8, 8 + (frame & 7))) {
            hash = hash * 31 + box.right() + 17 * box.bottom();
        }
        return hash;
    }

    // Deterministic advances for the BMP-only fixture, independent of installed fonts.
    private static int width(String s) {
        int pixels = 0;
        for (int i = 0; i < s.length(); i++) {
            pixels += s.charAt(i) < 128 ? 6 : 12;
        }
        return pixels;
    }

    private static String fit(String s, int limit) {
        if (width(s) <= limit) return s;
        int room = limit - width("...");
        int end = 0;
        while (end < s.length() && width(s.substring(0, end + 1)) <= room) end++;
        return s.substring(0, end) + "...";
    }

    private int measureTruncate(int frame) {
        int hash = text.width(labels, UiBenchmark::width, 4);
        for (TextGuiModel.Entry label : labels) {
            hash = hash * 31 + fit(label.name, 72 + (frame & 31)).hashCode();
        }
        return hash;
    }

    private int project(int frame) {
        view[12] = (frame & 63) / 64.0f - 0.5f;
        int hash = 0;
        for (RenderMath.Vec3 point : points) {
            RenderMath.Projected p = RenderMath.project(point, view, projection, 0, 0, WIDTH, HEIGHT);
            if (p.visible) hash = hash * 31 + (int) p.screenX + WIDTH * (int) p.screenY;
        }
        return hash;
    }

    private int vertex(int index, int x, int y, int color) {
        vertices[index++] = x;
        vertices[index++] = y;
        vertices[index++] = color;
        return index;
    }

    private int rectBatch(int frame) {
        int count = 0;
        for (int i = 0; i < RECTS; i++) {
            int x = i % 16 * 128 - 80 + (frame & 63);
            int y = i / 16 * 150 - 10;
            int left = Math.max(0, x), right = Math.min(WIDTH, x + 96);
            int top = Math.max(0, y), bottom = Math.min(HEIGHT, y + 48);
            if (left >= right || top >= bottom) continue;
            int color = 0xff000000 | i * 0x010101;
            count = vertex(count, left, top, color);
            count = vertex(count, right, top, color);
            count = vertex(count, right, bottom, color);
            count = vertex(count, left, bottom, color);
        }
        // Consume the packed batch in place of a graphics driver submission.
        int hash = 0;
        for (int i = 0; i < count; i++) hash = hash * 31 + vertices[i];
        return hash;
    }

    private int frame(int index) {
        return listScroll(index) + layout(index) + measureTruncate(index) + project(index) + rectBatch(index);
    }

    private static ThreadMXBean allocationCounter() {
        java.lang.management.ThreadMXBean bean = ManagementFactory.getThreadMXBean();
        if (!(bean instanceof ThreadMXBean)) return null;
        ThreadMXBean counter = (ThreadMXBean) bean;
        if (!counter.isThreadAllocatedMemorySupported()) return null;
        try {
            if (!counter.isThreadAllocatedMemoryEnabled()) counter.setThreadAllocatedMemoryEnabled(true);
            return counter;
        } catch (SecurityException | UnsupportedOperationException unavailable) {
            return null;
        }
    }

    private final ThreadMXBean counter = allocationCounter();
    private final long thread = Thread.currentThread().getId();

    private long allocated() {
        return counter == null ? -1 : counter.getThreadAllocatedBytes(thread);
    }

    private void measure(String name, IntUnaryOperator workload, int ops, int warmup, int samples) {
        for (int round = -warmup; round < samples; round++) {
            gui.scrollModulesBy(0, 0);
            int checksum = 0;
            long before = allocated();
            long start = System.nanoTime();
            for (int i = 0; i < ops; i++) checksum += workload.applyAsInt(i);
            long elapsed = System.nanoTime() - start;
            long after = allocated();
            sink = checksum;
            if (round >= 0) {
                long bytes = before < 0 || after < before ? -1 : after - before;
                System.out.println(name + "\t" + elapsed + "\t" + bytes + "\t" + checksum);
            }
        }
    }

    public static void main(String[] args) {
        int ops = Integer.parseInt(args[0]);
        int warmup = Integer.parseInt(args[1]);
        int samples = Integer.parseInt(args[2]);
        System.out.println(System.getProperty("java.runtime.version") + "\t" + System.getProperty("java.vm.name"));
        UiBenchmark ui = new UiBenchmark();
        ui.measure("clickgui.list_scroll", ui::listScroll, ops, warmup, samples);
        ui.measure("hud.layout", ui::layout, ops, warmup, samples);
        ui.measure("hud.measure_truncate", ui::measureTruncate, ops, warmup, samples);
        ui.measure("render.project_2d", ui::project, ops, warmup, samples);
        ui.measure("render.rect_batch", ui::rectBatch, ops, warmup, samples);
        ui.measure("ui.frame", ui::frame, ops, warmup, samples);
    }
}
