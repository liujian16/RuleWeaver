package com.ruleweaver.core.context;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class ValidationErrorTest {

    @Nested
    @DisplayName("Construction")
    class Construction {

        @Test
        @DisplayName("should create error with all fields")
        void shouldCreateWithAllFields() {
            ValidationError error = new ValidationError(
                    "RULE_001", "material.status", "Status is invalid", ValidationError.Severity.ERROR
            );

            assertEquals("RULE_001", error.ruleCode());
            assertEquals("material.status", error.field());
            assertEquals("Status is invalid", error.message());
            assertEquals(ValidationError.Severity.ERROR, error.severity());
        }

        @Test
        @DisplayName("should default severity to ERROR when using convenience constructor")
        void shouldDefaultSeverityToError() {
            ValidationError error = new ValidationError("RULE_002", "field", "message");

            assertEquals(ValidationError.Severity.ERROR, error.severity());
        }

        @Test
        @DisplayName("should create warning severity error")
        void shouldCreateWarning() {
            ValidationError error = new ValidationError(
                    "RULE_003", "field", "warning message", ValidationError.Severity.WARN
            );

            assertEquals(ValidationError.Severity.WARN, error.severity());
        }
    }

    @Nested
    @DisplayName("Severity enum")
    class SeverityEnum {

        @Test
        @DisplayName("should have ERROR and WARN values")
        void shouldHaveErrorAndWarn() {
            ValidationError.Severity[] values = ValidationError.Severity.values();
            assertEquals(2, values.length);
            assertNotNull(ValidationError.Severity.ERROR);
            assertNotNull(ValidationError.Severity.WARN);
        }
    }

    @Nested
    @DisplayName("Equality")
    class Equality {

        @Test
        @DisplayName("equal errors should be equal")
        void shouldBeEqual() {
            ValidationError e1 = new ValidationError("RULE_001", "f", "msg", ValidationError.Severity.ERROR);
            ValidationError e2 = new ValidationError("RULE_001", "f", "msg", ValidationError.Severity.ERROR);

            assertEquals(e1, e2);
            assertEquals(e1.hashCode(), e2.hashCode());
        }

        @Test
        @DisplayName("errors with different severity should not be equal")
        void shouldNotBeEqualWithDifferentSeverity() {
            ValidationError e1 = new ValidationError("RULE_001", "f", "msg", ValidationError.Severity.ERROR);
            ValidationError e2 = new ValidationError("RULE_001", "f", "msg", ValidationError.Severity.WARN);

            assertNotEquals(e1, e2);
        }
    }
}
