package dev.aac.game;

import dev.aac.core.modules.InventoryBlurModule;

/** Per-overlay dim alpha. A unit of fade speed is one 50 ms game tick. */
final class InventoryFade {
    private float alpha;
    private long lastFrame;
    private boolean running;

    float update(InventoryBlurModule module, boolean open, long now) {
        if (module == null || !module.isEnabled()) {
            running = false;
            return alpha = 0f;
        }
        float ticks = running ? Math.max(0f, (now - lastFrame) / 50000000f) : 0f;
        lastFrame = now;
        alpha = module.fadeAlpha(alpha, open, ticks);
        running = open || alpha > 0f;
        return alpha;
    }
}
