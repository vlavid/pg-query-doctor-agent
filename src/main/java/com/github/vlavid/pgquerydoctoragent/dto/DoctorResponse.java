package com.github.vlavid.pgquerydoctoragent.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.util.List;
import java.util.Map;

/**
 * Response DTO completa para el endpoint /doctor
 */
public record DoctorResponse(
        ExplainResult explain,
        List<String> warnings,
        @JsonProperty("recommended_indexes") List<IndexRecommendation> recommendedIndexes,
        FlywayMigration flyway,
        Benchmark benchmark) {
    public record ExplainResult(
            @JsonProperty("summary_es") String summaryEs,
            @JsonProperty("plan_json") Map<String, Object> planJson) {
    }

    public record IndexRecommendation(
            String table,
            List<String> columns,
            String type,
            String reason) {
    }

    public record FlywayMigration(
            String version,
            String filename,
            @JsonProperty("migration_sql") String migrationSql) {
    }

    public record Benchmark(
            @JsonProperty("before_ms") Double beforeMs,
            @JsonProperty("after_ms") Double afterMs,
            String notes) {
    }
}
