package com.ruleweaver.core.model;

/**
 * Represents a dot-separated field path, e.g. "material.type" or "quantity".
 */
public record PathNode(String path) implements ExpressionNode {
}
