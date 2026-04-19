package com.ruleweaver.core.model;

/**
 * Represents a binary operation in the expression AST.
 * Supported operators: =, !=, >, <, >=, <=, AND, OR.
 */
public record BinaryOpNode(ExpressionNode left, String operator, ExpressionNode right) implements ExpressionNode {
}
