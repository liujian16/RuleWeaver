package com.ruleweaver.core.context;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Holds the data being processed by the rule engine, along with external
 * parameters and an accumulated list of validation errors.
 *
 * <p>Supports path-based access into nested maps and arrays using dot notation
 * and bracket index notation, e.g. {@code "material.units[0].code"}.</p>
 */
public class RuleContext {

    private static final Pattern ARRAY_INDEX_PATTERN = Pattern.compile("^(.+?)\\[(\\d+)]$");

    private final Map<String, Object> data;
    private final Map<String, Object> params;
    private final List<ValidationError> errors;

    /**
     * Create a context with the given data map.
     */
    public RuleContext(Map<String, Object> data) {
        this.data = data;
        this.params = new HashMap<>();
        this.errors = new ArrayList<>();
    }

    /**
     * Internal constructor used by {@link #createChild(Map, String)}.
     */
    private RuleContext(Map<String, Object> data, Map<String, Object> params, List<ValidationError> errors) {
        this.data = data;
        this.params = params;
        this.errors = errors;
    }

    /**
     * Static factory method.
     */
    public static RuleContext of(Map<String, Object> data) {
        return new RuleContext(data);
    }

    // ---------------------------------------------------------------
    // Parameters
    // ---------------------------------------------------------------

    /**
     * Add an external parameter. Returns {@code this} for chaining.
     */
    public RuleContext withParam(String key, Object value) {
        params.put(key, value);
        return this;
    }

    /**
     * Retrieve a parameter by key, or {@code null} if absent.
     */
    public Object getParam(String key) {
        return params.get(key);
    }

    // ---------------------------------------------------------------
    // Path-based get / set
    // ---------------------------------------------------------------

    /**
     * Retrieve a value from the data map using a dot-separated path.
     *
     * <p>Supports nested map navigation and array index access:
     * <ul>
     *   <li>{@code "status"} → simple key lookup</li>
     *   <li>{@code "material.status"} → nested map navigation</li>
     *   <li>{@code "material.units[0].code"} → array index + map navigation</li>
     * </ul>
     *
     * @param path dot-separated path, optionally with bracket index notation
     * @return the value at the path, or {@code null} if any segment is missing
     */
    @SuppressWarnings("unchecked")
    public Object get(String path) {
        if (path == null || path.isEmpty()) {
            return null;
        }

        Object current = this.data;
        String[] segments = path.split("\\.");

        for (String segment : segments) {
            if (current == null) {
                return null;
            }

            // Check for array index notation, e.g. "units[0]"
            Matcher matcher = ARRAY_INDEX_PATTERN.matcher(segment);
            if (matcher.matches()) {
                String key = matcher.group(1);
                int index = Integer.parseInt(matcher.group(2));

                if (current instanceof Map) {
                    current = ((Map<String, Object>) current).get(key);
                } else {
                    return null;
                }

                if (current instanceof List) {
                    List<?> list = (List<?>) current;
                    if (index < 0 || index >= list.size()) {
                        return null;
                    }
                    current = list.get(index);
                } else {
                    return null;
                }
            } else {
                if (current instanceof Map) {
                    current = ((Map<String, Object>) current).get(segment);
                } else {
                    return null;
                }
            }
        }

        return current;
    }

    /**
     * Set a value in the data map at the given dot-separated path.
     *
     * <p>Navigates through nested maps and arrays to set the leaf value.
     * The data map and intermediate maps must be mutable.</p>
     *
     * @param path  dot-separated path, optionally with bracket index notation
     * @param value the value to set
     */
    @SuppressWarnings("unchecked")
    public void set(String path, Object value) {
        if (path == null || path.isEmpty()) {
            return;
        }

        String[] segments = path.split("\\.");
        Object current = this.data;

        for (int i = 0; i < segments.length - 1; i++) {
            String segment = segments[i];
            Matcher matcher = ARRAY_INDEX_PATTERN.matcher(segment);
            if (matcher.matches()) {
                String key = matcher.group(1);
                int index = Integer.parseInt(matcher.group(2));

                current = ((Map<String, Object>) current).get(key);
                current = ((List<Object>) current).get(index);
            } else {
                current = ((Map<String, Object>) current).get(segment);
            }
        }

        // Set the final segment
        String lastSegment = segments[segments.length - 1];
        Matcher matcher = ARRAY_INDEX_PATTERN.matcher(lastSegment);
        if (matcher.matches()) {
            String key = matcher.group(1);
            int index = Integer.parseInt(matcher.group(2));

            Object container = ((Map<String, Object>) current).get(key);
            ((List<Object>) container).set(index, value);
        } else {
            ((Map<String, Object>) current).put(lastSegment, value);
        }
    }

    // ---------------------------------------------------------------
    // Data and errors
    // ---------------------------------------------------------------

    /**
     * @return the data map reference
     */
    public Map<String, Object> data() {
        return data;
    }

    /**
     * Add a validation error.
     */
    public void addError(ValidationError error) {
        errors.add(error);
    }

    /**
     * @return the accumulated validation errors
     */
    public List<ValidationError> errors() {
        return errors;
    }

    // ---------------------------------------------------------------
    // Child context (FOR EACH iteration)
    // ---------------------------------------------------------------

    /**
     * Create a child context for iterating over a collection.
     *
     * <p>The child context has its own scoped data but shares the
     * {@code params} map and {@code errors} list with the parent,
     * so errors added in a child are visible in the parent.</p>
     *
     * @param scopedData  the data for this iteration
     * @param scopePrefix the path prefix that identifies the scope
     * @return a new child context
     */
    public RuleContext createChild(Map<String, Object> scopedData, String scopePrefix) {
        return new RuleContext(scopedData, this.params, this.errors);
    }
}
