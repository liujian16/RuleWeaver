package com.ruleweaver.core.context;

import java.util.List;
import java.util.Map;

/**
 * Immutable result of rule evaluation, containing the (possibly modified) data
 * and any accumulated validation errors.
 *
 * @param data   the business data after rule processing
 * @param errors validation errors collected during evaluation
 */
public record RuleResult(
        Map<String, Object> data,
        List<ValidationError> errors
) {

    /**
     * @return true if there are any errors (WARN or ERROR severity)
     */
    public boolean hasErrors() {
        return !errors.isEmpty();
    }

    /**
     * @return true if there is at least one ERROR-severity error
     */
    public boolean hasBlockingErrors() {
        return errors.stream().anyMatch(e -> e.severity() == ValidationError.Severity.ERROR);
    }
}
