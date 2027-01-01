package dev.aac.core.script;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Parses the restricted JSON format used for safe script and macro definitions. */
public final class ScriptParser {
    public static final int SUPPORTED_VERSION = 1;
    public static final int MAX_SOURCE_LENGTH = 16384;
    public static final int MAX_NESTING_DEPTH = 8;
    public static final int MAX_PARAMETERS = 32;
    public static final int MAX_PERMISSIONS = 32;
    public static final int MAX_COMMANDS = 128;
    public static final int MAX_ARGUMENTS = 16;
    public static final int MAX_NAME_LENGTH = 64;
    public static final int MAX_PARAMETER_NAME_LENGTH = 32;
    public static final int MAX_COMMAND_NAME_LENGTH = 32;
    public static final int MAX_ARGUMENT_LENGTH = 128;
    public static final int MAX_PERMISSION_LENGTH = 64;
    private static final Set<String> ROOT_FIELDS = fields("version", "name", "parameters",
            "permissions", "commands");
    private static final Set<String> COMMAND_FIELDS = fields("name", "args");
    private static final Set<String> PARAMETER_FIELDS = fields("name");

    private ScriptParser() {
    }

    /** Parses one complete JSON document into an immutable definition. */
    public static ScriptDefinition parse(String source) {
        Parser parser = new Parser(source);
        JsonNode root = parser.document();
        if (!(root.value instanceof JsonObject)) {
            fail(parser.source, ScriptParseException.Code.ROOT_NOT_OBJECT, "$", root.position,
                    "expected an object");
        }
        JsonObject object = (JsonObject) root.value;
        rejectUnknownFields(parser.source, object, ROOT_FIELDS, "$", parser);

        JsonNode versionNode = required(object, "version", "$", parser);
        if (!(versionNode.value instanceof Long)) {
            fail(parser.source, ScriptParseException.Code.INVALID_TYPE, "$.version",
                    versionNode.position, "version must be an integer");
        }
        long version = ((Long) versionNode.value).longValue();
        if (version != SUPPORTED_VERSION) {
            fail(parser.source, ScriptParseException.Code.INCOMPATIBLE_VERSION, "$.version",
                    versionNode.position, "unsupported script version");
        }

        JsonNode nameNode = required(object, "name", "$", parser);
        String name = stringValue(nameNode, "$.name", parser, "name");
        validateScriptName(parser.source, name, nameNode.position);

        List<ScriptParameter> parameters = object.containsKey("parameters")
                ? parameters(object.get("parameters"), "$.parameters", parser)
                : new ArrayList<ScriptParameter>();
        List<String> permissions = object.containsKey("permissions")
                ? permissions(object.get("permissions"), "$.permissions", parser)
                : new ArrayList<String>();
        List<ScriptCommand> commands = object.containsKey("commands")
                ? commands(object.get("commands"), "$.commands", parser)
                : new ArrayList<ScriptCommand>();
        return new ScriptDefinition((int) version, name, parameters, permissions, commands);
    }

    private static List<ScriptParameter> parameters(JsonNode node, String path, Parser parser) {
        List<JsonNode> values = arrayValue(node, path, parser);
        if (values.size() > MAX_PARAMETERS) {
            fail(parser.source, ScriptParseException.Code.TOO_MANY_PARAMETERS, path,
                    node.position, "too many parameters");
        }
        List<ScriptParameter> result = new ArrayList<ScriptParameter>();
        Set<String> seen = new HashSet<String>();
        for (int i = 0; i < values.size(); i++) {
            JsonNode value = values.get(i);
            String itemPath = path + "[" + i + "]";
            String name;
            int position = value.position;
            if (value.value instanceof String) {
                name = (String) value.value;
            } else if (value.value instanceof JsonObject) {
                JsonObject object = (JsonObject) value.value;
                rejectUnknownFields(parser.source, object, PARAMETER_FIELDS, itemPath, parser);
                JsonNode nameNode = required(object, "name", itemPath, parser);
                name = stringValue(nameNode, itemPath + ".name", parser, "parameter name");
                position = nameNode.position;
            } else {
                fail(parser.source, ScriptParseException.Code.INVALID_TYPE, itemPath, value.position,
                        "parameter must be a string or object");
                return result;
            }
            validateParameterName(parser.source, name, itemPath, position);
            if (!seen.add(name)) {
                fail(parser.source, ScriptParseException.Code.DUPLICATE_PARAMETER, itemPath,
                        position, "duplicate parameter");
            }
            result.add(new ScriptParameter(name));
        }
        return result;
    }

    private static List<String> permissions(JsonNode node, String path, Parser parser) {
        List<JsonNode> values = arrayValue(node, path, parser);
        if (values.size() > MAX_PERMISSIONS) {
            fail(parser.source, ScriptParseException.Code.TOO_MANY_PERMISSIONS, path,
                    node.position, "too many permissions");
        }
        List<String> result = new ArrayList<String>();
        Set<String> seen = new HashSet<String>();
        for (int i = 0; i < values.size(); i++) {
            JsonNode value = values.get(i);
            String itemPath = path + "[" + i + "]";
            String permission = stringValue(value, itemPath, parser, "permission");
            validatePermission(parser.source, permission, itemPath, value.position);
            if (!seen.add(permission)) {
                fail(parser.source, ScriptParseException.Code.DUPLICATE_PERMISSION, itemPath,
                        value.position, "duplicate permission");
            }
            result.add(permission);
        }
        return result;
    }

    private static List<ScriptCommand> commands(JsonNode node, String path, Parser parser) {
        List<JsonNode> values = arrayValue(node, path, parser);
        if (values.size() > MAX_COMMANDS) {
            fail(parser.source, ScriptParseException.Code.TOO_MANY_COMMANDS, path,
                    node.position, "too many commands");
        }
        List<ScriptCommand> result = new ArrayList<ScriptCommand>();
        for (int i = 0; i < values.size(); i++) {
            JsonNode value = values.get(i);
            String itemPath = path + "[" + i + "]";
            if (!(value.value instanceof JsonObject)) {
                fail(parser.source, ScriptParseException.Code.INVALID_TYPE, itemPath, value.position,
                        "command must be an object");
            }
            JsonObject object = (JsonObject) value.value;
            rejectUnknownFields(parser.source, object, COMMAND_FIELDS, itemPath, parser);
            JsonNode nameNode = required(object, "name", itemPath, parser);
            String name = stringValue(nameNode, itemPath + ".name", parser, "command name");
            validateCommandName(parser.source, name, itemPath + ".name", nameNode.position);
            List<String> args = object.containsKey("args")
                    ? arguments(object.get("args"), itemPath + ".args", parser)
                    : new ArrayList<String>();
            result.add(new ScriptCommand(name, args));
        }
        return result;
    }

    private static List<String> arguments(JsonNode node, String path, Parser parser) {
        List<JsonNode> values = arrayValue(node, path, parser);
        if (values.size() > MAX_ARGUMENTS) {
            fail(parser.source, ScriptParseException.Code.TOO_MANY_ARGUMENTS, path,
                    node.position, "too many arguments");
        }
        List<String> result = new ArrayList<String>();
        for (int i = 0; i < values.size(); i++) {
            JsonNode value = values.get(i);
            String itemPath = path + "[" + i + "]";
            String argument = stringValue(value, itemPath, parser, "argument");
            if (argument.length() > MAX_ARGUMENT_LENGTH) {
                fail(parser.source, ScriptParseException.Code.TOO_LONG, itemPath,
                        value.position, "argument is too long");
            }
            if (!isPrintableAscii(argument)) {
                fail(parser.source, ScriptParseException.Code.INVALID_ARGUMENT, itemPath,
                        value.position, "argument contains a forbidden character");
            }
            result.add(argument);
        }
        return result;
    }

    private static JsonNode required(JsonObject object, String name, String path, Parser parser) {
        JsonNode value = object.get(name);
        if (value == null) {
            fail(parser.source, ScriptParseException.Code.MISSING_FIELD, path + "." + name,
                    0, "missing required field");
        }
        return value;
    }

    private static String stringValue(JsonNode node, String path, Parser parser, String label) {
        if (!(node.value instanceof String)) {
            fail(parser.source, ScriptParseException.Code.INVALID_TYPE, path, node.position,
                    label + " must be a string");
        }
        return (String) node.value;
    }

    @SuppressWarnings("unchecked")
    private static List<JsonNode> arrayValue(JsonNode node, String path, Parser parser) {
        if (!(node.value instanceof List)) {
            fail(parser.source, ScriptParseException.Code.INVALID_TYPE, path, node.position,
                    "expected an array");
        }
        return (List<JsonNode>) node.value;
    }

    private static void validateScriptName(String source, String value, int position) {
        if (value.length() > MAX_NAME_LENGTH) {
            fail(source, ScriptParseException.Code.TOO_LONG, "$.name", position,
                    "name is too long");
        }
        if (!isIdentifier(value, true)) {
            fail(source, ScriptParseException.Code.INVALID_NAME, "$.name", position,
                    "name contains a forbidden character");
        }
    }

    private static void validateParameterName(String source, String value, String path, int position) {
        if (value.length() > MAX_PARAMETER_NAME_LENGTH) {
            fail(source, ScriptParseException.Code.TOO_LONG, path, position,
                    "parameter name is too long");
        }
        if (!isIdentifier(value, false)) {
            fail(source, ScriptParseException.Code.INVALID_PARAMETER, path, position,
                    "parameter name contains a forbidden character");
        }
    }

    private static void validateCommandName(String source, String value, String path, int position) {
        if (value.length() > MAX_COMMAND_NAME_LENGTH) {
            fail(source, ScriptParseException.Code.TOO_LONG, path, position,
                    "command name is too long");
        }
        if (value.isEmpty() || !isAsciiLetter(value.charAt(0))) {
            fail(source, ScriptParseException.Code.INVALID_COMMAND, path, position,
                    "command name contains a forbidden character");
        }
        for (int i = 1; i < value.length(); i++) {
            char c = value.charAt(i);
            if (!(isAsciiLetter(c) || isAsciiDigit(c) || c == '_' || c == '-' || c == '.')) {
                fail(source, ScriptParseException.Code.INVALID_COMMAND, path, position,
                        "command name contains a forbidden character");
            }
        }
    }

    private static void validatePermission(String source, String value, String path, int position) {
        if (value.length() > MAX_PERMISSION_LENGTH) {
            fail(source, ScriptParseException.Code.TOO_LONG, path, position,
                    "permission is too long");
        }
        if (value.isEmpty() || !isAsciiLowercase(value.charAt(0))) {
            fail(source, ScriptParseException.Code.INVALID_PERMISSION, path, position,
                    "permission contains a forbidden character");
        }
        for (int i = 1; i < value.length(); i++) {
            char c = value.charAt(i);
            if (!(isAsciiLowercase(c) || isAsciiDigit(c) || c == '_' || c == '.'
                    || c == ':' || c == '-')) {
                fail(source, ScriptParseException.Code.INVALID_PERMISSION, path, position,
                        "permission contains a forbidden character");
            }
        }
    }

    private static boolean isIdentifier(String value, boolean allowHyphen) {
        if (value.isEmpty() || !isAsciiLetter(value.charAt(0))) {
            return false;
        }
        for (int i = 1; i < value.length(); i++) {
            char c = value.charAt(i);
            if (!(isAsciiLetter(c) || isAsciiDigit(c) || c == '_' || (allowHyphen && c == '-'))) {
                return false;
            }
        }
        return true;
    }

    private static boolean isPrintableAscii(String value) {
        for (int i = 0; i < value.length(); i++) {
            char c = value.charAt(i);
            if (c < 0x20 || c > 0x7e) {
                return false;
            }
        }
        return true;
    }

    private static boolean isAsciiLetter(char c) {
        return (c >= 'a' && c <= 'z') || (c >= 'A' && c <= 'Z');
    }

    private static boolean isAsciiLowercase(char c) {
        return c >= 'a' && c <= 'z';
    }

    private static boolean isAsciiDigit(char c) {
        return c >= '0' && c <= '9';
    }

    private static void rejectUnknownFields(String source, JsonObject object, Set<String> allowed,
                                            String path, Parser parser) {
        for (Map.Entry<String, JsonNode> entry : object.values.entrySet()) {
            if (!allowed.contains(entry.getKey())) {
                fail(source, ScriptParseException.Code.UNKNOWN_FIELD,
                        path + "." + entry.getKey(), object.keyPositions.get(entry.getKey()),
                        "unknown field");
            }
        }
    }

    private static Set<String> fields(String first, String... rest) {
        Set<String> result = new HashSet<String>();
        result.add(first);
        for (String value : rest) {
            result.add(value);
        }
        return result;
    }

    private static void fail(String source, ScriptParseException.Code code, String path,
                             int position, String detail) {
        throw new ScriptParseException(code, path, position, source, detail);
    }

    private static final class JsonNode {
        private final Object value;
        private final int position;

        private JsonNode(Object value, int position) {
            this.value = value;
            this.position = position;
        }
    }

    private static final class JsonObject {
        private final LinkedHashMap<String, JsonNode> values = new LinkedHashMap<String, JsonNode>();
        private final LinkedHashMap<String, Integer> keyPositions = new LinkedHashMap<String, Integer>();

        private JsonNode get(String key) {
            return values.get(key);
        }

        private boolean containsKey(String key) {
            return values.containsKey(key);
        }
    }

    private static final class Parser {
        private final String source;
        private int position;

        private Parser(String source) {
            this.source = source;
        }

        private JsonNode document() {
            if (source == null) {
                fail(null, ScriptParseException.Code.EMPTY_INPUT, "$", 0, "input is empty");
            }
            if (source.length() > MAX_SOURCE_LENGTH) {
                fail(source, ScriptParseException.Code.INPUT_TOO_LONG, "$", MAX_SOURCE_LENGTH,
                        "input is too long");
            }
            skipWhitespace();
            if (position == source.length()) {
                fail(source, ScriptParseException.Code.EMPTY_INPUT, "$", 0, "input is empty");
            }
            JsonNode result = value(0, "$");
            skipWhitespace();
            if (position != source.length()) {
                fail(source, ScriptParseException.Code.SYNTAX_ERROR, "$", position,
                        "trailing content");
            }
            return result;
        }

        private JsonNode value(int depth, String path) {
            if (depth > MAX_NESTING_DEPTH) {
                fail(source, ScriptParseException.Code.NESTING_TOO_DEEP, path, position,
                        "nesting is too deep");
            }
            if (position >= source.length()) {
                fail(source, ScriptParseException.Code.SYNTAX_ERROR, path, position,
                        "unexpected end of input");
            }
            int start = position;
            char c = source.charAt(position);
            if (c == '{') {
                return new JsonNode(object(depth, path), start);
            }
            if (c == '[') {
                return new JsonNode(array(depth, path), start);
            }
            if (c == '"') {
                return new JsonNode(string(path), start);
            }
            if (c == 't') {
                literal("true", path);
                return new JsonNode(Boolean.TRUE, start);
            }
            if (c == 'f') {
                literal("false", path);
                return new JsonNode(Boolean.FALSE, start);
            }
            if (c == 'n') {
                literal("null", path);
                return new JsonNode(null, start);
            }
            if (c == '-' || isAsciiDigit(c)) {
                return new JsonNode(number(path), start);
            }
            fail(source, ScriptParseException.Code.SYNTAX_ERROR, path, position,
                    "unexpected character");
            return null;
        }

        private JsonObject object(int depth, String path) {
            JsonObject result = new JsonObject();
            position++;
            skipWhitespace();
            if (take('}')) {
                return result;
            }
            while (true) {
                skipWhitespace();
                if (position >= source.length() || source.charAt(position) != '"') {
                    fail(source, ScriptParseException.Code.SYNTAX_ERROR, path, position,
                            "expected object key");
                }
                int keyPosition = position;
                String key = string(path);
                if (result.values.containsKey(key)) {
                    fail(source, ScriptParseException.Code.DUPLICATE_KEY, path, keyPosition,
                            "duplicate object key");
                }
                skipWhitespace();
                expect(':', path);
                skipWhitespace();
                JsonNode value = value(depth + 1, path + "." + key);
                result.values.put(key, value);
                result.keyPositions.put(key, Integer.valueOf(keyPosition));
                skipWhitespace();
                if (take('}')) {
                    return result;
                }
                expect(',', path);
                skipWhitespace();
            }
        }

        private List<JsonNode> array(int depth, String path) {
            List<JsonNode> result = new ArrayList<JsonNode>();
            position++;
            skipWhitespace();
            if (take(']')) {
                return result;
            }
            int index = 0;
            while (true) {
                skipWhitespace();
                result.add(value(depth + 1, path + "[" + index + "]"));
                index++;
                skipWhitespace();
                if (take(']')) {
                    return result;
                }
                expect(',', path);
            }
        }

        private String string(String path) {
            position++;
            StringBuilder result = new StringBuilder();
            while (position < source.length()) {
                char c = source.charAt(position++);
                if (c == '"') {
                    return result.toString();
                }
                if (c < 0x20) {
                    fail(source, ScriptParseException.Code.SYNTAX_ERROR, path, position - 1,
                            "control character in string");
                }
                if (c != '\\') {
                    result.append(c);
                    continue;
                }
                if (position >= source.length()) {
                    fail(source, ScriptParseException.Code.SYNTAX_ERROR, path, position,
                            "unfinished escape");
                }
                char escaped = source.charAt(position++);
                switch (escaped) {
                    case '"': result.append('"'); break;
                    case '\\': result.append('\\'); break;
                    case '/': result.append('/'); break;
                    case 'b': result.append('\b'); break;
                    case 'f': result.append('\f'); break;
                    case 'n': result.append('\n'); break;
                    case 'r': result.append('\r'); break;
                    case 't': result.append('\t'); break;
                    case 'u': result.append(unicode(path)); break;
                    default:
                        fail(source, ScriptParseException.Code.SYNTAX_ERROR, path, position - 1,
                                "invalid escape");
                }
            }
            fail(source, ScriptParseException.Code.SYNTAX_ERROR, path, position,
                    "unterminated string");
            return "";
        }

        private char unicode(String path) {
            if (position + 4 > source.length()) {
                fail(source, ScriptParseException.Code.SYNTAX_ERROR, path, position,
                        "incomplete unicode escape");
            }
            int result = 0;
            for (int i = 0; i < 4; i++) {
                int digit = Character.digit(source.charAt(position + i), 16);
                if (digit < 0) {
                    fail(source, ScriptParseException.Code.SYNTAX_ERROR, path, position + i,
                            "invalid unicode escape");
                }
                result = (result << 4) | digit;
            }
            position += 4;
            return (char) result;
        }

        private Object number(String path) {
            int start = position;
            if (take('-')) {
                if (position >= source.length() || !isAsciiDigit(source.charAt(position))) {
                    fail(source, ScriptParseException.Code.SYNTAX_ERROR, path, position,
                            "invalid number");
                }
            }
            if (source.charAt(position) == '0') {
                position++;
                if (position < source.length() && isAsciiDigit(source.charAt(position))) {
                    fail(source, ScriptParseException.Code.SYNTAX_ERROR, path, position,
                            "invalid number");
                }
            } else {
                while (position < source.length() && isAsciiDigit(source.charAt(position))) {
                    position++;
                }
            }
            boolean floating = false;
            if (take('.')) {
                floating = true;
                int fractionStart = position;
                while (position < source.length() && isAsciiDigit(source.charAt(position))) {
                    position++;
                }
                if (position == fractionStart) {
                    fail(source, ScriptParseException.Code.SYNTAX_ERROR, path, position,
                            "invalid fraction");
                }
            }
            if (position < source.length()
                    && (source.charAt(position) == 'e' || source.charAt(position) == 'E')) {
                floating = true;
                position++;
                if (position < source.length()
                        && (source.charAt(position) == '+' || source.charAt(position) == '-')) {
                    position++;
                }
                int exponentStart = position;
                while (position < source.length() && isAsciiDigit(source.charAt(position))) {
                    position++;
                }
                if (position == exponentStart) {
                    fail(source, ScriptParseException.Code.SYNTAX_ERROR, path, position,
                            "invalid exponent");
                }
            }
            String raw = source.substring(start, position);
            try {
                if (!floating) {
                    return Long.valueOf(Long.parseLong(raw));
                }
                double value = Double.parseDouble(raw);
                if (Double.isInfinite(value) || Double.isNaN(value)) {
                    fail(source, ScriptParseException.Code.SYNTAX_ERROR, path, start,
                            "number is out of range");
                }
                return Double.valueOf(value);
            } catch (NumberFormatException exception) {
                fail(source, ScriptParseException.Code.SYNTAX_ERROR, path, start,
                        "invalid number");
                return null;
            }
        }

        private void literal(String word, String path) {
            if (!source.startsWith(word, position)) {
                fail(source, ScriptParseException.Code.SYNTAX_ERROR, path, position,
                        "invalid literal");
            }
            position += word.length();
        }

        private void skipWhitespace() {
            while (position < source.length()) {
                char c = source.charAt(position);
                if (c == ' ' || c == '\t' || c == '\r' || c == '\n') {
                    position++;
                } else {
                    return;
                }
            }
        }

        private boolean take(char expected) {
            if (position < source.length() && source.charAt(position) == expected) {
                position++;
                return true;
            }
            return false;
        }

        private void expect(char expected, String path) {
            if (!take(expected)) {
                fail(source, ScriptParseException.Code.SYNTAX_ERROR, path, position,
                        "unexpected punctuation");
            }
        }
    }
}
