package com.ruleweaver.core.function;

import com.ruleweaver.core.context.RuleContext;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

class FunctionRegistryTest {

    // ---------------------------------------------------------------
    // Registration and retrieval
    // ---------------------------------------------------------------
    @Nested
    @DisplayName("Registration and retrieval")
    class Registration {

        @Test
        @DisplayName("should register and retrieve a function")
        void shouldRegisterAndRetrieve() {
            FunctionRegistry registry = new FunctionRegistry();
            RuleFunction fn = (args, ctx) -> "hello";
            registry.register("GREET", fn);

            Optional<RuleFunction> result = registry.get("GREET");
            assertTrue(result.isPresent());
            assertSame(fn, result.get());
        }

        @Test
        @DisplayName("should return empty optional for unknown function")
        void shouldReturnEmptyForUnknown() {
            FunctionRegistry registry = new FunctionRegistry();
            Optional<RuleFunction> result = registry.get("UNKNOWN");
            assertTrue(result.isEmpty());
        }

        @Test
        @DisplayName("should perform case-insensitive lookup")
        void shouldLookupCaseInsensitive() {
            FunctionRegistry registry = new FunctionRegistry();
            RuleFunction fn = (args, ctx) -> "value";
            registry.register("MyFunc", fn);

            assertTrue(registry.get("MYFUNC").isPresent());
            assertTrue(registry.get("myfunc").isPresent());
            assertTrue(registry.get("MyFunc").isPresent());
        }
    }

    // ---------------------------------------------------------------
    // hasFunction
    // ---------------------------------------------------------------
    @Nested
    @DisplayName("hasFunction")
    class HasFunction {

        @Test
        @DisplayName("should return true for registered function")
        void shouldReturnTrueForRegistered() {
            FunctionRegistry registry = new FunctionRegistry();
            registry.register("TEST", (args, ctx) -> null);

            assertTrue(registry.hasFunction("TEST"));
        }

        @Test
        @DisplayName("should return false for unregistered function")
        void shouldReturnFalseForUnregistered() {
            FunctionRegistry registry = new FunctionRegistry();

            assertFalse(registry.hasFunction("NOPE"));
        }

        @Test
        @DisplayName("should be case-insensitive")
        void shouldBeCaseInsensitive() {
            FunctionRegistry registry = new FunctionRegistry();
            registry.register("TestFunc", (args, ctx) -> null);

            assertTrue(registry.hasFunction("testfunc"));
            assertTrue(registry.hasFunction("TESTFUNC"));
        }
    }

    // ---------------------------------------------------------------
    // Built-in: PARAM
    // ---------------------------------------------------------------
    @Nested
    @DisplayName("Built-in PARAM function")
    class ParamFunction {

        @Test
        @DisplayName("should return param from context")
        void shouldReturnParamFromContext() {
            FunctionRegistry registry = new FunctionRegistry();
            RuleContext ctx = RuleContext.of(Map.of())
                    .withParam("orgId", "ORG-001");

            Optional<RuleFunction> paramFn = registry.get("PARAM");
            assertTrue(paramFn.isPresent());

            Object result = paramFn.get().apply(List.of("orgId"), ctx);
            assertEquals("ORG-001", result);
        }

        @Test
        @DisplayName("should throw when args is empty")
        void shouldThrowWhenArgsEmpty() {
            FunctionRegistry registry = new FunctionRegistry();
            RuleContext ctx = RuleContext.of(Map.of());

            RuleFunction paramFn = registry.get("PARAM").orElseThrow();

            assertThrows(IllegalArgumentException.class,
                    () -> paramFn.apply(Collections.emptyList(), ctx));
        }

        @Test
        @DisplayName("should throw when param not found in context")
        void shouldThrowWhenParamNotFound() {
            FunctionRegistry registry = new FunctionRegistry();
            RuleContext ctx = RuleContext.of(Map.of());

            RuleFunction paramFn = registry.get("PARAM").orElseThrow();

            IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
                    () -> paramFn.apply(List.of("missingParam"), ctx));
            assertTrue(ex.getMessage().contains("missingParam"));
        }
    }

    // ---------------------------------------------------------------
    // Built-in: NOW
    // ---------------------------------------------------------------
    @Nested
    @DisplayName("Built-in NOW function")
    class NowFunction {

        @Test
        @DisplayName("should return non-null LocalDateTime")
        void shouldReturnNonNullLocalDateTime() {
            FunctionRegistry registry = new FunctionRegistry();
            RuleContext ctx = RuleContext.of(Map.of());

            RuleFunction nowFn = registry.get("NOW").orElseThrow();
            Object result = nowFn.apply(Collections.emptyList(), ctx);

            assertNotNull(result);
            assertInstanceOf(LocalDateTime.class, result);
        }
    }

    // ---------------------------------------------------------------
    // Built-in: UUID
    // ---------------------------------------------------------------
    @Nested
    @DisplayName("Built-in UUID function")
    class UuidFunction {

        @Test
        @DisplayName("should return non-null string")
        void shouldReturnNonNullString() {
            FunctionRegistry registry = new FunctionRegistry();
            RuleContext ctx = RuleContext.of(Map.of());

            RuleFunction uuidFn = registry.get("UUID").orElseThrow();
            Object result = uuidFn.apply(Collections.emptyList(), ctx);

            assertNotNull(result);
            assertInstanceOf(String.class, result);
            // UUID string is 36 chars with dashes
            assertEquals(36, ((String) result).length());
        }

        @Test
        @DisplayName("should return unique values on successive calls")
        void shouldReturnUniqueValues() {
            FunctionRegistry registry = new FunctionRegistry();
            RuleContext ctx = RuleContext.of(Map.of());

            RuleFunction uuidFn = registry.get("UUID").orElseThrow();
            Object first = uuidFn.apply(Collections.emptyList(), ctx);
            Object second = uuidFn.apply(Collections.emptyList(), ctx);

            assertNotEquals(first, second);
        }
    }
}
