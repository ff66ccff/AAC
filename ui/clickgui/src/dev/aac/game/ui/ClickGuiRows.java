package dev.aac.game.ui;

import dev.aac.core.i18n.I18n;
import dev.aac.core.i18n.Language;
import dev.aac.core.state.AacModule;
import dev.aac.core.state.Category;
import dev.aac.core.state.Setting;
import dev.aac.core.ui.ClickGuiEditor;
import dev.aac.core.ui.ClickGuiKeys;
import dev.aac.core.ui.ClickGuiState;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.IntConsumer;

/** Retained rows, keyed by registry identity. Only geometry changes while scrolling or easing. */
final class ClickGuiRows {
    static final Category[] CATEGORIES = Category.values();
    final Panel[] panels = new Panel[CATEGORIES.length];
    private final List<Module> registry = new ArrayList<Module>();
    private Language language;
    private ClickGuiState owner;
    int builds;
    int matches;

    static final class Ease {
        private float start, end;
        private long since;
        private boolean initialized;

        float to(boolean on, long now, int duration, boolean motion) {
            float target = on ? 1 : 0;
            if (!initialized || !motion) {
                initialized = true;
                start = end = target;
            } else if (end != target) {
                start = at(now, duration);
                end = target;
                since = now;
            }
            return at(now, duration);
        }

        private float at(long now, int duration) {
            float t = Math.max(0, Math.min(1, (now - since) / (float) duration));
            return t >= 1 ? end : start + (end - start) * t * (2 - t);
        }
    }

    static final class Panel implements IntConsumer {
        final Category category;
        final ClickGuiState gui;
        final List<Module> modules = new ArrayList<Module>();
        final Ease expansion = new Ease(), hover = new Ease();
        final String label;
        int maxScroll, step = 16, enabled = -1, total = -1;
        float height;
        String count;

        Panel(ClickGuiState gui, Category c) {
            this.gui = gui;
            category = c;
            label = I18n.get().tr(c.labelKey());
        }

        @Override public void accept(int delta) {
            gui.scrollColumnBy(category, delta * step, maxScroll);
        }

        void update(long now) {
            height = 0;
            int running = 0, size = 0;
            for (int i = 0; i < modules.size(); i++) {
                Module row = modules.get(i);
                row.visible = row.matches(gui);
                if (!row.visible) continue;
                size++;
                if (row.module.isEnabled()) running++;
                row.top = height;
                row.update(gui, now);
                height += 19 + row.detailHeight;
            }
            if (enabled != running || total != size) {
                enabled = running;
                total = size;
                count = running + "/" + size;
            }
        }
    }

    static final class Module {
        final AacModule module;
        final List<Setting> settings;
        final String label, lower, id, description;
        final Ease expansion = new Ease(), hover = new Ease();
        final List<Row> details = new ArrayList<Row>();
        boolean visible, selected, conflict;
        float top, detailHeight;
        String key;
        int binding = Integer.MIN_VALUE;

        Module(AacModule m) {
            module = m;
            settings = m.settings();
            label = I18n.get().has(m.nameKey()) ? I18n.get().tr(m.nameKey()) : m.id();
            description = I18n.get().has(m.descKey()) ? label + "  " + I18n.get().tr(m.descKey()) : label;
            lower = label.toLowerCase(Locale.ROOT);
            id = m.id().toLowerCase(Locale.ROOT);
        }

        boolean matches(ClickGuiState gui) {
            String q = gui.query();
            return (q.isEmpty() || lower.contains(q) || id.contains(q)) && gui.accepts(module, settings);
        }

        void update(ClickGuiState gui, long now) {
            selected = module.id().equals(gui.selectedModuleId());
            float open = expansion.to(selected, now, 160, gui.preferences().motion());
            detailHeight = 0;
            if (open == 0) return;
            while (details.size() < settings.size()) details.add(new Row(settings.get(details.size())));
            float full = 18 + 4;
            for (int i = 0; i < details.size(); i++) {
                Row r = details.get(i);
                r.visible = r.setting.isVisible();
                if (r.visible) full += r.height;
            }
            detailHeight = open * full;
        }
    }

    static final class Row {
        final Setting setting;
        final int height;
        final String label;
        final Ease hover = new Ease(), toggle = new Ease();
        boolean visible;
        private double previous = Double.NaN;
        private String formatted, editing, caret, context, lastMode;
        String context() {
            if (setting.kind() == Setting.Kind.MODE && lastMode != setting.asModeName()) {
                lastMode = setting.asModeName();
                context = label + "  " + lastMode;
            }
            return context == null ? label : context;
        }

        Row(Setting s) {
            setting = s;
            height = s.kind() == Setting.Kind.NUMBER ? 27 : s.kind() == Setting.Kind.TEXT ? 25 : 17;
            label = I18n.get().has(s.labelKey()) ? I18n.get().tr(s.labelKey()) : s.id();
            if (s.kind() == Setting.Kind.NUMBER) {
                context = label + "  " + ClickGuiEditor.number(s.min()) + " .. " + ClickGuiEditor.number(s.max())
                        + "  / " + ClickGuiEditor.number(s.step());
            }
        }

        String value() {
            double value = setting.kind() == Setting.Kind.NUMBER ? setting.asNumber()
                    : setting.kind() == Setting.Kind.KEY ? setting.asKey() : setting.asColor();
            if (formatted == null || previous != value) {
                previous = value;
                switch (setting.kind()) {
                    case NUMBER: formatted = ClickGuiEditor.number(value); break;
                    case KEY: formatted = setting.asKey() < 0 ? I18n.get().tr("gui.binding.none")
                            : ClickGuiKeys.display(setting.asKey()); break;
                    default: formatted = ClickGuiEditor.hex(setting.asColor());
                }
            }
            return formatted;
        }

        String editing(String buffer) {
            if (buffer != editing) {
                editing = buffer;
                caret = buffer + "|";
            }
            return caret;
        }
    }

    void update(ClickGuiState gui, List<AacModule> all, int menu, long now) {
        boolean changed = owner != gui || language != I18n.get().language() || registry.size() != all.size();
        for (int i = 0; !changed && i < all.size(); i++) changed = registry.get(i).module != all.get(i);
        if (changed) {
            owner = gui;
            language = I18n.get().language();
            registry.clear();
            builds++;
            for (Category c : CATEGORIES) panels[c.ordinal()] = new Panel(gui, c);
            for (int i = 0; i < all.size(); i++) {
                Module m = new Module(all.get(i));
                registry.add(m);
                panels[m.module.category().ordinal()].modules.add(m);
            }
        }
        boolean check = menu != lastMenu || changed;
        lastMenu = menu;
        for (int i = 0; i < registry.size(); i++) {
            Module m = registry.get(i);
            if (m.binding != m.module.keybind()) {
                m.binding = m.module.keybind();
                m.key = m.binding < 0 ? I18n.get().tr("gui.binding.none") : ClickGuiKeys.display(m.binding);
                check = true;
            }
        }
        if (check) {
            for (int i = 0; i < registry.size(); i++) {
                Module m = registry.get(i);
                m.conflict = ClickGuiKeys.conflict(m.module, all, menu);
            }
        }
        matches = 0;
        for (Panel p : panels) {
            p.update(now);
            matches += p.total;
        }
    }

    private int lastMenu;
}
