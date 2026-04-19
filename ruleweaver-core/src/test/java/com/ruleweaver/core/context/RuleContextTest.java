package com.ruleweaver.core.context;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class RuleContextTest {

    // ---------------------------------------------------------------
    // Creation
    // ---------------------------------------------------------------
    @Nested
    @DisplayName("Creation")
    class Creation {

        @Test
        @DisplayName("should create context from constructor")
        void shouldCreateFromConstructor() {
            Map<String, Object> data = Map.of("status", "ACTIVE");
            RuleContext ctx = new RuleContext(data);

            assertEquals("ACTIVE", ctx.get("status"));
        }

        @Test
        @DisplayName("should create context via static factory")
        void shouldCreateViaFactory() {
            Map<String, Object> data = Map.of("type", "RAW");
            RuleContext ctx = RuleContext.of(data);

            assertEquals("RAW", ctx.get("type"));
        }

        @Test
        @DisplayName("should expose data reference")
        void shouldExposeData() {
            Map<String, Object> data = Map.of("key", "val");
            RuleContext ctx = RuleContext.of(data);

            assertEquals(data, ctx.data());
        }

        @Test
        @DisplayName("should start with empty errors")
        void shouldStartWithEmptyErrors() {
            RuleContext ctx = RuleContext.of(Map.of());
            assertTrue(ctx.errors().isEmpty());
        }
    }

    // ---------------------------------------------------------------
    // Path resolution: get
    // ---------------------------------------------------------------
    @Nested
    @DisplayName("Path resolution: get")
    class GetPath {

        @Test
        @DisplayName("should get simple key")
        void shouldGetSimpleKey() {
            RuleContext ctx = RuleContext.of(Map.of("status", "ACTIVE"));
            assertEquals("ACTIVE", ctx.get("status"));
        }

        @Test
        @DisplayName("should return null for missing key")
        void shouldReturnNullForMissingKey() {
            RuleContext ctx = RuleContext.of(Map.of());
            assertNull(ctx.get("nonexistent"));
        }

        @Test
        @DisplayName("should get nested path: material.status")
        void shouldGetNestedPath() {
            Map<String, Object> data = Map.of(
                    "material", Map.of("status", "APPROVED")
            );
            RuleContext ctx = RuleContext.of(data);

            assertEquals("APPROVED", ctx.get("material.status"));
        }

        @Test
        @DisplayName("should get deep path: material.baseInfo.code")
        void shouldGetDeepPath() {
            Map<String, Object> data = Map.of(
                    "material", Map.of(
                            "baseInfo", Map.of("code", "MAT-001")
                    )
            );
            RuleContext ctx = RuleContext.of(data);

            assertEquals("MAT-001", ctx.get("material.baseInfo.code"));
        }

        @Test
        @DisplayName("should return null when intermediate path is null")
        void shouldReturnNullWhenIntermediateIsNull() {
            Map<String, Object> data = Map.of(
                    "material", Map.of()
            );
            RuleContext ctx = RuleContext.of(data);

            assertNull(ctx.get("material.nonexistent.field"));
        }

        @Test
        @DisplayName("should return null when intermediate path is missing")
        void shouldReturnNullWhenIntermediateIsMissing() {
            RuleContext ctx = RuleContext.of(Map.of());

            assertNull(ctx.get("material.status"));
        }

        @Test
        @DisplayName("should access array by index: material.units[0].code")
        void shouldAccessArrayByIndex() {
            Map<String, Object> data = Map.of(
                    "material", Map.of(
                            "units", List.of(
                                    Map.of("code", "KG"),
                                    Map.of("code", "LB")
                            )
                    )
            );
            RuleContext ctx = RuleContext.of(data);

            assertEquals("KG", ctx.get("material.units[0].code"));
            assertEquals("LB", ctx.get("material.units[1].code"));
        }

        @Test
        @DisplayName("should access array element directly: items[0]")
        void shouldAccessArrayElementDirectly() {
            Map<String, Object> data = Map.of(
                    "items", List.of("first", "second", "third")
            );
            RuleContext ctx = RuleContext.of(data);

            assertEquals("first", ctx.get("items[0]"));
            assertEquals("second", ctx.get("items[1]"));
            assertEquals("third", ctx.get("items[2]"));
        }

        @Test
        @DisplayName("should return null for out-of-bounds array index")
        void shouldReturnNullForOutOfBounds() {
            Map<String, Object> data = Map.of(
                    "items", List.of("only")
            );
            RuleContext ctx = RuleContext.of(data);

            assertNull(ctx.get("items[5]"));
        }

        @Test
        @DisplayName("should handle array at top level")
        void shouldHandleTopLevelArray() {
            Map<String, Object> data = Map.of(
                    "tags", List.of("a", "b")
            );
            RuleContext ctx = RuleContext.of(data);

            assertEquals("a", ctx.get("tags[0]"));
            assertEquals("b", ctx.get("tags[1]"));
        }
    }

    // ---------------------------------------------------------------
    // Path resolution: set
    // ---------------------------------------------------------------
    @Nested
    @DisplayName("Path resolution: set")
    class SetPath {

        @Test
        @DisplayName("should set simple key")
        void shouldSetSimpleKey() {
            RuleContext ctx = RuleContext.of(new java.util.HashMap<>(Map.of()));
            ctx.set("status", "CHANGED");

            assertEquals("CHANGED", ctx.get("status"));
        }

        @Test
        @DisplayName("should set nested path")
        void shouldSetNestedPath() {
            java.util.Map<String, Object> data = new java.util.HashMap<>(Map.of(
                    "material", new java.util.HashMap<>(Map.of("status", "OLD"))
            ));
            RuleContext ctx = RuleContext.of(data);
            ctx.set("material.status", "NEW");

            assertEquals("NEW", ctx.get("material.status"));
        }

        @Test
        @DisplayName("should set deep nested path")
        void shouldSetDeepNestedPath() {
            java.util.Map<String, Object> data = new java.util.HashMap<>(Map.of(
                    "material", new java.util.HashMap<>(Map.of(
                            "baseInfo", new java.util.HashMap<>(Map.of("code", "OLD"))
                    ))
            ));
            RuleContext ctx = RuleContext.of(data);
            ctx.set("material.baseInfo.code", "NEW-CODE");

            assertEquals("NEW-CODE", ctx.get("material.baseInfo.code"));
        }

        @Test
        @DisplayName("should set value in array by index")
        void shouldSetValueInArray() {
            java.util.List<Object> units = new java.util.ArrayList<>(List.of(
                    new java.util.HashMap<>(Map.of("code", "KG")),
                    new java.util.HashMap<>(Map.of("code", "LB"))
            ));
            java.util.Map<String, Object> data = new java.util.HashMap<>(Map.of(
                    "material", new java.util.HashMap<>(Map.of("units", units))
            ));
            RuleContext ctx = RuleContext.of(data);
            ctx.set("material.units[0].code", "G");

            assertEquals("G", ctx.get("material.units[0].code"));
        }
    }

    // ---------------------------------------------------------------
    // Parameters
    // ---------------------------------------------------------------
    @Nested
    @DisplayName("Parameters")
    class Parameters {

        @Test
        @DisplayName("should add and get parameter")
        void shouldAddAndGetParam() {
            RuleContext ctx = RuleContext.of(Map.of());
            ctx.withParam("orgId", "ORG-001");
            ctx.withParam("userId", "USER-001");

            assertEquals("ORG-001", ctx.getParam("orgId"));
            assertEquals("USER-001", ctx.getParam("userId"));
        }

        @Test
        @DisplayName("should return null for missing parameter")
        void shouldReturnNullForMissingParam() {
            RuleContext ctx = RuleContext.of(Map.of());
            assertNull(ctx.getParam("missing"));
        }

        @Test
        @DisplayName("withParam should return same context for chaining")
        void shouldReturnSameContext() {
            RuleContext ctx = RuleContext.of(Map.of());
            RuleContext returned = ctx.withParam("key", "value");

            assertSame(ctx, returned);
        }
    }

    // ---------------------------------------------------------------
    // Error collection
    // ---------------------------------------------------------------
    @Nested
    @DisplayName("Error collection")
    class ErrorCollection {

        @Test
        @DisplayName("should add and retrieve errors")
        void shouldAddAndRetrieve() {
            RuleContext ctx = RuleContext.of(Map.of());
            ValidationError error = new ValidationError("RULE_001", "field", "msg");
            ctx.addError(error);

            assertEquals(1, ctx.errors().size());
            assertEquals(error, ctx.errors().get(0));
        }

        @Test
        @DisplayName("should accumulate multiple errors")
        void shouldAccumulateMultiple() {
            RuleContext ctx = RuleContext.of(Map.of());
            ctx.addError(new ValidationError("RULE_001", "f1", "msg1"));
            ctx.addError(new ValidationError("RULE_002", "f2", "msg2", ValidationError.Severity.WARN));

            assertEquals(2, ctx.errors().size());
        }
    }

    // ---------------------------------------------------------------
    // Child context
    // ---------------------------------------------------------------
    @Nested
    @DisplayName("Child context")
    class ChildContext {

        @Test
        @DisplayName("should create child with scoped data")
        void shouldCreateChildWithScopedData() {
            Map<String, Object> parentData = Map.of(
                    "material", Map.of("status", "ACTIVE")
            );
            RuleContext parent = RuleContext.of(parentData);

            Map<String, Object> scopedData = Map.of("code", "KG", "factor", 1.0);
            RuleContext child = parent.createChild(scopedData, "material.units");

            assertEquals("KG", child.get("code"));
            assertEquals(1.0, child.get("factor"));
        }

        @Test
        @DisplayName("child should share params with parent")
        void shouldShareParams() {
            RuleContext parent = RuleContext.of(Map.of());
            parent.withParam("orgId", "ORG-001");

            RuleContext child = parent.createChild(Map.of("scoped", "data"), "prefix");

            assertEquals("ORG-001", child.getParam("orgId"));
        }

        @Test
        @DisplayName("child should share errors list with parent")
        void shouldShareErrors() {
            RuleContext parent = RuleContext.of(Map.of());
            RuleContext child = parent.createChild(Map.of(), "prefix");

            ValidationError error = new ValidationError("RULE_001", "field", "msg");
            child.addError(error);

            // Parent should see the error added through child
            assertEquals(1, parent.errors().size());
            assertEquals(error, parent.errors().get(0));
        }

        @Test
        @DisplayName("parent errors should be visible in child")
        void parentErrorsVisibleInChild() {
            RuleContext parent = RuleContext.of(Map.of());
            ValidationError parentError = new ValidationError("RULE_001", "f", "parent-error");
            parent.addError(parentError);

            RuleContext child = parent.createChild(Map.of(), "prefix");

            assertEquals(1, child.errors().size());
            assertEquals(parentError, child.errors().get(0));
        }

        @Test
        @DisplayName("child should not alter parent data")
        void shouldNotAlterParentData() {
            Map<String, Object> parentData = new java.util.HashMap<>(Map.of("parentKey", "parentVal"));
            RuleContext parent = RuleContext.of(parentData);

            Map<String, Object> scopedData = new java.util.HashMap<>(Map.of("childKey", "childVal"));
            RuleContext child = parent.createChild(scopedData, "prefix");

            // child has its own data
            assertEquals("childVal", child.get("childKey"));
            // parent data is unchanged
            assertEquals("parentVal", parent.get("parentKey"));
            // child does not see parent's simple keys directly
            assertNull(child.get("parentKey"));
        }
    }
}
