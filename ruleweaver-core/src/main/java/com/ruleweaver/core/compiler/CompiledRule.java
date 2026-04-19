package com.ruleweaver.core.compiler;

import com.ruleweaver.core.model.RuleNode;

import java.util.function.Function;
import java.util.function.Predicate;

import com.ruleweaver.core.context.RuleContext;

/**
 * Represents a compiled rule that can be efficiently executed against a {@link RuleContext}.
 * <p>
 * Contains pre-compiled lambdas for condition evaluation and expression computation,
 * eliminating the need to interpret the AST at runtime.
 */
public class CompiledRule {

    private final String code;
    private final RuleNode.RuleType type;
    private final CompiledScope scope;
    private final Predicate<RuleContext> condition;
    private final com.ruleweaver.core.path.CompiledPath target;
    private final Function<RuleContext, Object> expression;
    private final String errorMessage;
    private final int priority;
    private final boolean enabled;

    public CompiledRule(String code,
                        RuleNode.RuleType type,
                        CompiledScope scope,
                        Predicate<RuleContext> condition,
                        com.ruleweaver.core.path.CompiledPath target,
                        Function<RuleContext, Object> expression,
                        String errorMessage,
                        int priority,
                        boolean enabled) {
        this.code = code;
        this.type = type;
        this.scope = scope;
        this.condition = condition;
        this.target = target;
        this.expression = expression;
        this.errorMessage = errorMessage;
        this.priority = priority;
        this.enabled = enabled;
    }

    public String code() { return code; }
    public RuleNode.RuleType type() { return type; }
    public CompiledScope scope() { return scope; }
    public Predicate<RuleContext> condition() { return condition; }
    public com.ruleweaver.core.path.CompiledPath target() { return target; }
    public Function<RuleContext, Object> expression() { return expression; }
    public String errorMessage() { return errorMessage; }
    public int priority() { return priority; }
    public boolean enabled() { return enabled; }
}
