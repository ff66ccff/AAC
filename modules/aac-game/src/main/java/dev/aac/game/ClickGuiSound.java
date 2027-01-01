package dev.aac.game;

import dev.aac.core.ui.ClickGuiPreferences;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.SourceDataLine;

/** Short, synthesized UI taps. Never block the render thread waiting for a mixer. */
final class ClickGuiSound {
    enum Cue { TOGGLE, EXPAND, SELECT }
    private ThreadPoolExecutor worker;
    private volatile boolean unavailable;

    void play(ClickGuiPreferences prefs, Cue cue) {
        int volume = prefs.volume();
        if (!prefs.sound() || volume == 0 || unavailable) return;
        if (worker == null) {
            worker = new ThreadPoolExecutor(0, 1, 5, TimeUnit.SECONDS, new ArrayBlockingQueue<Runnable>(1),
                    task -> {
                        Thread thread = new Thread(task, "AAC UI audio");
                        thread.setDaemon(true);
                        return thread;
                    }, new ThreadPoolExecutor.DiscardOldestPolicy());
        }
        worker.execute(() -> {
            AudioFormat format = new AudioFormat(22050, 16, 1, true, false);
            try (SourceDataLine line = AudioSystem.getSourceDataLine(format)) {
                byte[] samples = samples(cue, volume);
                line.open(format);
                line.start();
                line.write(samples, 0, samples.length);
                line.drain();
            } catch (Exception | LinkageError ignored) {
                unavailable = true;
            }
        });
    }

    static byte[] samples(Cue cue, int volume) {
        double hz = cue == Cue.TOGGLE ? 840 : cue == Cue.EXPAND ? 610 : 1080;
        byte[] pcm = new byte[1324]; // 30 ms, mono signed little-endian
        for (int i = 0; i < pcm.length / 2; i++) {
            double envelope = Math.min(1, i / 18.0) * Math.exp(-i / 100.0);
            int v = (int) (90 * volume * envelope * Math.sin(i * hz * 2 * Math.PI / 22050));
            pcm[2 * i] = (byte) v;
            pcm[2 * i + 1] = (byte) (v >> 8);
        }
        return pcm;
    }
}
