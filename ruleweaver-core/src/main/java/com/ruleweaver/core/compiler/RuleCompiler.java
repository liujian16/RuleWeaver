package com.ruleweaver.core.compiler;

import com.ruleweaver.core.context.RuleContext;
import com.ruleweaver.core.function.FunctionRegistry;
import com.ruleweaver.core.model.*;
import com.ruleweaver.core.path.CompiledPath;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.function.Predicate;

/**
 * Compiles a list of {@link RuleNode} definitions into a list of {@link CompiledRule}
 * instances that can be efficiently executed.
 * <p>
 * Each {@code ExpressionNode} in the AST is transformed into either:
 * <ul>
 *   <li>A {@link Predicate} for conditions (returns true/false)</li>
 *   <li>A {@link Function} for expressions (returns a computed value)</li>
 * </ul>
 */
public class RuleCompiler {

    private final FunctionRegistry functionRegistry;

    public RuleCompiler(FunctionRegistry functionRegistry) {
        this.functionRegistry = functionRegistry;
    }

    /**
     * Compile a list of rule definitions into executable compiled rules.
     *
     * @param rules the rule definitions to compile
     * @return the list of compiled rules, in the same order
     */
    public List<CompiledRule> compile(List<RuleNode> rules) {
        List<CompiledRule> compiled = new ArrayList<>(rules.size());

        for (RuleNode rule : rules) {
            compiled.add(compileRule(rule));
        }

        return compiled;
    }

    private CompiledRule compileRule(RuleNode rule) {
        CompiledScope scope = rule.scope() != null
                ? new CompiledScope(CompiledPath.compile(rule.scope().path()), rule.scope().forEach())
                : null;

        Predicate<RuleContext> condition = rule.condition() != null
                ? compileCondition(rule.condition())
                : null;

        CompiledPath target = rule.target() != null
                ? CompiledPath.compile(rule.target().path())
                : null;

        Function<RuleContext, Object> expression = rule.expression() != null
                ? compileExpression(rule.expression())
                : null;

        return new CompiledRule(
                rule.code(),
                rule.type(),
                scope,
                condition,
                target,
                expression,
                rule.errorMessage(),
                rule.priority(),
                rule.enabled()
        );
    }

    // ---------------------------------------------------------------
    // Condition compilation (returns Predicate<RuleContext>)
    // ---------------------------------------------------------------

    /**
     * Compile an expression node into a predicate for condition evaluation.
     */
    private Predicate<RuleContext> compileCondition(ExpressionNode node) {
        if (node instanceof BinaryOpNode binary) {
            return compileBinaryCondition(binary);
        }
        if (node instanceof UnaryOpNode unary) {
            return compileUnaryCondition(unary);
        }
        if (node instanceof LiteralNode literal) {
            return compileLiteralCondition(literal);
        }
        if (node instanceof PathNode path) {
            return compilePathCondition(path);
        }
        if (node instanceof FunctionCallNode func) {
            return compileFunctionCondition(func);
        }

        throw new UnsupportedOperationException(
                "Cannot compile node type as condition: " + node.getClass().getSimpleName());
    }

    private Predicate<RuleContext> compileBinaryCondition(BinaryOpNode node) {
        String op = node.operator();

        if ("AND".equals(op)) {
            Predicate<RuleContext> left = compileCondition(node.left());
            Predicate<RuleContext> right = compileCondition(node.right());
            return ctx -> left.test(ctx) && right.test(ctx);
        }

        if ("OR".equals(op)) {
            Predicate<RuleContext> left = compileCondition(node.right());
            Predicate<RuleContext> right = compileCondition(node.left());
            return ctx -> {
                Predicate<RuleContext> l = compileCondition(node.left());
                Predicate<RuleContext> r = compileCondition(node.right());
                return l.test(ctx) || r.test(ctx);
            };
        }

        // Comparison operators: =, !=, >, <, >=, <=
        Function<RuleContext, Object> leftExpr = compileExpression(node.left());
        Function<RuleContext, Object> rightExpr = compileExpression(node.right());

        return switch (op) {
            case "=" -> ctx -> {
                Object left = leftExpr.apply(ctx);
                Object right = rightExpr.apply(ctx);
                return compareEquals(left, right);
            };
            case "!=" -> ctx -> {
                Object left = leftExpr.apply(ctx);
                Object right = rightExpr.apply(ctx);
                return !compareEquals(left, right);
            };
            case ">" -> ctx -> {
                Object left = leftExpr.apply(ctx);
                Object right = rightExpr.apply(ctx);
                return compareOrder(left, right) > 0;
            };
            case "<" -> ctx -> {
                Object left = leftExpr.apply(ctx);
                Object right = rightExpr.apply(ctx);
                return compareOrder(left, right) < 0;
            };
            case ">=" -> ctx -> {
                Object left = leftExpr.apply(ctx);
                Object right = rightExpr.apply(ctx);
                return compareOrder(left, right) >= 0;
            };
            case "<=" -> ctx -> {
                Object left = leftExpr.apply(ctx);
                Object right = rightExpr.apply(ctx);
                return compareOrder(left, right) <= 0;
            };
            default -> throw new UnsupportedOperationException("Unsupported operator: " + op);
        };
    }

    private Predicate<RuleContext> compileUnaryCondition(UnaryOpNode node) {
        return switch (node.operator()) {
            case "NOT" -> {
                Predicate<RuleContext> operand = compileCondition(node.operand());
                yield ctx -> !operand.test(ctx);
            }
            case "IS_EMPTY" -> {
                Function<RuleContext, Object> expr = compileExpression(node.operand());
                yield ctx -> expr.apply(ctx) == null;
            }
            case "IS_NOT_EMPTY" -> {
                Function<RuleContext, Object> expr = compileExpression(node.operand());
                yield ctx -> expr.apply(ctx) != null;
            }
            default -> throw new UnsupportedOperationException("Unsupported unary operator: " + node.operator());
        };
    }

    private Predicate<RuleContext> compileLiteralCondition(LiteralNode node) {
        // A literal as condition: truthy check
        Object value = resolveLiteralValue(node);
        if (value instanceof Boolean b) {
            return ctx -> b;
        }
        return ctx -> value != null;
    }

    private Predicate<RuleContext> compilePathCondition(PathNode node) {
        // A path as condition: truthy check on the resolved value
        CompiledPath compiledPath = CompiledPath.compile(node.path());
        return ctx -> {
            Object value = compiledPath.resolve(ctx.data());
            if (value instanceof Boolean b) return b;
            return value != null;
        };
    }

    private Predicate<RuleContext> compileFunctionCondition(FunctionCallNode node) {
        Function<RuleContext, Object> funcExpr = compileExpression(node);
        return ctx -> {
            Object result = funcExpr.apply(ctx);
            if (result instanceof Boolean b) return b;
            return result != null;
        };
    }

    // ---------------------------------------------------------------
    // Expression compilation (returns Function<RuleContext, Object>)
    // ---------------------------------------------------------------

    /**
     * Compile an expression node into a function that computes a value.
     */
    private Function<RuleContext, Object> compileExpression(ExpressionNode node) {
        if (node instanceof LiteralNode literal) {
            Object value = resolveLiteralValue(literal);
            return ctx -> value;
        }

        if (node instanceof PathNode path) {
            CompiledPath compiledPath = CompiledPath.compile(path.path());
            return ctx -> compiledPath.resolve(ctx.data());
        }

        if (node instanceof BinaryOpNode binary) {
            return compileBinaryExpression(binary);
        }

        if (node instanceof UnaryOpNode unary) {
            return compileUnaryExpression(unary);
        }

        if (node instanceof FunctionCallNode func) {
            return compileFunctionExpression(func);
        }

        if (node instanceof CaseNode caseNode) {
            return compileCaseExpression(caseNode);
        }

        throw new UnsupportedOperationException(
                "Cannot compile node type as expression: " + node.getClass().getSimpleName());
    }

    private Function<RuleContext, Object> compileBinaryExpression(BinaryOpNode node) {
        // For expressions (not conditions), AND/OR produce boolean results
        String op = node.operator();
        if ("AND".equals(op) || "OR".equals(op)) {
            Predicate<RuleContext> condPred = compileBinaryCondition(node);
            return ctx -> condPred.test(ctx);
        }

        // Comparison operators in expression context produce boolean
        if ("=".equals(op) || "!=".equals(op) || ">".equals(op) || "<".equals(op)
                || ">=".equals(op) || "<=".equals(op)) {
            Predicate<RuleContext> condPred = compileBinaryCondition(node);
            return ctx -> condPred.test(ctx);
        }

        throw new UnsupportedOperationException("Unsupported binary operator in expression: " + op);
    }

    private Function<RuleContext, Object> compileUnaryExpression(UnaryOpNode node) {
        return switch (node.operator()) {
            case "NOT" -> {
                Predicate<RuleContext> cond = compileCondition(node.operand());
                yield ctx -> !cond.test(ctx);
            }
            case "IS_EMPTY" -> {
                Function<RuleContext, Object> expr = compileExpression(node.operand());
                yield ctx -> expr.apply(ctx) == null;
            }
            case "IS_NOT_EMPTY" -> {
                Function<RuleContext, Object> expr = compileExpression(node.operand());
                yield ctx -> expr.apply(ctx) != null;
            }
            default -> throw new UnsupportedOperationException("Unsupported unary operator: " + node.operator());
        };
    }

    private Function<RuleContext, Object> compileFunctionExpression(FunctionCallNode node) {
        String funcName = node.name();
        // Resolve function reference at compile time
        com.ruleweaver.core.function.RuleFunction func = functionRegistry.get(funcName)
                .orElseThrow(() -> new IllegalArgumentException("Unknown function: " + funcName));

        // Pre-compile argument expressions
        List<Function<RuleContext, Object>> argExpressions = new ArrayList<>(node.arguments().size());
        for (ExpressionNode arg : node.arguments()) {
            argExpressions.add(compileExpression(arg));
        }

        return ctx -> {
            List<Object> args = new ArrayList<>(argExpressions.size());
            for (Function<RuleContext, Object> argExpr : argExpressions) {
                args.add(argExpr.apply(ctx));
            }
            return func.apply(args, ctx);
        };
    }

    private Function<RuleContext, Object> compileCaseExpression(CaseNode node) {
        // Pre-compile when clauses
        List<Predicate<RuleContext>> whenConditions = new ArrayList<>(node.whens().size());
        List<Function<RuleContext, Object>> whenValues = new ArrayList<>(node.whens().size());

        for (CaseNode.CaseWhenClause when : node.whens()) {
            whenConditions.add(compileCondition(when.condition()));
            whenValues.add(compileExpression(when.value()));
        }

        // Compile else value
        Function<RuleContext, Object> elseExpr = node.elseValue()
                .map(this::compileExpression)
                .orElse(ctx -> null);

        return ctx -> {
            for (int i = 0; i < whenConditions.size(); i++) {
                if (whenConditions.get(i).test(ctx)) {
                    return whenValues.get(i).apply(ctx);
                }
            }
            return elseExpr.apply(ctx);
        };
    }

    // ---------------------------------------------------------------
    // Comparison helpers
    // ---------------------------------------------------------------

    private boolean compareEquals(Object left, Object right) {
        if (left == null && right == null) return true;
        if (left == null || right == null) return false;
        return left.equals(right);
    }

    /**
     * Compare two values for ordering. Handles number coercion between
     * Integer, Long, Double, etc.
     *
     * @return negative if left < right, 0 if equal, positive if left > right
     */
    @SuppressWarnings("unchecked")
    private int compareOrder(Object left, Object right) {
        if (left == null || right == null) {
            throw new IllegalArgumentException("Cannot compare null values");
        }

        // Number coercion: convert both to double for comparison
        if (left instanceof Number ln && right instanceof Number rn) {
            return Double.compare(ln.doubleValue(), rn.doubleValue());
        }

        // Comparable comparison
        if (left instanceof Comparable && right.getClass().isInstance(left)) {
            return ((Comparable<Object>) left).compareTo(right);
        }

        // Same type, use string comparison as fallback
        return left.toString().compareTo(right.toString());
    }

    // ---------------------------------------------------------------
    // Literal helpers
    // ---------------------------------------------------------------

    private Object resolveLiteralValue(LiteralNode node) {
        if (node.type() == LiteralNode.LiteralType.NULL) {
            return null;
        }
        return node.value();
    }
}
