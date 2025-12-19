package com.github.vlavid.pgquerydoctoragent.config;

import com.github.vlavid.pgquerydoctoragent.tools.ExplainAnalyzeTool;
import com.github.vlavid.pgquerydoctoragent.tools.GetSchemaTool;
import com.github.vlavid.pgquerydoctoragent.tools.ProposeMigrationTool;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Description;

import java.util.function.Function;

/**
 * Configuración de funciones para Spring AI
 */
@Configuration
public class FunctionConfig {

    @Bean
    @Description("Ejecuta EXPLAIN (ANALYZE, BUFFERS, FORMAT JSON) para analizar el plan de ejecución de una query SQL")
    public Function<ExplainAnalyzeTool.Request, String> explainAnalyze(ExplainAnalyzeTool tool) {
        return tool;
    }

    @Bean
    @Description("Obtiene el esquema completo de una tabla: columnas con tipos e índices existentes")
    public Function<GetSchemaTool.Request, String> getSchema(GetSchemaTool tool) {
        return tool;
    }

    @Bean
    @Description("Genera una migración Flyway con CREATE INDEX CONCURRENTLY para optimizar una tabla")
    public Function<ProposeMigrationTool.Request, String> proposeMigration(ProposeMigrationTool tool) {
        return tool;
    }
}
