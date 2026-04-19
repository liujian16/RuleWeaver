package com.ruleweaver.core.path;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class CompiledPathTest {

    // ---------------------------------------------------------------
    // Tokenization / compile tests
    // ---------------------------------------------------------------

    @Nested
    @DisplayName("compile() tokenization")
    class CompileTests {

        @Test
        @DisplayName("simple path: 'status' -> [FIELD('status')]")
        void simplePath() {
            CompiledPath path = CompiledPath.compile("status");
            assertEquals("status", path.originalPath());

            List<CompiledPath.PathToken> tokens = path.tokens();
            assertEquals(1, tokens.size());
            assertEquals(CompiledPath.TokenType.FIELD, tokens.get(0).type());
            assertEquals("status", tokens.get(0).value());
            assertEquals(-1, tokens.get(0).index());
        }

        @Test
        @DisplayName("nested path: 'material.type' -> [FIELD('material'), FIELD('type')]")
        void nestedPath() {
            CompiledPath path = CompiledPath.compile("material.type");

            List<CompiledPath.PathToken> tokens = path.tokens();
            assertEquals(2, tokens.size());
            assertEquals(CompiledPath.TokenType.FIELD, tokens.get(0).type());
            assertEquals("material", tokens.get(0).value());
            assertEquals(CompiledPath.TokenType.FIELD, tokens.get(1).type());
            assertEquals("type", tokens.get(1).value());
        }

        @Test
        @DisplayName("wildcard: 'material.units[*].code' -> [FIELD, FIELD, WILDCARD, FIELD]")
        void wildcardPath() {
            CompiledPath path = CompiledPath.compile("material.units[*].code");

            List<CompiledPath.PathToken> tokens = path.tokens();
            assertEquals(4, tokens.size());

            assertEquals(CompiledPath.TokenType.FIELD, tokens.get(0).type());
            assertEquals("material", tokens.get(0).value());

            assertEquals(CompiledPath.TokenType.FIELD, tokens.get(1).type());
            assertEquals("units", tokens.get(1).value());

            assertEquals(CompiledPath.TokenType.WILDCARD, tokens.get(2).type());
            assertEquals("*", tokens.get(2).value());

            assertEquals(CompiledPath.TokenType.FIELD, tokens.get(3).type());
            assertEquals("code", tokens.get(3).value());
        }

        @Test
        @DisplayName("index: 'items[2].name' -> [FIELD('items'), INDEX(2), FIELD('name')]")
        void indexPath() {
            CompiledPath path = CompiledPath.compile("items[2].name");

            List<CompiledPath.PathToken> tokens = path.tokens();
            assertEquals(3, tokens.size());

            assertEquals(CompiledPath.TokenType.FIELD, tokens.get(0).type());
            assertEquals("items", tokens.get(0).value());

            assertEquals(CompiledPath.TokenType.INDEX, tokens.get(1).type());
            assertEquals(2, tokens.get(1).index());

            assertEquals(CompiledPath.TokenType.FIELD, tokens.get(2).type());
            assertEquals("name", tokens.get(2).value());
        }

        @Test
        @DisplayName("just wildcard: 'items[*]' -> [FIELD('items'), WILDCARD]")
        void wildcardOnlyPath() {
            CompiledPath path = CompiledPath.compile("items[*]");

            List<CompiledPath.PathToken> tokens = path.tokens();
            assertEquals(2, tokens.size());
            assertEquals(CompiledPath.TokenType.FIELD, tokens.get(0).type());
            assertEquals("items", tokens.get(0).value());
            assertEquals(CompiledPath.TokenType.WILDCARD, tokens.get(1).type());
        }

        @Test
        @DisplayName("just index: 'items[0]' -> [FIELD('items'), INDEX(0)]")
        void indexOnlyPath() {
            CompiledPath path = CompiledPath.compile("items[0]");

            List<CompiledPath.PathToken> tokens = path.tokens();
            assertEquals(2, tokens.size());
            assertEquals(CompiledPath.TokenType.FIELD, tokens.get(0).type());
            assertEquals("items", tokens.get(0).value());
            assertEquals(CompiledPath.TokenType.INDEX, tokens.get(1).type());
            assertEquals(0, tokens.get(1).index());
        }
    }

    // ---------------------------------------------------------------
    // resolve() tests
    // ---------------------------------------------------------------

    @Nested
    @DisplayName("resolve() value retrieval")
    class ResolveTests {

        @Test
        @DisplayName("resolve simple: {status: 'NEW'} -> 'NEW'")
        void resolveSimple() {
            Map<String, Object> data = Map.of("status", "NEW");
            CompiledPath path = CompiledPath.compile("status");

            assertEquals("NEW", path.resolve(data));
        }

        @Test
        @DisplayName("resolve nested: {material: {type: 'RAW'}} -> 'RAW'")
        void resolveNested() {
            Map<String, Object> data = Map.of("material", Map.of("type", "RAW"));
            CompiledPath path = CompiledPath.compile("material.type");

            assertEquals("RAW", path.resolve(data));
        }

        @Test
        @DisplayName("resolve missing returns null")
        void resolveMissing() {
            Map<String, Object> data = Map.of("status", "NEW");
            CompiledPath path = CompiledPath.compile("material.type");

            assertNull(path.resolve(data));
        }

        @Test
        @DisplayName("resolve with array index: {items: [{name:'A'},{name:'B'}]} at items[1].name -> 'B'")
        void resolveArrayIndex() {
            Map<String, Object> data = Map.of("items",
                    List.of(Map.of("name", "A"), Map.of("name", "B")));
            CompiledPath path = CompiledPath.compile("items[1].name");

            assertEquals("B", path.resolve(data));
        }

        @Test
        @DisplayName("resolve with wildcard returns list of values")
        void resolveWildcard() {
            Map<String, Object> data = Map.of("items",
                    List.of(Map.of("code", "X1"), Map.of("code", "X2")));
            CompiledPath path = CompiledPath.compile("items[*].code");

            Object result = path.resolve(data);
            assertInstanceOf(List.class, result);
            List<?> list = (List<?>) result;
            assertEquals(2, list.size());
            assertEquals("X1", list.get(0));
            assertEquals("X2", list.get(1));
        }

        @Test
        @DisplayName("resolve null data returns null")
        void resolveNullData() {
            CompiledPath path = CompiledPath.compile("status");
            assertNull(path.resolve(null));
        }

        @Test
        @DisplayName("resolve empty path returns null")
        void resolveEmptyPath() {
            CompiledPath path = CompiledPath.compile("");
            assertNull(path.resolve(Map.of("status", "NEW")));
        }

        @Test
        @DisplayName("resolve numeric value")
        void resolveNumeric() {
            Map<String, Object> data = Map.of("quantity", 42);
            CompiledPath path = CompiledPath.compile("quantity");

            assertEquals(42, path.resolve(data));
        }

        @Test
        @DisplayName("resolve index out of bounds returns null")
        void resolveIndexOutOfBounds() {
            Map<String, Object> data = Map.of("items", List.of("a"));
            CompiledPath path = CompiledPath.compile("items[5]");

            assertNull(path.resolve(data));
        }
    }

    // ---------------------------------------------------------------
    // setValue() tests
    // ---------------------------------------------------------------

    @Nested
    @DisplayName("setValue() value mutation")
    class SetValueTests {

        @Test
        @DisplayName("set value simple: set status on mutable map")
        void setValueSimple() {
            Map<String, Object> data = new java.util.HashMap<>(Map.of("status", "OLD"));
            CompiledPath path = CompiledPath.compile("status");

            path.setValue(data, "NEW");
            assertEquals("NEW", data.get("status"));
        }

        @Test
        @DisplayName("set value nested: set material.type")
        void setValueNested() {
            Map<String, Object> data = new java.util.HashMap<>(Map.of(
                    "material", new java.util.HashMap<>(Map.of("type", "RAW"))
            ));
            CompiledPath path = CompiledPath.compile("material.type");

            path.setValue(data, "PROCESSED");
            assertEquals("PROCESSED", ((Map<?, ?>) data.get("material")).get("type"));
        }

        @Test
        @DisplayName("set value creates intermediate maps if missing")
        void setValueCreatesIntermediate() {
            Map<String, Object> data = new java.util.HashMap<>();
            CompiledPath path = CompiledPath.compile("material.type");

            path.setValue(data, "NEW_TYPE");
            assertEquals("NEW_TYPE", ((Map<?, ?>) data.get("material")).get("type"));
        }
    }
}
