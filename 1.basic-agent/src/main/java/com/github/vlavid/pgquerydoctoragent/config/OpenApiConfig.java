package com.github.vlavid.pgquerydoctoragent.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Contact;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.info.License;
import io.swagger.v3.oas.models.servers.Server;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.List;

/**
 * Configuración de OpenAPI/Swagger
 */
@Configuration
public class OpenApiConfig {

    @Value("${server.port:8080}")
    private int serverPort;

    @Bean
    public OpenAPI customOpenAPI() {
        return new OpenAPI()
                .info(new Info()
                        .title("pg-query-doctor-agent API")
                        .version("0.1.0")
                        .description("""
                                AI Agent para análisis de queries PostgreSQL con EXPLAIN ANALYZE.

                                **Features:**
                                - Ejecuta EXPLAIN (ANALYZE, BUFFERS, FORMAT JSON)
                                - Detecta warnings (Seq Scan, Sort, Hash, etc.)
                                - Propone índices específicos
                                - Genera migraciones Flyway automáticamente
                                - Benchmarking antes/después

                                **Stack:** Spring Boot 3 + Spring AI + Ollama + PostgreSQL
                                """)
                        .contact(new Contact()
                                .name("GitHub")
                                .url("https://github.com/vlavid/pg-query-doctor-agent"))
                        .license(new License()
                                .name("MIT License")
                                .url("https://opensource.org/licenses/MIT")))
                .servers(List.of(
                        new Server()
                                .url("http://localhost:" + serverPort)
                                .description("Local server")));
    }
}
