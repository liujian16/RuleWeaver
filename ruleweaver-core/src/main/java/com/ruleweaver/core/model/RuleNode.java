package com.ruleweaver.core.model;

/**
 * Represents a single rule definition (from one CSV row).
 */
public record RuleNode(
        String code,
        String name,
        RuleType type,
        ScopeNode scope,
        ExpressionNode condition,
        PathNode target,
        ExpressionNode expression,
        String errorMessage,
        int priority,
        boolean enabled
) {

    /**
     * Enum of rule types.
     */
    public enum RuleType {
        SET, ASSERT
    }
}
