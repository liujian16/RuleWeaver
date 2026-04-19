package com.ruleweaver.core.model;

/**
 * Represents a typed literal value in the expression AST.
 * Supported types: STRING, NUMBER, BOOLEAN, NULL.
 */
public record LiteralNode(Object value, LiteralType type) implements ExpressionNode {

    /**
     * Enum of supported literal types.
     */
    public enum LiteralType {
        STRING, NUMBER, BOOLEAN, NULL
    }
}
