package com.github.vlavid.pgquerydoctoragent.controller;

import com.github.vlavid.pgquerydoctoragent.dto.DoctorRequest;
import com.github.vlavid.pgquerydoctoragent.dto.DoctorResponse;
import com.github.vlavid.pgquerydoctoragent.service.QueryDoctorService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

/**
 * REST Controller para análisis de queries SQL con mejores prácticas de Spring
 */
@Slf4j
@RestController
@RequestMapping("/api/v1/doctor")
@RequiredArgsConstructor
@Validated
@Tag(name = "Query Doctor", description = "API para análisis y optimización de queries SQL")
public class DoctorController {

    private final QueryDoctorService queryDoctorService;

    @PostMapping(consumes = MediaType.APPLICATION_JSON_VALUE, produces = MediaType.APPLICATION_JSON_VALUE)
    @Operation(summary = "Analizar query SQL", description = "Ejecuta EXPLAIN ANALYZE y proporciona recomendaciones de optimización", responses = {
            @ApiResponse(responseCode = "200", description = "Análisis completado exitosamente", content = @Content(schema = @Schema(implementation = DoctorResponse.class))),
            @ApiResponse(responseCode = "400", description = "SQL inválido o validación fallida"),
            @ApiResponse(responseCode = "500", description = "Error interno del servidor")
    })
    public ResponseEntity<DoctorResponse> analyzeQuery(@Valid @RequestBody DoctorRequest request) {
        log.info("Received query analysis request for SQL starting with: {}",
                request.sql().substring(0, Math.min(50, request.sql().length())));

        DoctorResponse response = queryDoctorService.analyzeQuery(request.sql());

        log.info("Query analysis completed successfully with {} warnings and {} index recommendations",
                response.warnings().size(),
                response.recommendedIndexes().size());

        return ResponseEntity.ok(response);
    }

    @GetMapping("/health")
    @Operation(summary = "Health check", description = "Verifica que el servicio esté funcionando")
    public ResponseEntity<HealthResponse> health() {
        return ResponseEntity.ok(new HealthResponse("UP", "pg-query-doctor-agent is running"));
    }

    /**
     * DTO para respuesta de health check
     */
    public record HealthResponse(String status, String message) {
    }
}
