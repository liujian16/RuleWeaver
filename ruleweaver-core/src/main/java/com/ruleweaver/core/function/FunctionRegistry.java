package com.ruleweaver.core.function;

import java.time.LocalDateTime;
import java.util.*;

/**
 * Registry for named {@link RuleFunction} instances.
 * <p>
 * Functions are stored with case-insensitive keys so that lookups for
 * {@code "PARAM"}, {@code "param"}, and {@code "Param"} all resolve to the
 * same function.
 * <p>
 * A set of built-in default functions ({@code PARAM}, {@code NOW}, {@code UUID})
 * is registered on construction.
 */
public class FunctionRegistry {

    private final Map<String, RuleFunction> functions;

    public FunctionRegistry() {
        this.functions = new HashMap<>();
        registerDefaults();
    }

    /**
     * Register a function under the given name. The name is stored in
     * upper-case for case-insensitive lookup.
     *
     * @param name     the function name
     * @param function the function implementation
     */
    public void register(String name, RuleFunction function) {
        functions.put(name.toUpperCase(Locale.ROOT), function);
    }

    /**
     * Look up a function by name (case-insensitive).
     *
     * @param name the function name
     * @return an {@link Optional} containing the function, or empty if not found
     */
    public Optional<RuleFunction> get(String name) {
        return Optional.ofNullable(functions.get(name.toUpperCase(Locale.ROOT)));
    }

    /**
     * Check whether a function with the given name is registered.
     *
     * @param name the function name (case-insensitive)
     * @return {@code true} if a function is registered under that name
     */
    public boolean hasFunction(String name) {
        return functions.containsKey(name.toUpperCase(Locale.ROOT));
    }

    // ---------------------------------------------------------------
    // Built-in defaults
    // ---------------------------------------------------------------

    private void registerDefaults() {
        register("PARAM", (args, ctx) -> {
            if (args.isEmpty()) {
                throw new IllegalArgumentException("PARAM requires at least one argument (the parameter name)");
            }
            String paramName = String.valueOf(args.get(0));
            Object value = ctx.getParam(paramName);
            if (value == null) {
                throw new IllegalArgumentException("Parameter not found: " + paramName);
            }
            return value;
        });

        register("NOW", (args, ctx) -> LocalDateTime.now());

        register("UUID", (args, ctx) -> UUID.randomUUID().toString());
    }
}
