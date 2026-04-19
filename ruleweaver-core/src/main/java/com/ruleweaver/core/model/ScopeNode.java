package com.ruleweaver.core.model;

/**
 * Represents the scope for a rule, defining a context path and
 * whether the rule should be applied for each element in a collection.
 */
public record ScopeNode(String path, boolean forEach) {
}
