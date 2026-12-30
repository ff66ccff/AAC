package dev.aac.core.modules;

import dev.aac.core.modules.hud.ScoreboardModel;
import dev.aac.core.state.Category;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.Collections;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ScoreboardModuleTest {
    @Test
    void registersExpectedIdentityAndSettings() {
        ScoreboardModule module = new ScoreboardModule();

        assertEquals("scoreboard", module.id());
        assertEquals(Category.HUD, module.category());
        assertEquals("NORMAL", module.setting("mode").asModeName());
        assertEquals(Arrays.asList("NORMAL", "CLEAN", "CUSTOM"),
                Arrays.asList(module.setting("mode").modes()));
        assertFalse(module.setting("strip_colors").asBool());
        assertEquals(1.0, module.setting("scale").asNumber(), 0.000001);
        assertEquals(0.5, module.setting("scale").min(), 0.000001);
        assertEquals(2.0, module.setting("scale").max(), 0.000001);
        assertEquals(0.05, module.setting("scale").step(), 0.000001);
    }

    @Test
    void disabledModuleReturnsAnEmptyModel() {
        ScoreboardModule module = new ScoreboardModule();

        ScoreboardModel model = module.parse(Collections.singletonList("Score: 42"));

        assertTrue(model.isEmpty());
        assertEquals(0, model.size());
    }

    @Test
    void enabledModuleDelegatesParsingAndColorSetting() {
        ScoreboardModule module = new ScoreboardModule();
        module.setEnabled(true);
        module.setting("strip_colors").setBool(true);

        ScoreboardModel model = module.parse(Arrays.asList("\u00a7aScore: 42", "  ",
                "\u00a7cWins: 3"));

        assertEquals(Arrays.asList("Score: 42", "Wins: 3"), model.lines());
    }

    @Test
    void enabledModulePreservesColorsByDefault() {
        ScoreboardModule module = new ScoreboardModule();
        module.setEnabled(true);

        ScoreboardModel model = module.parse(Collections.singletonList("\u00a7aScore: 42"));

        assertEquals(Collections.singletonList("\u00a7aScore: 42"), model.lines());
    }

    @Test
    void cleanModeRemovesNumericSideScoresAndExposesScale() {
        ScoreboardModule module = new ScoreboardModule();
        module.setEnabled(true);
        module.setting("mode").setMode("CLEAN");
        module.setting("scale").setNumber(1.5);

        ScoreboardModel model = module.parse(Arrays.asList("Title", "Player: 12", "Plain line"));

        assertEquals(Arrays.asList("Title", "Player", "Plain line"), model.lines());
        assertEquals(1.5f, module.scale(), 0.0001f);
    }
}
