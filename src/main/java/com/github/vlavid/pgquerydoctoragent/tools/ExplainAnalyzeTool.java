package com.github.vlavid.pgquerydoctoragent.tools;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.github.vlavid.pgquerydoctoragent.exception.InvalidSqlException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;
import java.util.function.Function;

/**
 * Tool 1: Ejecuta EXPLAIN (ANALYZE, BUFFERS, FORMAT JSON) en PostgreSQL
 * Implementa mejores prácticas con validaciones y manejo de errores
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class ExplainAnalyzeTool implements Function<ExplainAnalyzeTool.Request, String> {

    private final JdbcTemplate jdbcTemplate;
    private final ObjectMapper objectMapper;

    public record Request(@JsonProperty("sql") String sql) {
    }

    @Override
    @Transactional(readOnly = true, timeout = 5)
    public String apply(Request request) {
        log.info("Executing EXPLAIN ANALYZE for SQL: {}",
                request.sql().substring(0, Math.min(50, request.sql().length())));

        try {
            // Sanitizar SQL (validación robusta)
            String sanitized = sanitizeAndValidateSql(request.sql());

            // Ejecutar EXPLAIN (ANALYZE, BUFFERS, FORMAT JSON)
            String explainQuery = "EXPLAIN (ANALYZE true, BUFFERS true, FORMAT JSON) " + sanitized;

            List<Map<String, Object>> result = jdbcTemplate.query(
                    explainQuery,
                    (rs, rowNum) -> {
                        try {
                            String json = rs.getString(1);
                            return objectMapper.readValue(json, Map.class);
                        } catch (JsonProcessingException e) {
                            throw new RuntimeException("Failed to parse EXPLAIN JSON", e);
                        }
                    });

            // Convertir a JSON string para el LLM
            String jsonResult = objectMapper.writeValueAsString(result);
            log.debug("EXPLAIN result: {}", jsonResult);
            return jsonResult;

        } catch (Exception e) {
            log.error("Error executing EXPLAIN ANALYZE", e);
            return String.format("{\"error\": \"%s\"}", e.getMessage());
        }
    }

    /**
     * Sanitiza y valida el SQL antes de ejecutarlo
     * Implementa múltiples capas de seguridad
     */
    private String sanitizeAndValidateSql(String sql) {
        if (sql == null || sql.isBlank()) {
            throw new InvalidSqlException("SQL query cannot be empty");
        }

        // Validar que sea SELECT o WITH (CTEs)
        String trimmed = sql.trim().toUpperCase();
        if (!trimmed.startsWith("SELECT") && !trimmed.startsWith("WITH")) {
            throw new InvalidSqlException("Only SELECT or WITH (CTE) queries are allowed");
        }

        // Lista completa de keywords peligrosos
        String[] dangerous = {
                "DROP", "DELETE", "UPDATE", "INSERT", "TRUNCATE", "ALTER",
                "CREATE", "GRANT", "REVOKE", "EXEC", "EXECUTE", "CALL",
                "COPY", "VACUUM", "ANALYZE", "CLUSTER", "COMMENT", "LOCK"
        };

        for (String keyword : dangerous) {
            // Usar regex para buscar palabras completas (no partes de otras palabras)
            if (trimmed.matches(".*\\b" + keyword + "\\b.*")) {
                throw new InvalidSqlException("Dangerous SQL keyword detected: " + keyword);
            }
        }

        // Validar longitud máxima
        if (sql.length() > 10000) {
            throw new InvalidSqlException("SQL query too long (max 10000 characters)");
        }

        return sql.trim();
    }
}
