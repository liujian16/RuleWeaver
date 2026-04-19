package com.ruleweaver.loader;

import com.ruleweaver.core.model.*;
import com.ruleweaver.core.parser.ExpressionParser;

import java.io.*;
import java.nio.file.*;
import java.util.*;

/**
 * Loads rules from a CSV file.
 * <p>
 * Expected columns: RuleCode, RuleName, RuleType, Scope, Condition, Target,
 * Expression, ErrorMessage, Priority, Enabled.
 * <p>
 * Uses a state-machine CSV parser that respects double-quoted fields (RFC 4180 style),
 * so expressions containing commas (e.g. CASE ... WHEN ... THEN) are handled correctly.
 * Blank lines and lines starting with {@code #} are skipped.
 */
public class CsvRuleSource implements RuleSource {

    private static final Set<String> HEADERS = Set.of(
            "RuleCode", "RuleName", "RuleType", "Scope", "Condition",
            "Target", "Expression", "ErrorMessage", "Priority", "Enabled"
    );

    private final Path csvPath;
    private final ExpressionParser parser;

    public CsvRuleSource(Path csvPath) {
        this.csvPath = csvPath;
        this.parser = new ExpressionParser();
    }

    @Override
    public List<RuleNode> load() {
        if (!Files.exists(csvPath)) {
            throw new RuntimeException("Rule file not found: " + csvPath.toAbsolutePath());
        }

        try (BufferedReader reader = Files.newBufferedReader(csvPath)) {
            String headerLine = skipToHeader(reader);
            if (headerLine == null) {
                return List.of();
            }

            List<String> headers = parseCsvLine(headerLine);
            Map<String, Integer> index = buildIndex(headers);

            List<RuleNode> rules = new ArrayList<>();
            String line;
            while ((line = reader.readLine()) != null) {
                line = line.trim();
                if (line.isEmpty() || line.startsWith("#")) {
                    continue;
                }

                List<String> fields = parseCsvLine(line);
                rules.add(buildRule(fields, index));
            }
            return rules;

        } catch (IOException e) {
            throw new RuntimeException("Failed to read rule file: " + csvPath.toAbsolutePath(), e);
        } catch (Exception e) {
            if (e instanceof RuntimeException) throw (RuntimeException) e;
            throw new RuntimeException("Failed to load rules from: " + csvPath.toAbsolutePath(), e);
        }
    }

    // -------------------------------------------------------------------------
    // CSV line parser (state machine, handles double-quoted fields)
    // -------------------------------------------------------------------------

    /**
     * Parses a single CSV line into fields, respecting double-quoted fields.
     * Inside a quoted field, {@code ""} represents a literal double-quote.
     */
    static List<String> parseCsvLine(String line) {
        List<String> fields = new ArrayList<>();
        StringBuilder current = new StringBuilder();
        int len = line.length();
        int i = 0;
        boolean inQuotes = false;

        while (i < len) {
            char ch = line.charAt(i);

            if (inQuotes) {
                if (ch == '"') {
                    // Look ahead: "" means escaped quote, otherwise end of quoted field
                    if (i + 1 < len && line.charAt(i + 1) == '"') {
                        current.append('"');
                        i += 2;
                    } else {
                        inQuotes = false;
                        i++;
                    }
                } else {
                    current.append(ch);
                    i++;
                }
            } else {
                if (ch == '"') {
                    inQuotes = true;
                    i++;
                } else if (ch == ',') {
                    fields.add(current.toString().trim());
                    current.setLength(0);
                    i++;
                } else {
                    current.append(ch);
                    i++;
                }
            }
        }

        // Add the last field
        fields.add(current.toString().trim());
        return fields;
    }

    // -------------------------------------------------------------------------
    // Internal helpers
    // -------------------------------------------------------------------------

    private String skipToHeader(BufferedReader reader) throws IOException {
        String line;
        while ((line = reader.readLine()) != null) {
            line = line.trim();
            if (line.isEmpty() || line.startsWith("#")) {
                continue;
            }
            // Check if this looks like a header line
            List<String> fields = parseCsvLine(line);
            if (!fields.isEmpty() && HEADERS.contains(fields.getFirst())) {
                return line;
            }
        }
        return null;
    }

    private Map<String, Integer> buildIndex(List<String> headers) {
        Map<String, Integer> index = new HashMap<>();
        for (int i = 0; i < headers.size(); i++) {
            index.put(headers.get(i).trim(), i);
        }
        return index;
    }

    private RuleNode buildRule(List<String> fields, Map<String, Integer> index) {
        String code = get(fields, index, "RuleCode");
        String name = get(fields, index, "RuleName");
        RuleNode.RuleType type = parseRuleType(get(fields, index, "RuleType"));
        ScopeNode scope = parseScope(get(fields, index, "Scope"));
        ExpressionNode condition = parseExpressionOrNull(get(fields, index, "Condition"));
        PathNode target = parseTarget(get(fields, index, "Target"));
        ExpressionNode expression = parseExpressionOrNull(get(fields, index, "Expression"));
        String errorMessage = getOrNull(get(fields, index, "ErrorMessage"));
        int priority = parseIntOrDefault(get(fields, index, "Priority"), 0);
        boolean enabled = parseBooleanOrDefault(get(fields, index, "Enabled"), true);

        return new RuleNode(code, name, type, scope, condition, target, expression,
                errorMessage, priority, enabled);
    }

    private String get(List<String> fields, Map<String, Integer> index, String header) {
        Integer idx = index.get(header);
        if (idx == null || idx >= fields.size()) {
            return "";
        }
        return fields.get(idx);
    }

    private String getOrNull(String value) {
        return (value == null || value.isEmpty()) ? null : value;
    }

    private RuleNode.RuleType parseRuleType(String value) {
        if (value == null || value.isEmpty()) {
            throw new IllegalArgumentException("RuleType is required");
        }
        return RuleNode.RuleType.valueOf(value.trim().toUpperCase());
    }

    private ScopeNode parseScope(String value) {
        if (value == null || value.isEmpty()) {
            return null;
        }
        value = value.trim();
        if (value.toUpperCase().startsWith("FOR EACH")) {
            // Extract the path after "FOR EACH"
            String path = value.substring("FOR EACH".length()).trim();
            return new ScopeNode(path, true);
        }
        return new ScopeNode(value, false);
    }

    private ExpressionNode parseExpressionOrNull(String value) {
        if (value == null || value.isEmpty()) {
            return null;
        }
        return parser.parse(value.trim());
    }

    private PathNode parseTarget(String value) {
        if (value == null || value.isEmpty()) {
            return null;
        }
        return new PathNode(value.trim());
    }

    private int parseIntOrDefault(String value, int defaultVal) {
        if (value == null || value.isEmpty()) {
            return defaultVal;
        }
        try {
            return Integer.parseInt(value.trim());
        } catch (NumberFormatException e) {
            return defaultVal;
        }
    }

    private boolean parseBooleanOrDefault(String value, boolean defaultVal) {
        if (value == null || value.isEmpty()) {
            return defaultVal;
        }
        return Boolean.parseBoolean(value.trim());
    }
}
