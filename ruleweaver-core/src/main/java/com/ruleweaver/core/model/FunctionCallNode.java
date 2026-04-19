package com.ruleweaver.core.model;

import java.util.List;

/**
 * Represents a built-in function call in the expression AST.
 */
public record FunctionCallNode(String name, List<ExpressionNode> arguments) implements ExpressionNode {
}
