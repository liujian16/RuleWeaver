package com.ruleweaver.benchmark;

import com.ruleweaver.core.model.*;

import java.util.*;

/**
 * Generates large rule sets for benchmarking.
 * <p>
 * Produces 200 SET rules and 200 ASSERT rules with varying complexity levels:
 * <ul>
 *   <li>Simple — single field IS EMPTY / literal assignment</li>
 *   <li>Medium — binary comparison with AND</li>
 *   <li>Complex — nested AND/OR with CASE WHEN expressions</li>
 * </ul>
 */
public final class RuleFactory {

    private RuleFactory() {}

    // ---- Rule generation ----

    /**
     * Generate 200 SET rules with complex conditions and expressions.
     * <p>
     * Mix of complexity levels:
     * <ul>
     *   <li>Roughly 60 simple, 80 medium, 60 complex SET rules</li>
     * </ul>
     */
    public static List<RuleNode> generateSetRules(int count) {
        List<RuleNode> rules = new ArrayList<>(count);
        Random rng = new Random(42); // deterministic seed

        for (int i = 0; i < count; i++) {
            String field = "field" + i;
            int complexity = i % 3; // 0=simple, 1=medium, 2=complex

            ExpressionNode condition;
            ExpressionNode expression;

            switch (complexity) {
                case 0 -> {
                    // Simple: field IS EMPTY → assign literal
                    condition = new UnaryOpNode("IS_EMPTY", new PathNode(field));
                    expression = new LiteralNode("DEFAULT_" + i, LiteralNode.LiteralType.STRING);
                }
                case 1 -> {
                    // Medium: field != value AND otherField > threshold → PARAM expression
                    condition = new BinaryOpNode(
                            new BinaryOpNode(new PathNode(field), "=", new LiteralNode(null, LiteralNode.LiteralType.NULL)),
                            "AND",
                            new BinaryOpNode(new PathNode("priority"), ">=", new LiteralNode(1, LiteralNode.LiteralType.NUMBER))
                    );
                    expression = new FunctionCallNode("PARAM", List.of(
                            new LiteralNode("param_" + field, LiteralNode.LiteralType.STRING)
                    ));
                }
                default -> {
                    // Complex: nested AND/OR with CASE WHEN
                    condition = new BinaryOpNode(
                            new BinaryOpNode(
                                    new UnaryOpNode("IS_NOT_EMPTY", new PathNode("category")),
                                    "AND",
                                    new BinaryOpNode(
                                            new BinaryOpNode(new PathNode("level"), ">=", new LiteralNode(i % 5, LiteralNode.LiteralType.NUMBER)),
                                            "OR",
                                            new UnaryOpNode("IS_EMPTY", new PathNode("override"))
                                    )
                            ),
                            "AND",
                            new UnaryOpNode("IS_EMPTY", new PathNode(field))
                    );
                    // CASE WHEN priority >= 3 THEN "HIGH" WHEN priority >= 1 THEN "MID" ELSE "LOW" END
                    expression = new CaseNode(
                            List.of(
                                    new CaseNode.CaseWhenClause(
                                            new BinaryOpNode(new PathNode("priority"), ">=", new LiteralNode(3, LiteralNode.LiteralType.NUMBER)),
                                            new LiteralNode("HIGH_" + i, LiteralNode.LiteralType.STRING)
                                    ),
                                    new CaseNode.CaseWhenClause(
                                            new BinaryOpNode(new PathNode("priority"), ">=", new LiteralNode(1, LiteralNode.LiteralType.NUMBER)),
                                            new LiteralNode("MID_" + i, LiteralNode.LiteralType.STRING)
                                    )
                            ),
                            Optional.of(new LiteralNode("LOW_" + i, LiteralNode.LiteralType.STRING))
                    );
                }
            }

            rules.add(new RuleNode(
                    "SET_" + i,
                    "SetRule_" + i,
                    RuleNode.RuleType.SET,
                    null,  // no scope for flat rules
                    condition,
                    new PathNode(field),
                    expression,
                    null,
                    i + 1,
                    true
            ));
        }

        return rules;
    }

    /**
     * Generate 200 ASSERT rules with complex conditions.
     * <p>
     * Mix of complexity levels, matching the SET rule distribution.
     */
    public static List<RuleNode> generateAssertRules(int count) {
        List<RuleNode> rules = new ArrayList<>(count);
        Random rng = new Random(42);

        for (int i = 0; i < count; i++) {
            String field = "field" + i;
            int complexity = i % 3;

            ExpressionNode condition;

            switch (complexity) {
                case 0 -> {
                    // Simple: field IS NOT EMPTY
                    condition = new UnaryOpNode("IS_NOT_EMPTY", new PathNode(field));
                }
                case 1 -> {
                    // Medium: field != null AND field != ""
                    condition = new BinaryOpNode(
                            new UnaryOpNode("IS_NOT_EMPTY", new PathNode(field)),
                            "AND",
                            new BinaryOpNode(
                                    new PathNode(field),
                                    "!=",
                                    new LiteralNode("", LiteralNode.LiteralType.STRING)
                            )
                    );
                }
                default -> {
                    // Complex: nested AND/OR with range checks
                    condition = new BinaryOpNode(
                            new BinaryOpNode(
                                    new UnaryOpNode("IS_NOT_EMPTY", new PathNode(field)),
                                    "AND",
                                    new BinaryOpNode(
                                            new PathNode(field),
                                            "!=",
                                            new LiteralNode("", LiteralNode.LiteralType.STRING)
                                    )
                            ),
                            "AND",
                            new BinaryOpNode(
                                    new BinaryOpNode(
                                            new PathNode("level"),
                                            ">=",
                                            new LiteralNode(1, LiteralNode.LiteralType.NUMBER)
                                    ),
                                    "OR",
                                    new BinaryOpNode(
                                            new PathNode("category"),
                                            "=",
                                            new LiteralNode("EXEMPT", LiteralNode.LiteralType.STRING)
                                    )
                            )
                    );
                }
            }

            rules.add(new RuleNode(
                    "ASSERT_" + i,
                    "AssertRule_" + i,
                    RuleNode.RuleType.ASSERT,
                    null,
                    condition,
                    new PathNode(field),
                    null,
                    "Validation failed for " + field,
                    i + 1,
                    true
            ));
        }

        return rules;
    }

    /**
     * Generate FOR EACH scoped rules for array element processing.
     * Creates SET + ASSERT rules that iterate over an array field "items".
     */
    public static List<RuleNode> generateForEachRules(int setCount, int assertCount) {
        List<RuleNode> rules = new ArrayList<>(setCount + assertCount);
        ScopeNode scope = new ScopeNode("items", true);

        for (int i = 0; i < setCount; i++) {
            String field = "itemField" + i;
            rules.add(new RuleNode(
                    "FE_SET_" + i,
                    "ForEachSet_" + i,
                    RuleNode.RuleType.SET,
                    scope,
                    new UnaryOpNode("IS_EMPTY", new PathNode(field)),
                    new PathNode(field),
                    new LiteralNode("FE_DEFAULT_" + i, LiteralNode.LiteralType.STRING),
                    null,
                    i + 1,
                    true
            ));
        }

        for (int i = 0; i < assertCount; i++) {
            String field = "itemField" + i;
            rules.add(new RuleNode(
                    "FE_ASSERT_" + i,
                    "ForEachAssert_" + i,
                    RuleNode.RuleType.ASSERT,
                    scope,
                    new UnaryOpNode("IS_NOT_EMPTY", new PathNode(field)),
                    new PathNode(field),
                    null,
                    "ForEach item missing " + field,
                    setCount + i + 1,
                    true
            ));
        }

        return rules;
    }

    // ---- Data generation ----

    /**
     * Generate a flat data map with N top-level fields.
     * Half the fields are null (triggering SET defaults), half have values (triggering ASSERT checks).
     */
    public static Map<String, Object> generateFlatData(int fieldCount) {
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("priority", 3);
        data.put("level", 2);
        data.put("category", "STANDARD");
        data.put("override", null);

        for (int i = 0; i < fieldCount; i++) {
            if (i % 2 == 0) {
                data.put("field" + i, null);  // null → SET rules will apply
            } else {
                data.put("field" + i, "value_" + i);  // has value → ASSERT will pass
            }
        }
        return data;
    }

    /**
     * Generate a data map with nested structure and array items for FOR EACH testing.
     */
    public static Map<String, Object> generateNestedData(int fieldCount, int arraySize) {
        Map<String, Object> data = generateFlatData(fieldCount);

        List<Map<String, Object>> items = new ArrayList<>(arraySize);
        for (int j = 0; j < arraySize; j++) {
            Map<String, Object> item = new LinkedHashMap<>();
            for (int i = 0; i < fieldCount; i++) {
                item.put("itemField" + i, j % 2 == 0 ? null : "item_value_" + i);
            }
            items.add(item);
        }
        data.put("items", items);
        return data;
    }

    /**
     * Generate params map with values for PARAM() function calls.
     */
    public static Map<String, Object> generateParams(int fieldCount) {
        Map<String, Object> params = new HashMap<>();
        for (int i = 0; i < fieldCount; i++) {
            params.put("param_field" + i, "PARAM_VALUE_" + i);
        }
        return params;
    }
}
