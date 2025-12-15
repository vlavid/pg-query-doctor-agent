package com.github.vlavid.pgquerydoctoragent.tools;

import com.fasterxml.jackson.annotation.JsonProperty;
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
 * Tool 2: Obtiene el esquema de una tabla (columnas e índices)
 * Implementa mejores prácticas con validaciones
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class GetSchemaTool implements Function<GetSchemaTool.Request, String> {

    private final JdbcTemplate jdbcTemplate;
    private final ObjectMapper objectMapper;

    public record Request(@JsonProperty("tableName") String tableName) {
    }

    @Override
    @Transactional(readOnly = true)
    public String apply(Request request) {
        log.info("Getting schema for table: {}", request.tableName());

        try {
            String tableName = sanitizeTableName(request.tableName());

            // Obtener columnas
            String columnsQuery = """
                    SELECT
                        column_name,
                        data_type,
                        is_nullable
                    FROM information_schema.columns
                    WHERE table_name = ?
                    ORDER BY ordinal_position
                    """;

            List<Map<String, Object>> columns = jdbcTemplate.queryForList(columnsQuery, tableName);

            // Obtener índices
            String indexesQuery = """
                    SELECT
                        i.relname as index_name,
                        array_agg(a.attname ORDER BY array_position(ix.indkey, a.attnum)) as columns,
                        ix.indisunique as is_unique,
                        ix.indisprimary as is_primary
                    FROM pg_index ix
                    JOIN pg_class i ON i.oid = ix.indexrelid
                    JOIN pg_class t ON t.oid = ix.indrelid
                    JOIN pg_attribute a ON a.attrelid = t.oid AND a.attnum = ANY(ix.indkey)
                    WHERE t.relname = ?
                    GROUP BY i.relname, ix.indisunique, ix.indisprimary
                    """;

            List<Map<String, Object>> rawIndexes = jdbcTemplate.queryForList(indexesQuery, tableName);

            // Convertir arrays de PostgreSQL a listas simples
            List<Map<String, Object>> indexes = rawIndexes.stream()
                    .map(index -> {
                        Map<String, Object> cleanIndex = new java.util.HashMap<>(index);
                        Object cols = cleanIndex.get("columns");
                        if (cols != null && cols.getClass().getName().contains("PgArray")) {
                            try {
                                java.sql.Array sqlArray = (java.sql.Array) cols;
                                cleanIndex.put("columns", java.util.Arrays.asList((Object[]) sqlArray.getArray()));
                            } catch (Exception e) {
                                log.warn("Failed to convert array: {}", e.getMessage());
                            }
                        }
                        return cleanIndex;
                    })
                    .collect(java.util.stream.Collectors.toList());

            Map<String, Object> schema = Map.of(
                    "table", tableName,
                    "columns", columns,
                    "indexes", indexes);

            String jsonResult = objectMapper.writeValueAsString(schema);
            log.debug("Schema result: {}", jsonResult);
            return jsonResult;

        } catch (Exception e) {
            log.error("Error getting schema", e);
            return String.format("{\"error\": \"%s\"}", e.getMessage());
        }
    }

    /**
     * Valida y sanitiza el nombre de tabla
     */
    private String sanitizeTableName(String tableName) {
        if (tableName == null || tableName.isBlank()) {
            throw new InvalidSqlException("Table name cannot be empty");
        }

        // Sanitizar nombre de tabla (solo letras, números, guiones bajos y puntos para
        // schema.table)
        if (!tableName.matches("^[a-zA-Z_][a-zA-Z0-9_]*(\\.[a-zA-Z_][a-zA-Z0-9_]*)?$")) {
            throw new InvalidSqlException("Invalid table name format: " + tableName);
        }

        // Validar longitud máxima
        if (tableName.length() > 100) {
            throw new InvalidSqlException("Table name too long (max 100 characters)");
        }

        return tableName;
    }
}
