package com.ruleweaver.core.function;

import java.util.List;
import com.ruleweaver.core.context.RuleContext;

/**
 * A functional interface that represents a callable function within the rule engine.
 * Functions receive a list of arguments and the current rule context, and return
 * a computed result.
 */
@FunctionalInterface
public interface RuleFunction {
    /**
     * Apply this function with the given arguments and context.
     *
     * @param args    the function arguments
     * @param context the current rule execution context
     * @return the result of the function evaluation
     */
    Object apply(List<Object> args, RuleContext context);
}
