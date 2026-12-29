package dev.aac.core.modules.hud;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import org.junit.jupiter.api.Test;

/** Tests the scoreboard line container. */
public class ScoreboardModelTest {
    @Test
    public void setLinesCopiesAndTruncatesToFifteen() {
        List<String> source = new ArrayList<String>();
        for (int index = 0; index < 18; index++) {
            source.add("line-" + index);
        }

        ScoreboardModel model = new ScoreboardModel();
        model.setLines(source);
        source.set(0, "changed");
        source.clear();

        assertEquals(15, model.size());
        assertEquals("line-0", model.lineAt(0));
        assertEquals("line-14", model.lineAt(14));
        assertFalse(model.isEmpty());
    }

    @Test
    public void nullAndEmptyInputsProduceAnEmptyModel() {
        ScoreboardModel model = new ScoreboardModel();
        model.setLines(Arrays.asList("line"));
        model.setLines(null);
        assertTrue(model.isEmpty());
        assertEquals(0, model.size());

        model.setLines(Collections.<String>emptyList());
        assertTrue(model.isEmpty());
        assertEquals(0, model.width(new TextGuiModel.TextMeasurer() {
            @Override
            public int width(String text) {
                return text.length();
            }
        }));
    }

    @Test
    public void linesReturnsAnImmutableSnapshot() {
        List<String> source = new ArrayList<String>(Arrays.asList("one", "two"));
        ScoreboardModel model = new ScoreboardModel();
        model.setLines(source);
        List<String> snapshot = model.lines();

        source.set(0, "changed");
        assertEquals(Arrays.asList("one", "two"), snapshot);
        assertThrows(UnsupportedOperationException.class, () -> snapshot.add("three"));
    }

    @Test
    public void lineAtReturnsNullOutsideTheStoredRange() {
        ScoreboardModel model = new ScoreboardModel();
        model.setLines(Arrays.asList("only"));

        assertNull(model.lineAt(-1));
        assertEquals("only", model.lineAt(0));
        assertNull(model.lineAt(1));
    }

    @Test
    public void widthReturnsTheLargestMeasuredLine() {
        ScoreboardModel model = new ScoreboardModel();
        model.setLines(Arrays.asList("a", "longest", "mid"));

        assertEquals(7, model.width(new TextGuiModel.TextMeasurer() {
            @Override
            public int width(String text) {
                return text.length();
            }
        }));
        assertEquals(0, model.width(null));
    }

    @Test
    public void clearRemovesEveryLine() {
        ScoreboardModel model = new ScoreboardModel();
        model.setLines(Arrays.asList("one", "two"));
        model.clear();

        assertTrue(model.isEmpty());
        assertEquals(0, model.size());
        assertNull(model.lineAt(0));
    }
}
