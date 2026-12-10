package com.example.chessera;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Pure-Java JSON codec for exporting and importing Chessera user settings
 * and local profile preferences completely offline without external dependencies.
 */
public final class SettingsBackupCodec {

    public static final String FORMAT_V1 = "chessera_settings_v1";
    public static final int MAX_JSON_BYTES = 256 * 1024;

    private SettingsBackupCodec() {}

    public static String encodeJson(
            Map<String, Object> settingsMap,
            Map<String, Object> localProfileMap,
            long exportedAtMs
    ) {
        StringBuilder sb = new StringBuilder(1024);
        sb.append("{\n");
        appendField(sb, "format", FORMAT_V1, 2, true);
        appendField(sb, "schemaVersion", 1, 2, true);
        appendField(sb, "exportedAtMs", exportedAtMs, 2, true);

        sb.append("  \"settings\": ");
        appendObject(sb, settingsMap, 2);
        if (localProfileMap != null && !localProfileMap.isEmpty()) {
            sb.append(",\n  \"localProfile\": ");
            appendObject(sb, localProfileMap, 2);
        }
        sb.append("\n}\n");
        return sb.toString();
    }

    public static final class ParsedBackup {
        public final String format;
        public final Map<String, Object> settings;
        public final Map<String, Object> localProfile;

        public ParsedBackup(String format, Map<String, Object> settings, Map<String, Object> localProfile) {
            this.format = format;
            this.settings = settings;
            this.localProfile = localProfile;
        }
    }

    @SuppressWarnings("unchecked")
    public static ParsedBackup decodeJson(String rawJson) {
        if (rawJson == null || rawJson.trim().isEmpty()) {
            throw new IllegalArgumentException("Settings file is empty.");
        }
        if (rawJson.length() > MAX_JSON_BYTES) {
            throw new IllegalArgumentException("Settings file is too large.");
        }
        Object rootObj = new JsonParser(rawJson).parseRoot();
        if (!(rootObj instanceof Map)) {
            throw new IllegalArgumentException("Invalid settings JSON object.");
        }
        Map<String, Object> root = (Map<String, Object>) rootObj;
        Object formatObj = root.get("format");
        String format = formatObj instanceof String ? (String) formatObj : "";
        if (!FORMAT_V1.equals(format)) {
            throw new IllegalArgumentException("Unrecognized Chessera settings format.");
        }
        Object settingsObj = root.get("settings");
        if (!(settingsObj instanceof Map)) {
            throw new IllegalArgumentException("Missing settings section.");
        }
        Map<String, Object> settings = (Map<String, Object>) settingsObj;
        Map<String, Object> localProfile = null;
        Object profileObj = root.get("localProfile");
        if (profileObj instanceof Map) {
            localProfile = (Map<String, Object>) profileObj;
        }
        return new ParsedBackup(format, settings, localProfile);
    }

    private static void appendObject(StringBuilder sb, Map<String, Object> map, int indent) {
        if (map == null || map.isEmpty()) {
            sb.append("{}");
            return;
        }
        sb.append("{\n");
        int i = 0;
        int size = map.size();
        for (Map.Entry<String, Object> entry : map.entrySet()) {
            i++;
            appendField(sb, entry.getKey(), entry.getValue(), indent + 2, i < size);
        }
        appendIndent(sb, indent);
        sb.append('}');
    }

    private static void appendField(StringBuilder sb, String key, Object val, int indent, boolean comma) {
        appendIndent(sb, indent);
        appendQuotedString(sb, key);
        sb.append(": ");
        if (val == null) {
            sb.append("null");
        } else if (val instanceof Boolean || val instanceof Number) {
            sb.append(val.toString());
        } else {
            appendQuotedString(sb, val.toString());
        }
        if (comma) sb.append(',');
        sb.append('\n');
    }

    private static void appendIndent(StringBuilder sb, int spaces) {
        for (int i = 0; i < spaces; i++) sb.append(' ');
    }

    private static void appendQuotedString(StringBuilder sb, String s) {
        sb.append('"');
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            switch (c) {
                case '"': sb.append("\\\""); break;
                case '\\': sb.append("\\\\"); break;
                case '\b': sb.append("\\b"); break;
                case '\f': sb.append("\\f"); break;
                case '\n': sb.append("\\n"); break;
                case '\r': sb.append("\\r"); break;
                case '\t': sb.append("\\t"); break;
                default:
                    if (c < 0x20) {
                        sb.append(String.format(java.util.Locale.US, "\\u%04x", (int) c));
                    } else {
                        sb.append(c);
                    }
            }
        }
        sb.append('"');
    }

    private static final class JsonParser {
        private final String s;
        private int pos;

        JsonParser(String s) {
            this.s = s;
            this.pos = 0;
        }

        Object parseRoot() {
            skipWhitespace();
            // Strip optional UTF-8 BOM
            if (pos < s.length() && s.charAt(pos) == '\uFEFF') {
                pos++;
                skipWhitespace();
            }
            Object val = parseValue();
            skipWhitespace();
            if (pos < s.length()) {
                throw new IllegalArgumentException("Unexpected trailing JSON content.");
            }
            return val;
        }

        private Object parseValue() {
            skipWhitespace();
            if (pos >= s.length()) throw new IllegalArgumentException("Unexpected end of JSON.");
            char c = s.charAt(pos);
            if (c == '{') return parseObject();
            if (c == '[') return parseArray();
            if (c == '"') return parseString();
            if (c == 't' && s.startsWith("true", pos)) {
                pos += 4;
                return Boolean.TRUE;
            }
            if (c == 'f' && s.startsWith("false", pos)) {
                pos += 5;
                return Boolean.FALSE;
            }
            if (c == 'n' && s.startsWith("null", pos)) {
                pos += 4;
                return null;
            }
            if (c == '-' || (c >= '0' && c <= '9')) return parseNumber();
            throw new IllegalArgumentException("Unexpected character in JSON at offset " + pos);
        }

        private Map<String, Object> parseObject() {
            expect('{');
            Map<String, Object> map = new LinkedHashMap<>();
            skipWhitespace();
            if (peek('}')) {
                pos++;
                return map;
            }
            while (true) {
                skipWhitespace();
                String key = parseString();
                skipWhitespace();
                expect(':');
                Object value = parseValue();
                map.put(key, value);
                skipWhitespace();
                if (peek(',')) {
                    pos++;
                } else if (peek('}')) {
                    pos++;
                    break;
                } else {
                    throw new IllegalArgumentException("Expected ',' or '}' in JSON object.");
                }
            }
            return map;
        }

        private java.util.List<Object> parseArray() {
            expect('[');
            java.util.List<Object> list = new java.util.ArrayList<>();
            skipWhitespace();
            if (peek(']')) {
                pos++;
                return list;
            }
            while (true) {
                list.add(parseValue());
                skipWhitespace();
                if (peek(',')) {
                    pos++;
                } else if (peek(']')) {
                    pos++;
                    break;
                } else {
                    throw new IllegalArgumentException("Expected ',' or ']' in JSON array.");
                }
            }
            return list;
        }

        private String parseString() {
            expect('"');
            StringBuilder sb = new StringBuilder();
            while (pos < s.length()) {
                char c = s.charAt(pos++);
                if (c == '"') return sb.toString();
                if (c == '\\') {
                    if (pos >= s.length()) throw new IllegalArgumentException("Unterminated escape in string.");
                    char esc = s.charAt(pos++);
                    switch (esc) {
                        case '"': sb.append('"'); break;
                        case '\\': sb.append('\\'); break;
                        case '/': sb.append('/'); break;
                        case 'b': sb.append('\b'); break;
                        case 'f': sb.append('\f'); break;
                        case 'n': sb.append('\n'); break;
                        case 'r': sb.append('\r'); break;
                        case 't': sb.append('\t'); break;
                        case 'u':
                            if (pos + 4 > s.length()) {
                                throw new IllegalArgumentException("Invalid unicode escape.");
                            }
                            sb.append((char) Integer.parseInt(s.substring(pos, pos + 4), 16));
                            pos += 4;
                            break;
                        default:
                            throw new IllegalArgumentException("Invalid escape sequence: \\" + esc);
                    }
                } else {
                    sb.append(c);
                }
            }
            throw new IllegalArgumentException("Unterminated JSON string.");
        }

        private Number parseNumber() {
            int start = pos;
            if (s.charAt(pos) == '-') pos++;
            while (pos < s.length() && s.charAt(pos) >= '0' && s.charAt(pos) <= '9') pos++;
            boolean isFloat = false;
            if (pos < s.length() && s.charAt(pos) == '.') {
                isFloat = true;
                pos++;
                while (pos < s.length() && s.charAt(pos) >= '0' && s.charAt(pos) <= '9') pos++;
            }
            if (pos < s.length() && (s.charAt(pos) == 'e' || s.charAt(pos) == 'E')) {
                isFloat = true;
                pos++;
                if (pos < s.length() && (s.charAt(pos) == '+' || s.charAt(pos) == '-')) pos++;
                while (pos < s.length() && s.charAt(pos) >= '0' && s.charAt(pos) <= '9') pos++;
            }
            String numStr = s.substring(start, pos);
            if (isFloat) {
                return Double.parseDouble(numStr);
            }
            long l = Long.parseLong(numStr);
            if (l >= Integer.MIN_VALUE && l <= Integer.MAX_VALUE) {
                return (int) l;
            }
            return l;
        }

        private void skipWhitespace() {
            while (pos < s.length()) {
                char c = s.charAt(pos);
                if (c == ' ' || c == '\n' || c == '\r' || c == '\t') {
                    pos++;
                } else {
                    break;
                }
            }
        }

        private boolean peek(char c) {
            return pos < s.length() && s.charAt(pos) == c;
        }

        private void expect(char expected) {
            if (pos >= s.length() || s.charAt(pos) != expected) {
                throw new IllegalArgumentException("Expected '" + expected + "' at offset " + pos);
            }
            pos++;
        }
    }
}
