package dev.aac.core.state;

import org.junit.jupiter.api.Test;

import java.util.LinkedHashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SettingTest {

    @Test
    void boolSettingTogglesAndResets() {
        Setting s = Setting.bool("sprint", false);
        assertEquals(Setting.Kind.BOOL, s.kind());
        assertEquals("setting.sprint", s.labelKey());
        assertFalse(s.asBool());
        s.setBool(true);
        assertTrue(s.asBool());
        s.reset();
        assertFalse(s.asBool());
    }

    @Test
    void numberClampsAndSnapsToStep() {
        Setting s = Setting.number("reach", 3.0, 3.0, 6.0, 0.5);
        assertEquals(3.0, s.asNumber());
        s.setNumber(4.3);
        assertEquals(4.5, s.asNumber());
        s.setNumber(100.0);
        assertEquals(6.0, s.asNumber());
        s.setNumber(-5.0);
        assertEquals(3.0, s.asNumber());
        s.setNumber(Double.NaN);
        assertEquals(3.0, s.asNumber());
        s.setNumber(4.0);
        assertEquals(4, s.asInt());
        assertEquals(0.5, s.step());
        Setting whole = Setting.number("cps", 10, 1, 20, 1);
        whole.setNumber(7.4);
        assertEquals(7.0, whole.asNumber());
    }

    @Test
    void modeSettingClampsAndMatchesByName() {
        Setting s = Setting.mode("mode", 1, "Legit", "Blatant", "Silent");
        assertEquals(1, s.asMode());
        assertEquals("Blatant", s.asModeName());
        s.setMode("Silent");
        assertEquals(2, s.asMode());
        s.setMode("Missing");
        assertEquals(2, s.asMode());
        s.setMode(99);
        assertEquals(2, s.asMode());
        s.setMode(-3);
        assertEquals(0, s.asMode());
        assertEquals(3, s.modes().length);
    }

    @Test
    void keyColorAndTextSettings() {
        Setting key = Setting.key("bind", 65);
        assertEquals(65, key.asKey());
        key.setKey(-7);
        assertEquals(-1, key.asKey());
        Setting color = Setting.color("tint", 0xFF00FF00);
        assertEquals(0xFF00FF00, color.asColor());
        color.setColor(0x12345678);
        assertEquals(0x12345678, color.asColor());
        Setting text = Setting.text("prefix", "AAC");
        assertEquals("AAC", text.asText());
        text.setText(null);
        assertEquals("", text.asText());
        text.setText("hi");
        assertEquals("hi", text.asText());
    }

    @Test
    void copyIsIndependent() {
        Setting original = Setting.number("reach", 3.0, 3.0, 6.0, 0.1);
        original.setNumber(4.2);
        Setting copy = original.copy();
        assertEquals(original.asNumber(), copy.asNumber());
        copy.setNumber(5.5);
        assertNotEquals(original.asNumber(), copy.asNumber());
        original.reset();
        assertEquals(3.0, original.asNumber());
        assertEquals(5.5, copy.asNumber());
    }

    @Test
    void writeReadRoundTripAndWrongTypes() {
        Map<String, Object> out = new LinkedHashMap<String, Object>();
        Setting.bool("b", false).writeTo(out);
        Setting.number("n", 1, 0, 10, 1).writeTo(out);
        Setting.mode("m", 0, "a", "b").writeTo(out);
        Setting.key("k", 1).writeTo(out);
        Setting.color("c", 1).writeTo(out);
        Setting.text("t", "").writeTo(out);
        assertEquals(true, out.get("b") instanceof Boolean);
        assertEquals(true, out.get("n") instanceof Double);
        assertEquals("a", out.get("m"));
        assertEquals(true, out.get("k") instanceof Integer);
        assertEquals(true, out.get("c") instanceof Integer);
        assertEquals("", out.get("t"));

        Map<String, Object> in = new LinkedHashMap<String, Object>();
        in.put("b", Boolean.TRUE);
        in.put("n", Long.valueOf(7L));
        in.put("m", Long.valueOf(1L));
        in.put("k", Double.valueOf(42.0));
        in.put("c", Long.valueOf(0xAABBCCDDL));
        in.put("t", "hello");
        Setting b = Setting.bool("b", false);
        Setting n = Setting.number("n", 1, 0, 10, 1);
        Setting m = Setting.mode("m", 0, "a", "b");
        Setting k = Setting.key("k", 1);
        Setting c = Setting.color("c", 1);
        Setting t = Setting.text("t", "");
        b.readFrom(in);
        n.readFrom(in);
        m.readFrom(in);
        k.readFrom(in);
        c.readFrom(in);
        t.readFrom(in);
        assertTrue(b.asBool());
        assertEquals(7.0, n.asNumber());
        assertEquals(1, m.asMode());
        assertEquals(42, k.asKey());
        assertEquals(0xAABBCCDD, c.asColor());
        assertEquals("hello", t.asText());

        Map<String, Object> wrong = new LinkedHashMap<String, Object>();
        wrong.put("b", "yes");
        wrong.put("n", "big");
        wrong.put("m", "b");
        wrong.put("k", Boolean.TRUE);
        wrong.put("c", "red");
        wrong.put("t", Long.valueOf(3));
        b.readFrom(wrong);
        n.readFrom(wrong);
        m.readFrom(wrong);
        k.readFrom(wrong);
        c.readFrom(wrong);
        t.readFrom(wrong);
        assertTrue(b.asBool());
        assertEquals(7.0, n.asNumber());
        assertEquals(1, m.asMode());
        assertEquals(42, k.asKey());
        assertEquals(0xAABBCCDD, c.asColor());
        assertEquals("hello", t.asText());
        b.readFrom(null);
        b.readFrom(new LinkedHashMap<String, Object>());
        assertTrue(b.asBool());
    }

    @Test
    void visibilityConditionControlsIsVisible() {
        Setting mode = Setting.mode("mode", 0, "a", "b");
        Setting extra = Setting.number("extra", 1, 0, 5, 1).visibleWhen(() -> mode.asMode() == 1);
        assertFalse(extra.isVisible());
        mode.setMode(1);
        assertTrue(extra.isVisible());
        assertTrue(mode.isVisible());
    }
}
