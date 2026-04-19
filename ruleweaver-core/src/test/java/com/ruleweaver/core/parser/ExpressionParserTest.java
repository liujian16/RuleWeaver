package com.ruleweaver.core.parser;

import com.ruleweaver.core.model.*;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("ExpressionParser")
class ExpressionParserTest {

    private final ExpressionParser parser = new ExpressionParser();

    private LiteralNode stringLit(String value) {
        return new LiteralNode(value, LiteralNode.LiteralType.STRING);
    }

    private LiteralNode numberLit(Number value) {
        return new LiteralNode(value, LiteralNode.LiteralType.NUMBER);
    }

    private LiteralNode booleanLit(boolean value) {
        return new LiteralNode(value, LiteralNode.LiteralType.BOOLEAN);
    }

    private LiteralNode nullLit() {
        return new LiteralNode(null, LiteralNode.LiteralType.NULL);
    }

    @Nested
    @DisplayName("literal parsing")
    class LiteralParsing {

        @Test
        @DisplayName("parses string literal")
        void parsesStringLiteral() {
            ExpressionNode result = parser.parse("\"NEW\"");
            assertEquals(stringLit("NEW"), result);
        }

        @Test
        @DisplayName("parses integer literal")
        void parsesIntegerLiteral() {
            ExpressionNode result = parser.parse("13");
            assertEquals(numberLit(13), result);
        }

        @Test
        @DisplayName("parses decimal literal")
        void parsesDecimalLiteral() {
            ExpressionNode result = parser.parse("3.14");
            assertEquals(numberLit(3.14), result);
        }

        @Test
        @DisplayName("parses boolean true")
        void parsesBooleanTrue() {
            ExpressionNode result = parser.parse("true");
            assertEquals(booleanLit(true), result);
        }

        @Test
        @DisplayName("parses boolean false")
        void parsesBooleanFalse() {
            ExpressionNode result = parser.parse("false");
            assertEquals(booleanLit(false), result);
        }

        @Test
        @DisplayName("parses null literal")
        void parsesNullLiteral() {
            ExpressionNode result = parser.parse("null");
            assertEquals(nullLit(), result);
        }
    }

    @Nested
    @DisplayName("path parsing")
    class PathParsing {

        @Test
        @DisplayName("parses simple identifier")
        void parsesSimpleIdentifier() {
            ExpressionNode result = parser.parse("status");
            assertEquals(new PathNode("status"), result);
        }

        @Test
        @DisplayName("parses nested path")
        void parsesNestedPath() {
            ExpressionNode result = parser.parse("material.type");
            assertEquals(new PathNode("material.type"), result);
        }

        @Test
        @DisplayName("parses wildcard path")
        void parsesWildcardPath() {
            ExpressionNode result = parser.parse("material.units[*]");
            assertEquals(new PathNode("material.units[*]"), result);
        }

        @Test
        @DisplayName("parses deeply nested path")
        void parsesDeeplyNestedPath() {
            ExpressionNode result = parser.parse("a.b.c.d");
            assertEquals(new PathNode("a.b.c.d"), result);
        }
    }

    @Nested
    @DisplayName("comparison parsing")
    class ComparisonParsing {

        @Test
        @DisplayName("parses equality comparison")
        void parsesEqualityComparison() {
            ExpressionNode result = parser.parse("material.type = \"RAW\"");
            assertEquals(
                new BinaryOpNode(new PathNode("material.type"), "=", stringLit("RAW")),
                result
            );
        }

        @Test
        @DisplayName("parses not-equal comparison")
        void parsesNotEqualComparison() {
            ExpressionNode result = parser.parse("status != \"ACTIVE\"");
            assertEquals(
                new BinaryOpNode(new PathNode("status"), "!=", stringLit("ACTIVE")),
                result
            );
        }

        @Test
        @DisplayName("parses greater-than comparison")
        void parsesGreaterThan() {
            ExpressionNode result = parser.parse("quantity > 0");
            assertEquals(
                new BinaryOpNode(new PathNode("quantity"), ">", numberLit(0)),
                result
            );
        }

        @Test
        @DisplayName("parses less-than comparison")
        void parsesLessThan() {
            ExpressionNode result = parser.parse("quantity < 100");
            assertEquals(
                new BinaryOpNode(new PathNode("quantity"), "<", numberLit(100)),
                result
            );
        }

        @Test
        @DisplayName("parses greater-or-equal comparison")
        void parsesGreaterOrEqual() {
            ExpressionNode result = parser.parse("age >= 18");
            assertEquals(
                new BinaryOpNode(new PathNode("age"), ">=", numberLit(18)),
                result
            );
        }

        @Test
        @DisplayName("parses less-or-equal comparison")
        void parsesLessOrEqual() {
            ExpressionNode result = parser.parse("startDate <= endDate");
            assertEquals(
                new BinaryOpNode(new PathNode("startDate"), "<=", new PathNode("endDate")),
                result
            );
        }
    }

    @Nested
    @DisplayName("logical operator parsing")
    class LogicalOperatorParsing {

        @Test
        @DisplayName("parses AND expression")
        void parsesAndExpression() {
            ExpressionNode result = parser.parse("a = 1 AND b = 2");
            assertEquals(
                new BinaryOpNode(
                    new BinaryOpNode(new PathNode("a"), "=", numberLit(1)),
                    "AND",
                    new BinaryOpNode(new PathNode("b"), "=", numberLit(2))
                ),
                result
            );
        }

        @Test
        @DisplayName("parses OR expression")
        void parsesOrExpression() {
            ExpressionNode result = parser.parse("a = 1 OR b = 2");
            assertEquals(
                new BinaryOpNode(
                    new BinaryOpNode(new PathNode("a"), "=", numberLit(1)),
                    "OR",
                    new BinaryOpNode(new PathNode("b"), "=", numberLit(2))
                ),
                result
            );
        }

        @Test
        @DisplayName("parses NOT expression")
        void parsesNotExpression() {
            ExpressionNode result = parser.parse("NOT a = 1");
            assertEquals(
                new UnaryOpNode("NOT",
                    new BinaryOpNode(new PathNode("a"), "=", numberLit(1))
                ),
                result
            );
        }

        @Test
        @DisplayName("AND has higher precedence than OR")
        void andHasHigherPrecedenceThanOr() {
            ExpressionNode result = parser.parse("a = 1 OR b = 2 AND c = 3");
            assertEquals(
                new BinaryOpNode(
                    new BinaryOpNode(new PathNode("a"), "=", numberLit(1)),
                    "OR",
                    new BinaryOpNode(
                        new BinaryOpNode(new PathNode("b"), "=", numberLit(2)),
                        "AND",
                        new BinaryOpNode(new PathNode("c"), "=", numberLit(3))
                    )
                ),
                result
            );
        }
    }

    @Nested
    @DisplayName("IS EMPTY parsing")
    class IsEmptyParsing {

        @Test
        @DisplayName("parses IS EMPTY")
        void parsesIsEmpty() {
            ExpressionNode result = parser.parse("material.status IS EMPTY");
            assertEquals(
                new UnaryOpNode("IS_EMPTY", new PathNode("material.status")),
                result
            );
        }

        @Test
        @DisplayName("parses IS NOT EMPTY")
        void parsesIsNotEmpty() {
            ExpressionNode result = parser.parse("material.status IS NOT EMPTY");
            assertEquals(
                new UnaryOpNode("IS_NOT_EMPTY", new PathNode("material.status")),
                result
            );
        }
    }

    @Nested
    @DisplayName("function call parsing")
    class FunctionCallParsing {

        @Test
        @DisplayName("parses function call with string argument")
        void parsesFunctionCall() {
            ExpressionNode result = parser.parse("PARAM(\"orgId\")");
            assertEquals(
                new FunctionCallNode("PARAM", List.of(stringLit("orgId"))),
                result
            );
        }

        @Test
        @DisplayName("parses function call with no arguments")
        void parsesFunctionCallNoArgs() {
            ExpressionNode result = parser.parse("NOW()");
            assertEquals(
                new FunctionCallNode("NOW", List.of()),
                result
            );
        }

        @Test
        @DisplayName("parses function call with multiple arguments")
        void parsesFunctionCallMultipleArgs() {
            ExpressionNode result = parser.parse("FUNC(\"a\", 1, true)");
            assertEquals(
                new FunctionCallNode("FUNC", List.of(stringLit("a"), numberLit(1), booleanLit(true))),
                result
            );
        }
    }

    @Nested
    @DisplayName("CASE expression parsing")
    class CaseExpressionParsing {

        @Test
        @DisplayName("parses CASE WHEN THEN ELSE END")
        void parsesCaseWhenThenElseEnd() {
            ExpressionNode result = parser.parse("CASE WHEN type = \"RAW\" THEN 13 ELSE 0 END");
            CaseNode caseNode = assertInstanceOf(CaseNode.class, result);
            assertEquals(1, caseNode.whens().size());

            CaseNode.CaseWhenClause when = caseNode.whens().getFirst();
            assertEquals(
                new BinaryOpNode(new PathNode("type"), "=", stringLit("RAW")),
                when.condition()
            );
            assertEquals(numberLit(13), when.value());
            assertTrue(caseNode.elseValue().isPresent());
            assertEquals(numberLit(0), caseNode.elseValue().get());
        }

        @Test
        @DisplayName("parses CASE with multiple WHEN clauses")
        void parsesCaseMultipleWhens() {
            ExpressionNode result = parser.parse(
                "CASE WHEN a = 1 THEN 10 WHEN a = 2 THEN 20 ELSE 0 END"
            );
            CaseNode caseNode = assertInstanceOf(CaseNode.class, result);
            assertEquals(2, caseNode.whens().size());
            assertTrue(caseNode.elseValue().isPresent());
        }

        @Test
        @DisplayName("parses CASE without ELSE")
        void parsesCaseNoElse() {
            ExpressionNode result = parser.parse("CASE WHEN x = 1 THEN 2 END");
            CaseNode caseNode = assertInstanceOf(CaseNode.class, result);
            assertEquals(1, caseNode.whens().size());
            assertTrue(caseNode.elseValue().isEmpty());
        }
    }

    @Nested
    @DisplayName("parenthesized expression parsing")
    class ParenthesizedParsing {

        @Test
        @DisplayName("parses parenthesized OR in AND")
        void parsesParenthesizedOrInAnd() {
            ExpressionNode result = parser.parse("(a OR b) AND c");
            assertEquals(
                new BinaryOpNode(
                    new BinaryOpNode(new PathNode("a"), "OR", new PathNode("b")),
                    "AND",
                    new PathNode("c")
                ),
                result
            );
        }

        @Test
        @DisplayName("NOT with parenthesized expression")
        void parsesNotParenthesized() {
            ExpressionNode result = parser.parse("NOT (a = b)");
            assertEquals(
                new UnaryOpNode("NOT",
                    new BinaryOpNode(new PathNode("a"), "=", new PathNode("b"))
                ),
                result
            );
        }
    }

    @Nested
    @DisplayName("complex expressions")
    class ComplexExpressions {

        @Test
        @DisplayName("parses complex NOT with AND group")
        void parsesComplexNotWithAnd() {
            ExpressionNode result = parser.parse(
                "NOT (material.batchEnabled = true AND material.stockEnabled = false)"
            );
            assertEquals(
                new UnaryOpNode("NOT",
                    new BinaryOpNode(
                        new BinaryOpNode(new PathNode("material.batchEnabled"), "=", booleanLit(true)),
                        "AND",
                        new BinaryOpNode(new PathNode("material.stockEnabled"), "=", booleanLit(false))
                    )
                ),
                result
            );
        }

        @Test
        @DisplayName("parses expression with extra whitespace")
        void parsesWithExtraWhitespace() {
            ExpressionNode result = parser.parse("  status   =   \"ACTIVE\"  ");
            assertEquals(
                new BinaryOpNode(new PathNode("status"), "=", stringLit("ACTIVE")),
                result
            );
        }
    }

    @Nested
    @DisplayName("error handling")
    class ErrorHandling {

        @Test
        @DisplayName("throws on empty input")
        void throwsOnEmptyInput() {
            assertThrows(ParseException.class, () -> parser.parse(""));
        }

        @Test
        @DisplayName("throws on blank input")
        void throwsOnBlankInput() {
            assertThrows(ParseException.class, () -> parser.parse("   "));
        }

        @Test
        @DisplayName("throws on unexpected token")
        void throwsOnUnexpectedToken() {
            assertThrows(ParseException.class, () -> parser.parse("= 1"));
        }
    }
}
