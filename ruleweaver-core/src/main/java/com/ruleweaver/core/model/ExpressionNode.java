package com.ruleweaver.core.model;

/**
 * Sealed interface representing an expression in the rule AST.
 * Permits all concrete expression node types.
 */
public sealed interface ExpressionNode
        permits LiteralNode, PathNode, BinaryOpNode, UnaryOpNode, FunctionCallNode, CaseNode {
}
