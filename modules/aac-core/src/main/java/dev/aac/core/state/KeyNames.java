package dev.aac.core.state;

/** Provides display names and classification helpers for standard key codes. */
public final class KeyNames {
    private KeyNames() {
    }

    /** Returns the display name for a keyboard or mouse code. */
    public static String name(int keyCode) {
        if (keyCode == -1) {
            return "NONE";
        }
        if (keyCode >= 1000) {
            if (keyCode == 1000) {
                return "LMB";
            }
            if (keyCode == 1001) {
                return "RMB";
            }
            if (keyCode == 1002) {
                return "MMB";
            }
            return "MOUSE_" + (keyCode - 1000);
        }
        switch (keyCode) {
            case 30: return "A";
            case 48: return "B";
            case 46: return "C";
            case 32: return "D";
            case 18: return "E";
            case 33: return "F";
            case 34: return "G";
            case 35: return "H";
            case 23: return "I";
            case 36: return "J";
            case 37: return "K";
            case 38: return "L";
            case 50: return "M";
            case 49: return "N";
            case 24: return "O";
            case 25: return "P";
            case 16: return "Q";
            case 19: return "R";
            case 31: return "S";
            case 20: return "T";
            case 22: return "U";
            case 47: return "V";
            case 17: return "W";
            case 45: return "X";
            case 21: return "Y";
            case 44: return "Z";
            case 2: return "1";
            case 3: return "2";
            case 4: return "3";
            case 5: return "4";
            case 6: return "5";
            case 7: return "6";
            case 8: return "7";
            case 9: return "8";
            case 10: return "9";
            case 11: return "0";
            case 59: return "F1";
            case 60: return "F2";
            case 61: return "F3";
            case 62: return "F4";
            case 63: return "F5";
            case 64: return "F6";
            case 65: return "F7";
            case 66: return "F8";
            case 67: return "F9";
            case 68: return "F10";
            case 87: return "F11";
            case 88: return "F12";
            case 1: return "ESCAPE";
            case 14: return "BACKSPACE";
            case 15: return "TAB";
            case 28: return "ENTER";
            case 29: return "LCONTROL";
            case 157: return "RCONTROL";
            case 42: return "LSHIFT";
            case 54: return "RSHIFT";
            case 56: return "LALT";
            case 184: return "RALT";
            case 57: return "SPACE";
            case 58: return "CAPITAL";
            case 199: return "HOME";
            case 207: return "END";
            case 201: return "PAGEUP";
            case 209: return "PAGEDOWN";
            case 211: return "DELETE";
            case 210: return "INSERT";
            case 200: return "UP";
            case 208: return "DOWN";
            case 203: return "LEFT";
            case 205: return "RIGHT";
            case 41: return "GRAVE";
            case 12: return "MINUS";
            case 13: return "EQUALS";
            case 26: return "LBRACKET";
            case 27: return "RBRACKET";
            case 43: return "BACKSLASH";
            case 39: return "SEMICOLON";
            case 40: return "APOSTROPHE";
            case 51: return "COMMA";
            case 52: return "PERIOD";
            case 53: return "SLASH";
            case 74: return "NUMPAD_MINUS";
            case 78: return "NUMPAD_PLUS";
            case 82: return "NUMPAD0";
            case 83: return "NUMPAD1";
            case 84: return "NUMPAD2";
            case 85: return "NUMPAD3";
            case 86: return "NUMPAD4";
            case 89: return "NUMPAD7";
            case 90: return "NUMPAD8";
            case 91: return "NUMPAD9";
            default: return "KEY_" + keyCode;
        }
    }

    /** Returns the compact display name used for the configurable ClickGUI menu key. */
    public static String menuName(int keyCode) {
        return keyCode == 41 ? "~" : name(keyCode);
    }

    /** Returns true when the code is one of the supported mouse buttons. */
    public static boolean isMouse(int keyCode) {
        return keyCode >= 1000 && keyCode <= 1002;
    }

    /** Returns true when the code is in the standard keyboard range. */
    public static boolean isKeyboard(int keyCode) {
        return keyCode >= 0 && keyCode <= 255;
    }

    /** Returns true for the unbound code, keyboard codes, and supported mouse codes. */
    public static boolean isValid(int keyCode) {
        return keyCode == -1 || isMouse(keyCode) || isKeyboard(keyCode);
    }

    /** Converts a zero-based mouse button index to its key code. */
    public static int mouseCode(int button) {
        return button >= 0 && button <= 2 ? 1000 + button : -1;
    }
}
