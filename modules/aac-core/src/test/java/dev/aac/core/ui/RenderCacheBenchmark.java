package dev.aac.core.ui;

import java.lang.management.ManagementFactory;
import java.util.Arrays;
import java.util.Locale;
import java.util.function.IntToLongFunction;

import com.sun.management.ThreadMXBean;

/**
 * Standalone microbenchmark. Run after :aac-core:test with the main and test
 * class directories on the classpath. Each pair uses the same inputs and
 * algorithm. The reset case includes clearing and repopulating the cache
 * each frame. Times cover a batch of 64 items, not a renderer or GPU.
 */
public final class RenderCacheBenchmark {
    private static final int ITEMS = 64;
    private static final int WARMUPS = 10;
    private static final int SAMPLES = 20;
    private static final ThreadMXBean MEMORY = ManagementFactory.getPlatformMXBean(ThreadMXBean.class);
    private static volatile long sink;

    private final String[] labels = new String[ITEMS];
    private final TextLayoutCache text = new TextLayoutCache(ITEMS, RenderCacheBenchmark::width, "...");
    private final float[] rects = new float[ITEMS * 4];
    private final float[] matrix = {1.5f, -0.25f, 10, 0.25f, 1.5f, 20};
    private final RectProjectionBatch batch = new RectProjectionBatch(ITEMS);

    private RenderCacheBenchmark() {
        for (int i = 0; i < ITEMS; i++) {
            labels[i] = "Sample label " + i + " with additional text";
            rects[4 * i] = i;
            rects[4 * i + 1] = i * 2;
            rects[4 * i + 2] = i + 10;
            rects[4 * i + 3] = i * 2 + 5;
        }
    }

    public static void main(String[] args) {
        RenderCacheBenchmark bench = new RenderCacheBenchmark();
        compare("text", 1024, bench.text::clear, frame -> bench.textFrame());
        compare("rect", 8192, bench.batch::clear, frame -> bench.rectFrame(0));
        compare("rect-moving", 8192, bench.batch::clear, frame -> bench.rectFrame(frame & 1));
    }

    private static float width(String value) {
        int width = 0;
        for (int i = 0; i < value.length(); i++) {
            width += 4 + (value.charAt(i) & 3);
        }
        return width;
    }

    private long textFrame() {
        long sum = 0;
        for (String label : labels) {
            sum += (int) text.width(label) + text.truncate(label, 110).length();
        }
        return sum;
    }

    private long rectFrame(int shift) {
        for (int i = 0; i < ITEMS; i += 8) {
            rects[i * 4] = i + shift;
        }
        batch.project(rects, ITEMS, matrix);
        float sum = 0;
        for (int i = 0; i < ITEMS; i++) {
            sum += batch.left(i) + batch.top(i) + batch.right(i) + batch.bottom(i);
        }
        return Float.floatToIntBits(sum);
    }

    private static void compare(String name, int frames, Runnable clear, IntToLongFunction frame) {
        double[][] times = new double[2][SAMPLES];
        double[][] bytes = new double[2][SAMPLES];
        long checksum = 0;
        for (int sample = -WARMUPS; sample < SAMPLES; sample++) {
            // Alternate order so neither case always runs immediately after reset.
            for (int pass = 0; pass < 2; pass++) {
                int mode = (sample + pass) & 1;
                clear.run();
                frame.applyAsLong(frames - 1);
                long sum = 0;
                long before = allocatedBytes();
                long start = System.nanoTime();
                for (int i = 0; i < frames; i++) {
                    if (mode == 0) {
                        clear.run();
                    }
                    sum += frame.applyAsLong(i);
                }
                long elapsed = System.nanoTime() - start;
                long after = allocatedBytes();
                sink = sum;
                if (pass == 1 && checksum != sum) {
                    throw new AssertionError("checksum mismatch for " + name);
                }
                checksum = sum;
                if (sample >= 0) {
                    times[mode][sample] = (double) elapsed / frames;
                    bytes[mode][sample] = before < 0 ? Double.NaN : (double) (after - before) / frames;
                }
            }
        }
        for (int mode = 0; mode < 2; mode++) {
            double[] ns = times[mode];
            Arrays.sort(ns);
            Arrays.sort(bytes[mode]);
            System.out.printf(Locale.ROOT,
                    "%s.%s ns/batch p50=%.1f p95=%.1f range=%.1f..%.1f B/batch p50=%.1f checksum=%d%n",
                    name, mode == 0 ? "reset" : "reuse", median(ns),
                    ns[(int) Math.ceil(0.95 * ns.length) - 1], ns[0], ns[ns.length - 1],
                    median(bytes[mode]), checksum);
        }
    }

    private static double median(double[] sorted) {
        return (sorted[(sorted.length - 1) / 2] + sorted[sorted.length / 2]) / 2;
    }

    private static long allocatedBytes() {
        if (MEMORY == null || !MEMORY.isThreadAllocatedMemorySupported()
                || !MEMORY.isThreadAllocatedMemoryEnabled()) {
            return -1;
        }
        return MEMORY.getThreadAllocatedBytes(Thread.currentThread().getId());
    }
}
