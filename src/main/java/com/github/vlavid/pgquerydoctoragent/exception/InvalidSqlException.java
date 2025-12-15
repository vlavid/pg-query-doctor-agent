package com.github.vlavid.pgquerydoctoragent.exception;

/**
 * Excepción lanzada cuando el SQL proporcionado no es válido
 */
public class InvalidSqlException extends RuntimeException {

    public InvalidSqlException(String message) {
        super(message);
    }

    public InvalidSqlException(String message, Throwable cause) {
        super(message, cause);
    }
}
