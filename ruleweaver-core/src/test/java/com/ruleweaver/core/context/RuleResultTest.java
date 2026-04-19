package com.ruleweaver.core.context;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.util.Collections;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class RuleResultTest {

    @Nested
    @DisplayName("hasErrors")
    class HasErrors {

        @Test
        @DisplayName("should return false when no errors")
        void shouldReturnFalseWhenNoErrors() {
            RuleResult result = new RuleResult(Map.of("key", "value"), Collections.emptyList());

            assertFalse(result.hasErrors());
        }

        @Test
        @DisplayName("should return true when errors exist")
        void shouldReturnTrueWhenErrorsExist() {
            List<ValidationError> errors = List.of(
                    new ValidationError("RULE_001", "field", "error")
            );
            RuleResult result = new RuleResult(Map.of(), errors);

            assertTrue(result.hasErrors());
        }
    }

    @Nested
    @DisplayName("hasBlockingErrors")
    class HasBlockingErrors {

        @Test
        @DisplayName("should return false when no errors")
        void shouldReturnFalseWhenNoErrors() {
            RuleResult result = new RuleResult(Map.of(), Collections.emptyList());

            assertFalse(result.hasBlockingErrors());
        }

        @Test
        @DisplayName("should return true when ERROR severity error exists")
        void shouldReturnTrueForErrorSeverity() {
            List<ValidationError> errors = List.of(
                    new ValidationError("RULE_001", "field", "error", ValidationError.Severity.ERROR)
            );
            RuleResult result = new RuleResult(Map.of(), errors);

            assertTrue(result.hasBlockingErrors());
        }

        @Test
        @DisplayName("should return false when only WARN severity errors exist")
        void shouldReturnFalseForWarnOnly() {
            List<ValidationError> errors = List.of(
                    new ValidationError("RULE_001", "field", "warn", ValidationError.Severity.WARN)
            );
            RuleResult result = new RuleResult(Map.of(), errors);

            assertFalse(result.hasBlockingErrors());
        }

        @Test
        @DisplayName("should return true when mix of WARN and ERROR exists")
        void shouldReturnTrueForMixedSeverity() {
            List<ValidationError> errors = List.of(
                    new ValidationError("RULE_001", "f1", "warn", ValidationError.Severity.WARN),
                    new ValidationError("RULE_002", "f2", "error", ValidationError.Severity.ERROR)
            );
            RuleResult result = new RuleResult(Map.of(), errors);

            assertTrue(result.hasBlockingErrors());
        }
    }

    @Nested
    @DisplayName("data access")
    class DataAccess {

        @Test
        @DisplayName("should expose data map")
        void shouldExposeData() {
            Map<String, Object> data = Map.of("status", "ACTIVE");
            RuleResult result = new RuleResult(data, Collections.emptyList());

            assertEquals(data, result.data());
        }

        @Test
        @DisplayName("should expose errors list")
        void shouldExposeErrors() {
            List<ValidationError> errors = List.of(
                    new ValidationError("RULE_001", "f", "msg")
            );
            RuleResult result = new RuleResult(Map.of(), errors);

            assertEquals(errors, result.errors());
        }
    }
}
