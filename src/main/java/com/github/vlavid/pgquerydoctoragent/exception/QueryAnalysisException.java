package com.github.vlavid.pgquerydoctoragent.exception;

/**
 * Excepción lanzada cuando falla el análisis de query
 */
public class QueryAnalysisException extends RuntimeException {

    public QueryAnalysisException(String message) {
        super(message);
    }

    public QueryAnalysisException(String message, Throwable cause) {
        super(message, cause);
    }
}
