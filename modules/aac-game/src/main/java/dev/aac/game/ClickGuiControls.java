package dev.aac.game;

import dev.aac.core.ui.ClickGuiEditor;
import dev.aac.core.ui.ClickGuiEditor.Channel;
import dev.aac.core.ui.ClickGuiPreferences;
import dev.aac.core.ui.ClickGuiState;
import dev.aac.game.ui.ClickGuiView;

/** Input state shared by the CB and Vanilla event pumps. */
final class ClickGuiControls {
    private final ClickGuiState gui;
    private final ClickGuiEditor editor;
    private final ClickGuiPreferences prefs;
    private final ClickGuiSound sound = new ClickGuiSound();
    private Channel channel;
    private float x, y, w, h;
    private Object lastTarget;
    private int lastX, lastY;
    private long lastClick;

    ClickGuiControls(ClickGuiState gui) {
        this.gui = gui;
        editor = gui.editor();
        prefs = gui.preferences();
    }

    void sound(ClickGuiSound.Cue cue) { sound.play(prefs, cue); }

    boolean doubleClick(Object target, int mx, int my, long now) {
        boolean twice = target != null && target == lastTarget && now >= lastClick && now - lastClick <= 300
                && Math.abs(mx - lastX) <= 4 && Math.abs(my - lastY) <= 4;
        lastTarget = twice ? null : target;
        lastClick = now;
        lastX = mx;
        lastY = my;
        return twice;
    }

    void cancel() {
        channel = null;
        lastTarget = null;
        editor.close();
    }

    void press(int kind, Object payload, float left, float top, float width, float height) {
        switch (kind) {
            case ClickGuiView.HIT_CHANNEL:
                channel = (Channel) payload;
                x = left;
                y = top;
                w = width;
                h = height;
                break;
            case ClickGuiView.HIT_RECENT_COLOR: editor.choose(prefs.color((Integer) payload)); break;
            case ClickGuiView.HIT_FILTER:
                gui.setFilter((ClickGuiState.Filter) payload);
                cancel();
                break;
            case ClickGuiView.HIT_ACCENT: prefs.cycleAccent(); break;
            case ClickGuiView.HIT_SOUND: prefs.setSound(!prefs.sound()); break;
            case ClickGuiView.HIT_MOTION: prefs.setMotion(!prefs.motion()); break;
            case ClickGuiView.HIT_DEFAULTS: prefs.resetTheme(); break;
            case ClickGuiView.HIT_APPLY: editor.apply(prefs); break;
            case ClickGuiView.HIT_POPUP: return;
            default: cancel(); return;
        }
        sound(ClickGuiSound.Cue.SELECT);
    }

    void drag(int mx, int my, boolean held) {
        if (channel == null) return;
        editor.adjust(channel, (mx - x) / w, (my - y) / h, prefs);
        if (!held) channel = null;
    }
}
