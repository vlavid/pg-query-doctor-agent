package com.github.vlavid.pgquerydoctoragent.controller;

import com.github.vlavid.pgquerydoctoragent.dto.DoctorRequest;
import com.github.vlavid.pgquerydoctoragent.dto.DoctorResponse;
import com.github.vlavid.pgquerydoctoragent.service.QueryDoctorService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;
import java.util.Map;

import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * Tests básicos para el DoctorController
 */
@WebMvcTest(DoctorController.class)
class DoctorControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private QueryDoctorService queryDoctorService;

    @Test
    void healthEndpoint_ReturnsOk() throws Exception {
        mockMvc.perform(get("/doctor/health"))
                .andExpect(status().isOk())
                .andExpect(content().string("pg-query-doctor-agent is running"));
    }

    @Test
    void analyzeQuery_WithValidSql_ReturnsResponse() throws Exception {
        // Given
        DoctorResponse mockResponse = createMockResponse();
        when(queryDoctorService.analyzeQuery(anyString())).thenReturn(mockResponse);

        String requestJson = """
                {
                    "sql": "SELECT * FROM orders WHERE user_id = 1"
                }
                """;

        // When & Then
        mockMvc.perform(post("/doctor")
                .contentType(MediaType.APPLICATION_JSON)
                .content(requestJson))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.explain.summary_es").exists())
                .andExpect(jsonPath("$.warnings").isArray())
                .andExpect(jsonPath("$.recommended_indexes").isArray())
                .andExpect(jsonPath("$.flyway.migration_sql").exists());
    }

    @Test
    void analyzeQuery_WithEmptySql_ReturnsBadRequest() throws Exception {
        String requestJson = """
                {
                    "sql": ""
                }
                """;

        mockMvc.perform(post("/doctor")
                .contentType(MediaType.APPLICATION_JSON)
                .content(requestJson))
                .andExpect(status().isBadRequest());
    }

    @Test
    void analyzeQuery_WithoutSql_ReturnsBadRequest() throws Exception {
        String requestJson = "{}";

        mockMvc.perform(post("/doctor")
                .contentType(MediaType.APPLICATION_JSON)
                .content(requestJson))
                .andExpect(status().isBadRequest());
    }

    private DoctorResponse createMockResponse() {
        return new DoctorResponse(
                new DoctorResponse.ExplainResult(
                        "Query usa Seq Scan en orders",
                        Map.of("cost", 25.5)),
                List.of("Seq Scan on orders"),
                List.of(
                        new DoctorResponse.IndexRecommendation(
                                "orders",
                                List.of("user_id", "created_at"),
                                "btree",
                                "Para filtrar por user_id y ordenar")),
                new DoctorResponse.FlywayMigration(
                        "V003",
                        "V003__add_index_orders.sql",
                        "CREATE INDEX CONCURRENTLY..."),
                new DoctorResponse.Benchmark(
                        38.4,
                        6.1,
                        "Micro-bench aproximado"));
    }
}
