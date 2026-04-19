package com.ruleweaver.core.model;

import java.util.List;
import java.util.Optional;

/**
 * Represents a CASE WHEN ... THEN ... ELSE ... END expression.
 */
public record CaseNode(List<CaseWhenClause> whens, Optional<ExpressionNode> elseValue) implements ExpressionNode {

    /**
     * Represents a single WHEN clause with a condition and a result value.
     */
    public record CaseWhenClause(ExpressionNode condition, ExpressionNode value) {
    }
}
