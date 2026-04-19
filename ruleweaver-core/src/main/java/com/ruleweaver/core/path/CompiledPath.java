package com.ruleweaver.core.path;

import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Pre-compiled path for fast nested object access.
 * <p>
 * Parses a dot-separated path with optional bracket notation
 * (e.g. {@code "material.units[*].code"}) into a list of tokens
 * that can be used for efficient resolution against a {@code Map<String, Object>}.
 */
public class CompiledPath {

    /**
     * Token types for path segments.
     */
    public enum TokenType { FIELD, WILDCARD, INDEX }

    /**
     * A single segment in a compiled path.
     *
     * @param type  the token type
     * @param value the field name (for FIELD), "*" (for WILDCARD), or string of the index (for INDEX)
     * @param index the numeric index (for INDEX), or -1 otherwise
     */
    public record PathToken(TokenType type, String value, int index) {
        /** Create a FIELD token. */
        public static PathToken field(String name) { return new PathToken(TokenType.FIELD, name, -1); }
        /** Create a WILDCARD token. */
        public static PathToken wildcard() { return new PathToken(TokenType.WILDCARD, "*", -1); }
        /** Create an INDEX token. */
        public static PathToken index(int idx) { return new PathToken(TokenType.INDEX, String.valueOf(idx), idx); }
    }

    private static final Pattern BRACKET_PATTERN = Pattern.compile("^(.+?)\\[(\\d+|\\*)]$");

    private final List<PathToken> tokens;
    private final String originalPath;

    private CompiledPath(List<PathToken> tokens, String originalPath) {
        this.tokens = Collections.unmodifiableList(tokens);
        this.originalPath = originalPath;
    }

    /**
     * Compile a path string into a list of tokens.
     *
     * <p>Supported forms:
     * <ul>
     *   <li>{@code "status"} → [FIELD("status")]</li>
     *   <li>{@code "material.type"} → [FIELD("material"), FIELD("type")]</li>
     *   <li>{@code "units[*]"} → [FIELD("units"), WILDCARD]</li>
     *   <li>{@code "units[3]"} → [FIELD("units"), INDEX(3)]</li>
     *   <li>{@code "material.units[*].code"} → [FIELD("material"), FIELD("units"), WILDCARD, FIELD("code")]</li>
     * </ul>
     *
     * @param path the path string to compile
     * @return a CompiledPath instance
     */
    public static CompiledPath compile(String path) {
        if (path == null || path.isEmpty()) {
            return new CompiledPath(Collections.emptyList(), path != null ? path : "");
        }

        List<PathToken> tokens = new ArrayList<>();
        String[] segments = path.split("\\.");

        for (String segment : segments) {
            Matcher matcher = BRACKET_PATTERN.matcher(segment);
            if (matcher.matches()) {
                String fieldName = matcher.group(1);
                String bracketContent = matcher.group(2);

                tokens.add(PathToken.field(fieldName));

                if ("*".equals(bracketContent)) {
                    tokens.add(PathToken.wildcard());
                } else {
                    tokens.add(PathToken.index(Integer.parseInt(bracketContent)));
                }
            } else {
                tokens.add(PathToken.field(segment));
            }
        }

        return new CompiledPath(tokens, path);
    }

    /**
     * Resolve this path against a data map and return the value.
     *
     * <p>When a WILDCARD token is encountered, the result is a {@code List<?>}
     * containing the resolved values for each element in the collection at that point.</p>
     *
     * @param data the data map to resolve against
     * @return the value at this path, or null if any segment is missing
     */
    @SuppressWarnings("unchecked")
    public Object resolve(Map<String, Object> data) {
        if (data == null || tokens.isEmpty()) {
            return null;
        }

        Object current = data;

        for (int i = 0; i < tokens.size(); i++) {
            if (current == null) {
                return null;
            }

            PathToken token = tokens.get(i);

            switch (token.type()) {
                case FIELD -> {
                    if (current instanceof Map) {
                        current = ((Map<String, Object>) current).get(token.value());
                    } else {
                        return null;
                    }
                }
                case INDEX -> {
                    if (current instanceof List) {
                        List<?> list = (List<?>) current;
                        if (token.index() < 0 || token.index() >= list.size()) {
                            return null;
                        }
                        current = list.get(token.index());
                    } else {
                        return null;
                    }
                }
                case WILDCARD -> {
                    if (current instanceof List) {
                        List<?> list = (List<?>) current;
                        // Collect remaining path resolution for each element
                        List<Object> results = new ArrayList<>();
                        List<PathToken> remainingTokens = tokens.subList(i + 1, tokens.size());

                        for (Object element : list) {
                            if (remainingTokens.isEmpty()) {
                                results.add(element);
                            } else if (element instanceof Map) {
                                results.add(resolveTokens((Map<String, Object>) element, remainingTokens));
                            } else {
                                results.add(null);
                            }
                        }
                        return results;
                    } else {
                        return null;
                    }
                }
            }
        }

        return current;
    }

    /**
     * Resolve remaining tokens against a sub-map (used by wildcard expansion).
     */
    @SuppressWarnings("unchecked")
    private Object resolveTokens(Map<String, Object> data, List<PathToken> remainingTokens) {
        Object current = data;

        for (PathToken token : remainingTokens) {
            if (current == null) {
                return null;
            }

            switch (token.type()) {
                case FIELD -> {
                    if (current instanceof Map) {
                        current = ((Map<String, Object>) current).get(token.value());
                    } else {
                        return null;
                    }
                }
                case INDEX -> {
                    if (current instanceof List) {
                        List<?> list = (List<?>) current;
                        if (token.index() < 0 || token.index() >= list.size()) {
                            return null;
                        }
                        current = list.get(token.index());
                    } else {
                        return null;
                    }
                }
                case WILDCARD -> {
                    // Nested wildcards not commonly needed; return null for simplicity
                    return null;
                }
            }
        }

        return current;
    }

    /**
     * Set a value at this path in the given data map.
     *
     * <p>Navigates through nested maps, creating intermediate maps as needed.
     * Does not support WILDCARD tokens for set operations.</p>
     *
     * @param data  the data map to modify
     * @param value the value to set
     */
    @SuppressWarnings("unchecked")
    public void setValue(Map<String, Object> data, Object value) {
        if (data == null || tokens.isEmpty()) {
            return;
        }

        Object current = data;

        for (int i = 0; i < tokens.size() - 1; i++) {
            PathToken token = tokens.get(i);

            switch (token.type()) {
                case FIELD -> {
                    Object next = ((Map<String, Object>) current).get(token.value());
                    if (next == null) {
                        next = new HashMap<String, Object>();
                        ((Map<String, Object>) current).put(token.value(), next);
                    }
                    current = next;
                }
                case INDEX -> {
                    if (current instanceof List) {
                        List<Object> list = (List<Object>) current;
                        if (token.index() >= 0 && token.index() < list.size()) {
                            current = list.get(token.index());
                        }
                    }
                }
                case WILDCARD -> {
                    // Cannot set through wildcard
                    return;
                }
            }
        }

        // Set the final token
        PathToken lastToken = tokens.get(tokens.size() - 1);
        switch (lastToken.type()) {
            case FIELD -> ((Map<String, Object>) current).put(lastToken.value(), value);
            case INDEX -> {
                // Navigate to the parent list and set at index
                // This requires the parent to be a list
            }
            case WILDCARD -> { /* Cannot set through wildcard */ }
        }
    }

    /**
     * Convenience method: resolve the path and set the value in one call.
     *
     * @param data  the data map
     * @param value the value to set
     */
    public void resolveAndSet(Map<String, Object> data, Object value) {
        setValue(data, value);
    }

    /**
     * @return the list of path tokens
     */
    public List<PathToken> tokens() {
        return tokens;
    }

    /**
     * @return the original path string
     */
    public String originalPath() {
        return originalPath;
    }

    @Override
    public String toString() {
        return "CompiledPath[" + originalPath + "]";
    }
}
