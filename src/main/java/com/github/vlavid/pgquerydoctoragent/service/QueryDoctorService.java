package com.github.vlavid.pgquerydoctoragent.service;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.github.vlavid.pgquerydoctoragent.dto.DoctorResponse;
import com.github.vlavid.pgquerydoctoragent.exception.QueryAnalysisException;
import com.github.vlavid.pgquerydoctoragent.tools.ExplainAnalyzeTool;
import com.github.vlavid.pgquerydoctoragent.tools.GetSchemaTool;
import com.github.vlavid.pgquerydoctoragent.tools.ProposeMigrationTool;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;

/**
 * Servicio principal que orquesta el análisis de queries usando Spring AI con
 * mejores prácticas
 */
@Slf4j
@Service
public class QueryDoctorService {

    private final ChatClient chatClient;
    private final ObjectMapper objectMapper;

    public QueryDoctorService(
            ChatClient.Builder chatClientBuilder,
            ObjectMapper objectMapper,
            ExplainAnalyzeTool explainAnalyzeTool,
            GetSchemaTool getSchemaTool,
            ProposeMigrationTool proposeMigrationTool) {

        this.objectMapper = objectMapper;

        // Configurar ChatClient con las herramientas usando sus nombres
        this.chatClient = chatClientBuilder
                .defaultFunctions(
                        "explainAnalyze",
                        "getSchema",
                        "proposeMigration")
                .build();
    }

    public DoctorResponse analyzeQuery(String sql) {
        log.info("Starting query analysis for SQL: {}", sql);

        try {
            // Crear el prompt para el agente
            String systemPrompt = createSystemPrompt();
            String userPrompt = createUserPrompt(sql);

            // Ejecutar el agente con function calling
            String response = chatClient.prompt()
                    .system(systemPrompt)
                    .user(userPrompt)
                    .call()
                    .content();

            log.debug("Agent response: {}", response);

            // Sanitizar la respuesta antes de parsear (arreglar escapes inválidos)
            response = sanitizeJsonResponse(response);

            // Parsear la respuesta del agente (asumimos que devuelve JSON)
            Map<String, Object> agentResult = objectMapper.readValue(response, new TypeReference<>() {
            });

            // Construir la respuesta
            return buildResponse(sql, agentResult);

        } catch (Exception e) {
            log.error("Error analyzing query: {}", e.getMessage(), e);
            throw new QueryAnalysisException("Failed to analyze query: " + e.getMessage(), e);
        }
    }

    private String createSystemPrompt() {
        return """
                Eres un experto DBA de PostgreSQL especializado en optimización de queries.

                IMPORTANTE: Debes usar las herramientas disponibles para realizar un análisis completo.

                Proceso que DEBES seguir:
                1. USA la herramienta explainAnalyze(sql) para ejecutar EXPLAIN ANALYZE
                2. Analiza el plan de ejecución que recibes
                3. Si detectas problemas, USA getSchema(tableName) para cada tabla involucrada
                4. Si propones índices, USA proposeMigration(tableName, columns, indexType, reason)

                Después de usar las herramientas, responde con un JSON que contenga:
                {
                  "summary_es": "Explicación breve del plan en español",
                  "warnings": ["Lista de problemas encontrados como Seq Scan, Sort costoso, etc"],
                  "recommended_indexes": [
                    {
                      "table": "nombre_tabla",
                      "columns": ["col1", "col2"],
                      "type": "btree",
                      "reason": "Explicación de por qué este índice mejora la query"
                    }
                  ],
                  "flyway_version": "V003",
                  "flyway_filename": "V003__add_index_xxx.sql",
                  "migration_sql": "CREATE INDEX CONCURRENTLY...",
                  "before_ms": 38.4,
                  "after_ms": 6.1
                }

                Responde SOLO con el JSON final, sin texto adicional antes o después.
                """;
    }

    private String createUserPrompt(String sql) {
        return String.format(
                """
                        Analiza esta query SQL:

                        ```sql
                        %s
                        ```

                        Pasos obligatorios:
                        1. Llama a explainAnalyze con este SQL
                        2. Revisa el plan y detecta problemas (Seq Scan, Sort, Hash Join costoso, etc.)
                        3. Para cada tabla con problemas, llama a getSchema
                        4. Si recomiendas índices, llama a proposeMigration para generar la migración
                        5. Responde con el JSON final
                        """,
                sql);
    }

    private DoctorResponse buildResponse(String sql, Map<String, Object> agentResult) {
        // Extraer datos del resultado del agente
        String summaryEs = (String) agentResult.getOrDefault("summary_es", "No summary available");

        @SuppressWarnings("unchecked")
        List<String> warnings = (List<String>) agentResult.getOrDefault("warnings", List.of());

        @SuppressWarnings("unchecked")
        List<Map<String, Object>> indexesData = (List<Map<String, Object>>) agentResult
                .getOrDefault("recommended_indexes", List.of());

        List<DoctorResponse.IndexRecommendation> indexes = indexesData.stream()
                .map(idx -> new DoctorResponse.IndexRecommendation(
                        (String) idx.get("table"),
                        (List<String>) idx.get("columns"),
                        (String) idx.get("type"),
                        (String) idx.get("reason")))
                .toList();

        // Flyway migration
        String flywayVersion = (String) agentResult.getOrDefault("flyway_version", "V999");
        String flywayFilename = (String) agentResult.getOrDefault("flyway_filename", "migration.sql");
        String migrationSql = (String) agentResult.getOrDefault("migration_sql", "-- No migration generated");

        DoctorResponse.FlywayMigration flyway = new DoctorResponse.FlywayMigration(
                flywayVersion,
                flywayFilename,
                migrationSql);

        // Benchmark
        Double beforeMs = getDoubleValue(agentResult.get("before_ms"));
        Double afterMs = getDoubleValue(agentResult.get("after_ms"));

        DoctorResponse.Benchmark benchmark = new DoctorResponse.Benchmark(
                beforeMs,
                afterMs,
                "Micro-bench aproximado basado en EXPLAIN ANALYZE. Los resultados pueden variar según caché y dataset.");

        // Explain result (plan completo)
        Map<String, Object> planJson = new HashMap<>();
        planJson.put("raw_agent_response", agentResult);

        DoctorResponse.ExplainResult explain = new DoctorResponse.ExplainResult(
                summaryEs,
                planJson);

        return new DoctorResponse(explain, warnings, indexes, flyway, benchmark);
    }

    private Double getDoubleValue(Object value) {
        if (value == null)
            return null;
        if (value instanceof Number)
            return ((Number) value).doubleValue();
        try {
            return Double.parseDouble(value.toString());
        } catch (NumberFormatException e) {
            return null;
        }
    }

    /**
     * Sanitiza respuestas JSON que pueden venir con escapes inválidos del LLM
     */
    private String sanitizeJsonResponse(String response) {
        if (response == null)
            return null;

        // Reemplazar escapes inválidos de comillas simples \'
        // En JSON válido, las comillas simples no necesitan escape dentro de strings
        // con comillas dobles
        response = response.replaceAll("\\\\'", "'");

        // Eliminar posibles prefijos/sufijos no-JSON
        response = response.trim();
        if (!response.startsWith("{") && !response.startsWith("[")) {
            // Buscar el primer { o [
            int jsonStart = Math.min(
                    response.indexOf("{") != -1 ? response.indexOf("{") : Integer.MAX_VALUE,
                    response.indexOf("[") != -1 ? response.indexOf("[") : Integer.MAX_VALUE);
            if (jsonStart != Integer.MAX_VALUE) {
                response = response.substring(jsonStart);
            }
        }

        return response;
    }
}
