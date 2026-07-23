package com.rubberband75.stonewakerrelics.command;

import com.rubberband75.stonewakerrelics.config.PatternShape;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Parses a {@code give}-command item token that may carry a trailing
 * {@code [stonewaker:dimensions={...}]} component suffix, e.g.
 * {@code tunnel[stonewaker:dimensions={width:3,height:12}]} or
 * {@code ascending[stonewaker:dimensions={height: 12, width: 3}]} — always on
 * the {@code <pattern>} token (the dimensions describe the pattern's own
 * geometry, same as {@code relics.*}/{@code enchantments.*} in config.yml,
 * never on {@code <material>}). Loosely mirrors vanilla's own
 * {@code <item>[<components>]} give syntax: outer {@code key=value} pairs, an
 * inner {@code {key: value}} SNBT-style compound for the value itself. Any of
 * {@code width}/{@code height}/{@code length} left out is resolved from the
 * pattern's configured shape by {@link #resolve}.
 *
 * <p>{@link StonewakerCommand} reassembles bracket-spanning raw tokens before
 * parsing, so spaces are allowed inside the brackets exactly like the example
 * above, even though the server hands command args over already
 * whitespace-split.
 */
public record ItemPropertyArgument(String id, Integer width, Integer height, Integer length) {

    public static ItemPropertyArgument parse(String token) {
        int bracket = token.indexOf('[');
        if (bracket < 0) {
            return new ItemPropertyArgument(token, null, null, null);
        }
        if (token.charAt(token.length() - 1) != ']') {
            throw new IllegalArgumentException("Unclosed '[' in: " + token);
        }
        String id = token.substring(0, bracket);
        String body = token.substring(bracket + 1, token.length() - 1);
        Integer width = null;
        Integer height = null;
        Integer length = null;
        for (String component : splitTopLevel(body, ',')) {
            if (component.isBlank()) {
                continue;
            }
            String[] kv = splitOnce(component, '=');
            String key = kv[0].trim();
            if (!key.equalsIgnoreCase("stonewaker:dimensions")) {
                throw new IllegalArgumentException("Unknown item property: " + key);
            }
            String value = kv[1].trim();
            if (value.length() < 2 || value.charAt(0) != '{' || value.charAt(value.length() - 1) != '}') {
                throw new IllegalArgumentException("stonewaker:dimensions must be a {...} compound, got: " + value);
            }
            for (String field : splitTopLevel(value.substring(1, value.length() - 1), ',')) {
                if (field.isBlank()) {
                    continue;
                }
                String[] fkv = splitOnce(field, ':');
                String fieldName = fkv[0].trim().toLowerCase(Locale.ROOT);
                int fieldValue = parseFieldValue(fieldName, fkv[1].trim());
                switch (fieldName) {
                    case "width" -> width = requireUnset(width, fieldValue, "width");
                    case "height" -> height = requireUnset(height, fieldValue, "height");
                    case "length" -> length = requireUnset(length, fieldValue, "length");
                    default -> throw new IllegalArgumentException("Unknown dimension field: " + fieldName);
                }
            }
        }
        return new ItemPropertyArgument(id, width, height, length);
    }

    public boolean hasShapeOverride() {
        return width != null || height != null || length != null;
    }

    /** {@code base}'s own width/height/length wherever this argument left a field unset. */
    public PatternShape resolve(PatternShape base) {
        return new PatternShape(
                width != null ? width : base.width(),
                height != null ? height : base.height(),
                length != null ? length : base.length());
    }

    private static Integer requireUnset(Integer current, int value, String field) {
        if (current != null) {
            throw new IllegalArgumentException("Duplicate dimension field: " + field);
        }
        return value;
    }

    private static int parseFieldValue(String field, String raw) {
        try {
            return Integer.parseInt(raw);
        } catch (NumberFormatException ex) {
            throw new IllegalArgumentException(field + " must be a whole number, got: " + raw);
        }
    }

    /** Splits {@code s} on top-level occurrences of {@code delimiter}, ignoring any inside a {@code {..}} nesting. */
    private static List<String> splitTopLevel(String s, char delimiter) {
        List<String> parts = new ArrayList<>();
        int depth = 0;
        int start = 0;
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c == '{') {
                depth++;
            } else if (c == '}') {
                depth--;
            } else if (c == delimiter && depth == 0) {
                parts.add(s.substring(start, i));
                start = i + 1;
            }
        }
        parts.add(s.substring(start));
        return parts;
    }

    private static String[] splitOnce(String s, char separator) {
        int idx = s.indexOf(separator);
        if (idx < 0) {
            throw new IllegalArgumentException("Expected '" + separator + "' in: " + s);
        }
        return new String[] {s.substring(0, idx), s.substring(idx + 1)};
    }
}
