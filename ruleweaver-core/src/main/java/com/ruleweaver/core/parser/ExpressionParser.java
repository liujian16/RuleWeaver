package com.ruleweaver.core.parser;

import com.ruleweaver.core.model.*;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Hand-written recursive-descent parser for rule expressions.
 * <p>
 * Grammar:
 * <pre>
 * expression     := orExpr
 * orExpr         := andExpr ("OR" andExpr)*
 * andExpr        := notExpr ("AND" notExpr)*
 * notExpr        := "NOT" notExpr | compareExpr
 * compareExpr    := primary (("=" | "!=" | ">" | "<" | ">=" | "<=") primary)?
 *                | primary "IS" "NOT"? "EMPTY"
 * primary        := literal | functionCall | pathOrIdent | "(" expression ")" | caseExpr
 * literal        := STRING | NUMBER | "true" | "false" | "null"
 * functionCall   := IDENT "(" (expression ("," expression)*)? ")"
 * pathOrIdent    := IDENT ("." IDENT)* ("." "[*]")?
 * </pre>
 */
public class ExpressionParser {

    /**
     * Parse an expression string into an AST node.
     *
     * @param input the expression string
     * @return the root AST node
     * @throws ParseException if the input cannot be parsed
     */
    public ExpressionNode parse(String input) {
        if (input == null || input.isBlank()) {
            throw new ParseException("Expression cannot be empty");
        }
        List<Token> tokens = tokenize(input);
        ParserContext ctx = new ParserContext(tokens);
        ExpressionNode result = parseOrExpr(ctx);
        if (ctx.hasNext()) {
            throw new ParseException("Unexpected token: " + ctx.peek());
        }
        return result;
    }

    // -------------------------------------------------------------------------
    // Recursive-descent parser methods
    // -------------------------------------------------------------------------

    private ExpressionNode parseOrExpr(ParserContext ctx) {
        ExpressionNode left = parseAndExpr(ctx);
        while (ctx.hasNext() && ctx.peek().type == TokenType.KEYWORD && ctx.peek().value.equals("OR")) {
            ctx.consume();
            ExpressionNode right = parseAndExpr(ctx);
            left = new BinaryOpNode(left, "OR", right);
        }
        return left;
    }

    private ExpressionNode parseAndExpr(ParserContext ctx) {
        ExpressionNode left = parseNotExpr(ctx);
        while (ctx.hasNext() && ctx.peek().type == TokenType.KEYWORD && ctx.peek().value.equals("AND")) {
            ctx.consume();
            ExpressionNode right = parseNotExpr(ctx);
            left = new BinaryOpNode(left, "AND", right);
        }
        return left;
    }

    private ExpressionNode parseNotExpr(ParserContext ctx) {
        if (ctx.hasNext() && ctx.peek().type == TokenType.KEYWORD && ctx.peek().value.equals("NOT")) {
            ctx.consume();
            ExpressionNode operand = parseNotExpr(ctx);
            return new UnaryOpNode("NOT", operand);
        }
        return parseCompareExpr(ctx);
    }

    private ExpressionNode parseCompareExpr(ParserContext ctx) {
        ExpressionNode left = parsePrimary(ctx);

        if (!ctx.hasNext()) {
            return left;
        }

        Token next = ctx.peek();

        // Binary comparison operators
        if (next.type == TokenType.OPERATOR) {
            String op = next.value;
            ctx.consume();
            ExpressionNode right = parsePrimary(ctx);
            return new BinaryOpNode(left, op, right);
        }

        // IS [NOT] EMPTY
        if (next.type == TokenType.KEYWORD && next.value.equals("IS")) {
            ctx.consume(); // IS
            boolean negated = false;
            if (ctx.hasNext() && ctx.peek().type == TokenType.KEYWORD && ctx.peek().value.equals("NOT")) {
                ctx.consume(); // NOT
                negated = true;
            }
            expectKeyword(ctx, "EMPTY");
            return new UnaryOpNode(negated ? "IS_NOT_EMPTY" : "IS_EMPTY", left);
        }

        return left;
    }

    private ExpressionNode parsePrimary(ParserContext ctx) {
        Token token = ctx.peek();

        // CASE expression
        if (token.type == TokenType.KEYWORD && token.value.equals("CASE")) {
            return parseCaseExpr(ctx);
        }

        // Parenthesized expression
        if (token.type == TokenType.PUNCTUATION && token.value.equals("(")) {
            ctx.consume(); // (
            ExpressionNode inner = parseOrExpr(ctx);
            expectPunctuation(ctx, ")");
            return inner;
        }

        // String literal
        if (token.type == TokenType.STRING) {
            ctx.consume();
            return new LiteralNode(token.value, LiteralNode.LiteralType.STRING);
        }

        // Number literal
        if (token.type == TokenType.NUMBER) {
            ctx.consume();
            Object numVal = parseNumber(token.value);
            return new LiteralNode(numVal, LiteralNode.LiteralType.NUMBER);
        }

        // Boolean / null keywords
        if (token.type == TokenType.KEYWORD) {
            if (token.value.equals("true")) {
                ctx.consume();
                return new LiteralNode(true, LiteralNode.LiteralType.BOOLEAN);
            }
            if (token.value.equals("false")) {
                ctx.consume();
                return new LiteralNode(false, LiteralNode.LiteralType.BOOLEAN);
            }
            if (token.value.equals("null")) {
                ctx.consume();
                return new LiteralNode(null, LiteralNode.LiteralType.NULL);
            }
        }

        // Identifier -> could be path or function call
        if (token.type == TokenType.IDENT) {
            String first = token.value;
            ctx.consume();

            // Check for function call
            if (ctx.hasNext() && ctx.peek().type == TokenType.PUNCTUATION && ctx.peek().value.equals("(")) {
                return parseFunctionCall(first, ctx);
            }

            // Otherwise path or identifier
            return parsePathOrIdent(first, ctx);
        }

        throw new ParseException("Unexpected token: " + token);
    }

    private ExpressionNode parseCaseExpr(ParserContext ctx) {
        expectKeyword(ctx, "CASE");

        List<CaseNode.CaseWhenClause> whens = new ArrayList<>();

        while (ctx.hasNext() && ctx.peek().type == TokenType.KEYWORD && ctx.peek().value.equals("WHEN")) {
            ctx.consume(); // WHEN
            ExpressionNode condition = parseOrExpr(ctx);
            expectKeyword(ctx, "THEN");
            ExpressionNode value = parseOrExpr(ctx);
            whens.add(new CaseNode.CaseWhenClause(condition, value));
        }

        if (whens.isEmpty()) {
            throw new ParseException("CASE expression must have at least one WHEN clause");
        }

        Optional<ExpressionNode> elseValue = Optional.empty();
        if (ctx.hasNext() && ctx.peek().type == TokenType.KEYWORD && ctx.peek().value.equals("ELSE")) {
            ctx.consume(); // ELSE
            elseValue = Optional.of(parseOrExpr(ctx));
        }

        expectKeyword(ctx, "END");

        return new CaseNode(whens, elseValue);
    }

    private ExpressionNode parseFunctionCall(String name, ParserContext ctx) {
        expectPunctuation(ctx, "(");

        List<ExpressionNode> args = new ArrayList<>();

        if (!ctx.hasNext() || (ctx.peek().type == TokenType.PUNCTUATION && ctx.peek().value.equals(")"))) {
            // No arguments
            expectPunctuation(ctx, ")");
            return new FunctionCallNode(name, args);
        }

        args.add(parseOrExpr(ctx));

        while (ctx.hasNext() && ctx.peek().type == TokenType.PUNCTUATION && ctx.peek().value.equals(",")) {
            ctx.consume(); // ,
            args.add(parseOrExpr(ctx));
        }

        expectPunctuation(ctx, ")");
        return new FunctionCallNode(name, args);
    }

    private ExpressionNode parsePathOrIdent(String first, ParserContext ctx) {
        StringBuilder path = new StringBuilder(first);

        while (ctx.hasNext() && ctx.peek().type == TokenType.PUNCTUATION && ctx.peek().value.equals(".")) {
            ctx.consume(); // .

            // Check for wildcard [*]
            if (ctx.hasNext() && ctx.peek().type == TokenType.PUNCTUATION && ctx.peek().value.equals("[")) {
                ctx.consume(); // [
                expectStar(ctx);
                expectPunctuation(ctx, "]");
                path.append("[*]");
            } else {
                Token ident = ctx.peek();
                if (ident.type != TokenType.IDENT) {
                    throw new ParseException("Expected identifier after '.', got: " + ident);
                }
                ctx.consume();
                path.append(".").append(ident.value);
            }
        }

        // Check for wildcard [*] directly after identifier (e.g., material.units[*])
        if (ctx.hasNext() && ctx.peek().type == TokenType.PUNCTUATION && ctx.peek().value.equals("[")) {
            ctx.consume(); // [
            expectStar(ctx);
            expectPunctuation(ctx, "]");
            path.append("[*]");
        }

        return new PathNode(path.toString());
    }

    // -------------------------------------------------------------------------
    // Tokenizer
    // -------------------------------------------------------------------------

    private List<Token> tokenize(String input) {
        List<Token> tokens = new ArrayList<>();
        int pos = 0;
        int len = input.length();

        while (pos < len) {
            char ch = input.charAt(pos);

            // Skip whitespace
            if (Character.isWhitespace(ch)) {
                pos++;
                continue;
            }

            // String literal
            if (ch == '"') {
                pos++;
                int start = pos;
                while (pos < len && input.charAt(pos) != '"') {
                    pos++;
                }
                if (pos >= len) {
                    throw new ParseException("Unterminated string literal");
                }
                tokens.add(new Token(TokenType.STRING, input.substring(start, pos)));
                pos++; // closing quote
                continue;
            }

            // Number literal
            if (Character.isDigit(ch) || (ch == '-' && pos + 1 < len && Character.isDigit(input.charAt(pos + 1)))) {
                int start = pos;
                if (ch == '-') pos++;
                while (pos < len && Character.isDigit(input.charAt(pos))) {
                    pos++;
                }
                if (pos < len && input.charAt(pos) == '.') {
                    pos++;
                    while (pos < len && Character.isDigit(input.charAt(pos))) {
                        pos++;
                    }
                }
                tokens.add(new Token(TokenType.NUMBER, input.substring(start, pos)));
                continue;
            }

            // Identifier or keyword
            if (Character.isLetter(ch) || ch == '_') {
                int start = pos;
                while (pos < len && (Character.isLetterOrDigit(input.charAt(pos)) || input.charAt(pos) == '_')) {
                    pos++;
                }
                String word = input.substring(start, pos);
                if (isKeyword(word)) {
                    tokens.add(new Token(TokenType.KEYWORD, word));
                } else {
                    tokens.add(new Token(TokenType.IDENT, word));
                }
                continue;
            }

            // Two-char operators
            if (pos + 1 < len) {
                String two = input.substring(pos, pos + 2);
                if (two.equals("!=") || two.equals(">=") || two.equals("<=")) {
                    tokens.add(new Token(TokenType.OPERATOR, two));
                    pos += 2;
                    continue;
                }
            }

            // Single-char operators
            if (ch == '=' || ch == '>' || ch == '<') {
                tokens.add(new Token(TokenType.OPERATOR, String.valueOf(ch)));
                pos++;
                continue;
            }

            // Punctuation
            if (ch == '(' || ch == ')' || ch == ',' || ch == '.' || ch == '[' || ch == ']') {
                tokens.add(new Token(TokenType.PUNCTUATION, String.valueOf(ch)));
                pos++;
                continue;
            }

            // Star
            if (ch == '*') {
                tokens.add(new Token(TokenType.STAR, "*"));
                pos++;
                continue;
            }

            throw new ParseException("Unexpected character: '" + ch + "' at position " + pos);
        }

        return tokens;
    }

    private static boolean isKeyword(String word) {
        return switch (word.toUpperCase()) {
            case "AND", "OR", "NOT", "IS", "EMPTY", "CASE", "WHEN", "THEN", "ELSE", "END",
                 "TRUE", "FALSE", "NULL", "FOR", "EACH" -> true;
            default -> false;
        };
    }

    // -------------------------------------------------------------------------
    // Helper methods
    // -------------------------------------------------------------------------

    private void expectKeyword(ParserContext ctx, String keyword) {
        if (!ctx.hasNext()) {
            throw new ParseException("Expected keyword '" + keyword + "' but reached end of input");
        }
        Token t = ctx.peek();
        if (t.type != TokenType.KEYWORD || !t.value.equals(keyword)) {
            throw new ParseException("Expected keyword '" + keyword + "' but got: " + t);
        }
        ctx.consume();
    }

    private void expectPunctuation(ParserContext ctx, String punc) {
        if (!ctx.hasNext()) {
            throw new ParseException("Expected '" + punc + "' but reached end of input");
        }
        Token t = ctx.peek();
        if (t.type != TokenType.PUNCTUATION || !t.value.equals(punc)) {
            throw new ParseException("Expected '" + punc + "' but got: " + t);
        }
        ctx.consume();
    }

    private void expectStar(ParserContext ctx) {
        if (!ctx.hasNext()) {
            throw new ParseException("Expected '*' but reached end of input");
        }
        Token t = ctx.peek();
        if (t.type != TokenType.STAR) {
            throw new ParseException("Expected '*' but got: " + t);
        }
        ctx.consume();
    }

    private Object parseNumber(String value) {
        if (value.contains(".")) {
            return Double.parseDouble(value);
        }
        return Integer.parseInt(value);
    }

    // -------------------------------------------------------------------------
    // Inner types
    // -------------------------------------------------------------------------

    private enum TokenType {
        STRING, NUMBER, IDENT, OPERATOR, KEYWORD, PUNCTUATION, STAR
    }

    private record Token(TokenType type, String value) {
        @Override
        public String toString() {
            return type + "(" + value + ")";
        }
    }

    private static class ParserContext {
        private final List<Token> tokens;
        private int pos = 0;

        ParserContext(List<Token> tokens) {
            this.tokens = tokens;
        }

        boolean hasNext() {
            return pos < tokens.size();
        }

        Token peek() {
            return tokens.get(pos);
        }

        Token consume() {
            return tokens.get(pos++);
        }
    }
}
