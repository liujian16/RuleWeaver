package com.ruleweaver.core.model;

/**
 * Represents a unary operation in the expression AST.
 * Supported operators: NOT, IS_EMPTY, IS_NOT_EMPTY.
 */
public record UnaryOpNode(String operator, ExpressionNode operand) implements ExpressionNode {
}
