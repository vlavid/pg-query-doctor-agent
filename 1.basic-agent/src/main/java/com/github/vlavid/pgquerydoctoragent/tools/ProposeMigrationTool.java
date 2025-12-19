package com.github.vlavid.pgquerydoctoragent.tools;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

/**
 * Tool 3: Genera una migración Flyway para crear un índice
 * Implementa mejores prácticas con validaciones
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class ProposeMigrationTool implements Function<ProposeMigrationTool.Request, String> {

    private final JdbcTemplate jdbcTemplate;
    private final ObjectMapper objectMapper;

    @Getter
    public static class Request {
        private final String tableName;
        private final List<String> columns;
        private final String indexType;
        private final String reason;

        @JsonCreator
        public Request(
                @JsonProperty("tableName") String tableName,
                @JsonProperty("columns") Object columns,
                @JsonProperty("indexType") String indexType,
                @JsonProperty("reason") String reason) {
            this.tableName = tableName;
            this.indexType = indexType;
            this.reason = reason;

            // Manejar columns como String o List
            List<String> parsedColumns;
            if (columns instanceof String) {
                String columnsStr = (String) columns;
                try {
                    // Intentar primero parsear como JSON válido ["col1", "col2"]
                    parsedColumns = new ObjectMapper().readValue(columnsStr, new TypeReference<List<String>>() {
                    });
                } catch (Exception e) {
                    // Si falla, intentar parsear notación Python/JS ['col1', 'col2']
                    if (columnsStr.startsWith("[") && columnsStr.endsWith("]")) {
                        String cleaned = columnsStr.substring(1, columnsStr.length() - 1)
                                .replaceAll("'", "\""); // Reemplazar comillas simples por dobles
                        try {
                            parsedColumns = new ObjectMapper().readValue("[" + cleaned + "]",
                                    new TypeReference<List<String>>() {
                                    });
                        } catch (Exception e2) {
                            log.warn("Failed to parse columns array notation, using as single column: {}", columns);
                            parsedColumns = List.of(columnsStr);
                        }
                    } else {
                        log.warn("Failed to parse columns string, using as single column: {}", columns);
                        parsedColumns = List.of(columnsStr);
                    }
                }
            } else if (columns instanceof List) {
                parsedColumns = (List<String>) columns;
            } else {
                parsedColumns = new ArrayList<>();
            }
            this.columns = parsedColumns;
        }
    }

    @Override
    public String apply(Request request) {
        log.info("Proposing migration for index on {}.{}", request.getTableName(), request.getColumns());

        try {
            // Generar número de versión
            String version = generateVersion();

            // Generar nombre del índice
            String indexName = generateIndexName(request.getTableName(), request.getColumns());

            // Generar SQL de la migración
            String migrationSql = generateMigrationSql(
                    indexName,
                    request.getTableName(),
                    request.getColumns(),
                    request.getIndexType());

            // Generar nombre del archivo
            String filename = String.format(
                    "%s__add_index_%s.sql",
                    version,
                    indexName);

            Map<String, Object> result = Map.of(
                    "version", version,
                    "filename", filename,
                    "migration_sql", migrationSql,
                    "reason", request.getReason() != null ? request.getReason() : "Performance optimization");

            String jsonResult = objectMapper.writeValueAsString(result);
            log.debug("Migration proposal: {}", jsonResult);
            return jsonResult;

        } catch (Exception e) {
            log.error("Error proposing migration", e);
            return String.format("{\"error\": \"%s\"}", e.getMessage());
        }
    }

    private String generateVersion() {
        // Obtener la última versión de Flyway
        try {
            Integer maxVersion = jdbcTemplate.queryForObject(
                    "SELECT COALESCE(MAX(CAST(SUBSTRING(version FROM '^[0-9]+') AS INTEGER)), 0) " +
                            "FROM flyway_schema_history WHERE version ~ '^[0-9]+'",
                    Integer.class);
            return String.format("V%03d", maxVersion + 1);
        } catch (Exception e) {
            log.warn("Could not get last Flyway version, using V999", e);
            return "V999";
        }
    }

    private String generateIndexName(String tableName, List<String> columns) {
        String columnsPart = String.join("_", columns);
        return String.format("idx_%s_%s", tableName, columnsPart)
                .toLowerCase()
                .replaceAll("[^a-z0-9_]", "");
    }

    private String generateMigrationSql(String indexName, String tableName,
            List<String> columns, String indexType) {
        String columnsList = String.join(", ", columns);
        String type = indexType != null ? indexType.toUpperCase() : "BTREE";

        // Usar CREATE INDEX CONCURRENTLY para no bloquear la tabla
        return String.format(
                """
                        -- Generated by pg-query-doctor-agent
                        -- Date: %s
                        -- Reason: Performance optimization based on EXPLAIN ANALYZE

                        CREATE INDEX CONCURRENTLY IF NOT EXISTS %s
                        ON %s USING %s (%s);

                        -- To rollback:
                        -- DROP INDEX IF EXISTS %s;
                        """,
                LocalDateTime.now().format(DateTimeFormatter.ISO_LOCAL_DATE_TIME),
                indexName,
                tableName,
                type,
                columnsList,
                indexName);
    }
}
