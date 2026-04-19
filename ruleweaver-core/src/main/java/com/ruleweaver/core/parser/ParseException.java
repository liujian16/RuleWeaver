package com.ruleweaver.core.parser;

/**
 * Exception thrown when an expression cannot be parsed.
 */
public class ParseException extends RuntimeException {

    public ParseException(String message) {
        super(message);
    }

    public ParseException(String message, Throwable cause) {
        super(message, cause);
    }
}
