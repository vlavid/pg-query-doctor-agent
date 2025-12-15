package com.github.vlavid.pgquerydoctoragent;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * Aplicación principal de pg-query-doctor-agent
 * 
 * AI Agent para análisis de queries PostgreSQL con:
 * - EXPLAIN ANALYZE automático
 * - Detección de warnings (Seq Scan, filtros caros, etc.)
 * - Recomendación de índices
 * - Generación automática de migraciones Flyway
 * - Micro-benchmarking antes/después
 */
@SpringBootApplication
public class PgQueryDoctorAgentApplication {

    public static void main(String[] args) {
        SpringApplication.run(PgQueryDoctorAgentApplication.class, args);
    }
}
