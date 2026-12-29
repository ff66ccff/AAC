package dev.aac.core.modules;

import dev.aac.core.hud.WatermarkModel;
import dev.aac.core.state.AacModule;
import dev.aac.core.state.Category;
import dev.aac.core.state.Setting;

import java.util.Collections;
import java.util.List;

/** Configures and builds the client watermark lines. */
public final class WatermarkModule extends AacModule {
    private final Setting mode = add(Setting.mode("mode", 0, "FULL", "MINIMAL"));
    private final Setting showFps = add(Setting.bool("show_fps", true));
    private final Setting showPing = add(Setting.bool("show_ping", true));
    private final Setting showTime = add(Setting.bool("show_time", true));
    private final Setting name = add(Setting.text("name", "AAC"));
    private final WatermarkModel model = new WatermarkModel();

    @Override
    public Category category() {
        return Category.HUD;
    }

    @Override
    public String id() {
        return "watermark";
    }

    /** Returns the watermark lines for the current settings when enabled. */
    public List<String> lines(int fps, int ping, long epochMillis, String timeZoneId) {
        if (!isEnabled()) {
            return Collections.emptyList();
        }
        String clientName = name.asText();
        if ("MINIMAL".equals(mode.asModeName())) {
            return Collections.singletonList(clientName == null || clientName.trim().isEmpty()
                    ? "AAC" : clientName);
        }
        model.setShowFps(showFps.asBool());
        model.setShowPing(showPing.asBool());
        model.setShowTime(showTime.asBool());
        return model.lines(clientName, fps, ping, epochMillis, timeZoneId);
    }
}
