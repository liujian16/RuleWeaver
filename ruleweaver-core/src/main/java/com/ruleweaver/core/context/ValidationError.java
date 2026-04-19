package com.ruleweaver.core.context;

/**
 * Represents a validation error produced by a rule evaluation.
 *
 * @param ruleCode the rule identifier that produced this error
 * @param field    the field path this error relates to
 * @param message  human-readable error message
 * @param severity error severity level
 */
public record ValidationError(
        String ruleCode,
        String field,
        String message,
        Severity severity
) {

    /**
     * Convenience constructor defaulting to ERROR severity.
     */
    public ValidationError(String ruleCode, String field, String message) {
        this(ruleCode, field, message, Severity.ERROR);
    }

    /**
     * Severity levels for validation errors.
     */
    public enum Severity {
        ERROR,
        WARN
    }
}
