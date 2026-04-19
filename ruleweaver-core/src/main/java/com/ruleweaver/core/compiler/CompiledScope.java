package com.ruleweaver.core.compiler;

import com.ruleweaver.core.path.CompiledPath;

/**
 * Represents a compiled scope for a rule, defining a context path and
 * whether the rule should be applied for each element in a collection.
 *
 * @param path    the compiled scope path
 * @param forEach whether this scope iterates over a collection
 */
public record CompiledScope(CompiledPath path, boolean forEach) {
}
