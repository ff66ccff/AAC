package dev.aac.game;

import dev.aac.core.state.Category;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

/** Reuse the headless input queue without inheriting the existing input tests. */
class ClickGuiKeyboardTest {
    private final ClickGuiInputTest ui = new ClickGuiInputTest();

    @BeforeEach
    void open(@TempDir Path temp) throws Exception {
        ui.open(temp);
    }

    @AfterEach
    void restore() throws Exception {
        ui.restore();
    }

    private void escape() {
        ui.key(1, '\0');
        ui.pollKeys();
    }

    @Test
    void searchTakesInputInTheClickPollAndEnterKeepsTheFilteredPanelExpandable() throws Exception {
        ui.gui.setCategoryOpen(Category.COMBAT, false);
        ui.draw();
        ui.event(80, 19, 0, 1, 0);
        ui.event(80, 19, 0, 0, 0);
        ui.key(24, 'o');
        ui.key(49, 'n');
        ui.key(18, 'e');
        ui.key(28, '\r');
        ui.key(45, 'x');
        ui.pollKeys();

        assertEquals("one", ui.gui.search());
        assertTrue(ui.gui.isOpen());
        ui.draw();
        ui.select();
        assertFalse(ui.gui.isCategoryOpen(Category.COMBAT));
        ui.click(60, 119, 0);
        ui.key(45, 'x');
        ui.pollKeys();
        assertEquals("x", ui.gui.textEditingBuffer());
        assertEquals("one", ui.gui.search());
    }

    @Test
    void searchBackspaceRemovesOneCodePointAndEscapeReleasesFocusBeforeClosing() {
        ui.click(80, 19, 0);
        ui.key(14, '\b');
        ui.key(30, 'a');
        ui.key(0, '\uD83D');
        ui.key(0, '\uDE00');
        ui.pollKeys();
        assertEquals("a\uD83D\uDE00", ui.gui.search());
        ui.key(14, '\b');
        escape();
        assertTrue(ui.gui.isOpen());
        ui.key(48, 'b');
        ui.pollKeys();
        assertEquals("a", ui.gui.search());
        escape();
        assertFalse(ui.gui.isOpen());
    }

    @ParameterizedTest
    @ValueSource(ints = {28, 156, 1}) // Enter, keypad Enter, Escape
    void finishingAnEditCommitsWholeCodePointsAndReleasesFocus(int finishKey) throws Exception {
        ui.select();
        ui.module.text.setText("a");
        ui.click(60, 119, 0);
        ui.key(0, '\uD83D');
        ui.key(0, '\uDE00');
        ui.pollKeys();
        assertEquals("a\uD83D\uDE00", ui.gui.textEditingBuffer());
        ui.key(14, '\b');
        ui.pollKeys();
        assertEquals("a", ui.gui.textEditingBuffer());
        assertEquals("a", ui.module.text.asText());
        ui.key(14, '\b');
        ui.key(14, '\b');
        ui.key(0, '\u4E2D');
        ui.key(finishKey, finishKey == 1 ? '\0' : '\r');
        ui.key(45, 'x');
        ui.pollKeys();
        assertEquals("\u4E2D", ui.module.text.asText());
        assertFalse(ui.gui.isEditingText());
        assertEquals("", ui.gui.textEditingBuffer());
        assertTrue(ui.gui.isOpen());
    }

    @Test
    void navigationAndTabDoNotInsertControlCharactersIntoText() throws Exception {
        ui.select();
        ui.module.text.setText("abc");
        ui.click(60, 119, 0);
        assertTrue(ui.gui.isEditingText(ui.module.text));
        ui.key(203, '\0'); // Left
        ui.key(205, '\0'); // Right
        ui.key(211, (char) 127); // Delete at end
        ui.pollKeys();
        ui.key(203, '\0');
        ui.pollKeys(42); // Shift+Left
        assertEquals("abc", ui.gui.textEditingBuffer());
        ui.key(15, '\t');
        ui.pollKeys();
        assertEquals("abc", ui.module.text.asText());
        assertTrue(ui.gui.isOpen());
    }

    @Test
    void shortcutControlCharactersAreConsumedWithoutLosingTextOrSearchFocus() throws Exception {
        ui.select();
        ui.click(60, 119, 0);
        ui.key(30, 'a');
        ui.pollKeys();
        assertEquals("a", ui.gui.textEditingBuffer());
        sendPasteControlCharacter();
        assertEquals("ab", ui.gui.textEditingBuffer());
        ui.key(30, (char) 1); // Ctrl+A
        ui.pollKeys(29);
        assertEquals("ab", ui.gui.textEditingBuffer());

        ui.click(80, 19, 0);
        assertFalse(ui.gui.isEditingText());
        ui.key(24, 'o');
        ui.pollKeys();
        assertEquals("o", ui.gui.search());
        sendPasteControlCharacter();
        assertEquals("ob", ui.gui.search());
        assertEquals("ab", ui.module.text.asText());
    }

    private void sendPasteControlCharacter() {
        ui.key(47, (char) 22); // Ctrl+V, without accessing the system clipboard
        ui.pollKeys(29);
        ui.key(48, 'b'); // The field must still accept ordinary input.
        ui.pollKeys();
    }

    @Test
    void switchingFromTextToKeyCaptureCommitsTextAndDeleteResetsOnlyTheKey() throws Exception {
        ui.select();
        ui.module.key.setKey(30);
        ui.click(60, 119, 0);
        ui.key(48, 'b');
        ui.pollKeys();
        ui.click(60, 140, 0);
        assertFalse(ui.gui.isEditingText());
        assertTrue(ui.gui.isListeningSetting(ui.module.key));
        ui.key(211, (char) 127);
        ui.pollKeys();
        assertFalse(ui.gui.isListeningSetting(ui.module.key));
        assertEquals(19, ui.module.key.asKey());
        assertEquals("b", ui.module.text.asText());
        assertTrue(ui.gui.isOpen());
    }

    @Test
    void rightClickDuringEditingRestoresDefaultWithoutReplayingTheDraft() throws Exception {
        ui.select();
        ui.click(60, 119, 0);
        ui.key(30, 'a');
        ui.pollKeys();
        assertEquals("a", ui.gui.textEditingBuffer());
        ui.click(60, 119, 1);
        assertFalse(ui.gui.isEditingText());
        assertEquals("", ui.module.text.asText());
        ui.click(60, 119, 0);
        assertEquals("", ui.gui.textEditingBuffer());
        ui.key(48, 'b');
        ui.key(28, '\r');
        ui.pollKeys();
        assertEquals("b", ui.module.text.asText());
        assertFalse(ui.gui.isEditingText());
    }

    @Test
    void escapeDismissesTheDropdownBeforeClosingTheMenu() {
        ui.click(180, 19, 0);
        assertTrue(ui.gui.isProfileMenuOpen());
        escape();
        assertFalse(ui.gui.isProfileMenuOpen());
        assertTrue(ui.gui.isOpen());
        escape();
        assertFalse(ui.gui.isOpen());
    }

    @Test
    void escapeClosesTheHudEditorAndReleasesItsMode() {
        ui.click(270, 19, 0);
        assertTrue(ui.gui.isHudEditor());
        escape();
        assertFalse(ui.gui.isHudEditor());
        assertFalse(ui.gui.isOpen());
    }
}
