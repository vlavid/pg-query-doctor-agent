package com.github.vlavid.deterministicagentsdk;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springaicommunity.agents.core.AgentRunner;
import org.springaicommunity.agents.core.LauncherSpec;
import org.springaicommunity.agents.core.Result;
import org.springaicommunity.agents.core.SetupContext;
import org.testcontainers.containers.PostgreSQLContainer;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.sql.ResultSet;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class PgQueryDoctorAgentRunner implements AgentRunner {

    private static final Logger log = LoggerFactory.getLogger(PgQueryDoctorAgentRunner.class);

    private static final String DEFAULT_MODEL = "gpt-5";
    private static final String POSTGRES_IMAGE = "postgres:16-alpine";
    private static final String REPORT_FILE = "report.md";
    private static final String AUDIT_FILE = "run.json";
    private static final Duration COPILOT_TIMEOUT = Duration.ofMinutes(5);

    @Override
    public Result run(SetupContext context, LauncherSpec spec) throws Exception {
        Map<String, Object> inputs = spec.inputs();

        String caseDir = asString(inputs.get("caseDir"));
        if (caseDir == null || caseDir.isBlank()) {
            return Result.fail("Missing required input: caseDir");
        }

        String model = asString(inputs.get("model"));
        if (model == null || model.isBlank()) {
            model = DEFAULT_MODEL;
        }

        String reportFile = asString(inputs.get("reportFile"));
        if (reportFile == null || reportFile.isBlank()) {
            reportFile = REPORT_FILE;
        }
        String auditFile = asString(inputs.get("auditFile"));
        if (auditFile == null || auditFile.isBlank()) {
            auditFile = AUDIT_FILE;
        }

        Path casePath = Path.of(caseDir).toAbsolutePath().normalize();
        if (!Files.exists(casePath) || !Files.isDirectory(casePath)) {
            return Result.fail("Case directory not found: " + casePath);
        }

        Path queryPath = casePath.resolve("query.sql");
        Path schemaPath = casePath.resolve("schema.sql");
        Path seedPath = casePath.resolve("seed.sql");

        if (!Files.exists(queryPath)) {
            return Result.fail("Missing case file: " + queryPath);
        }
        if (!Files.exists(schemaPath)) {
            return Result.fail("Missing case file: " + schemaPath);
        }

        String query = Files.readString(queryPath, StandardCharsets.UTF_8).trim();
        String schema = Files.readString(schemaPath, StandardCharsets.UTF_8);
        String seed = Files.exists(seedPath) ? Files.readString(seedPath, StandardCharsets.UTF_8) : "";

        Map<String, Object> auditTrail = new LinkedHashMap<>();
        auditTrail.put("agent", spec.agentSpec().id());
        auditTrail.put("model", model);
        auditTrail.put("case", casePath.toString());
        auditTrail.put("startedAt", LocalDateTime.now().format(DateTimeFormatter.ISO_LOCAL_DATE_TIME));
        auditTrail.put("steps", new ArrayList<>());

        Path workspace = spec.cwd().toAbsolutePath().normalize();
        Files.createDirectories(workspace);

        try (PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>(POSTGRES_IMAGE)) {
            addStep(auditTrail, "SANDBOX", "Starting Postgres sandbox", true, Map.of("image", POSTGRES_IMAGE));
            postgres.start();

            JdbcTemplate jdbc = new JdbcTemplate(new DriverManagerDataSource(
                    postgres.getJdbcUrl(), postgres.getUsername(), postgres.getPassword()));

            addStep(auditTrail, "SEED", "Applying schema.sql", true, Map.of("path", schemaPath.toString()));
            jdbc.execute(schema);

            if (!seed.isBlank()) {
                addStep(auditTrail, "SEED", "Applying seed.sql", true, Map.of("path", seedPath.toString()));
                jdbc.execute(seed);
            }

            addStep(auditTrail, "EXPLAIN", "Running EXPLAIN ANALYZE", true, null);
            String explain = jdbc.query("EXPLAIN ANALYZE " + query, (ResultSet rs) -> {
                StringBuilder sb = new StringBuilder();
                while (rs.next()) {
                    sb.append(rs.getString(1)).append('\n');
                }
                return sb.toString();
            });

            String copilotMarkdown = runCopilot(model, buildPrompt(query, explain));
            copilotMarkdown = normalizeCopilotMarkdown(copilotMarkdown);
            addStep(auditTrail, "ANALYZE", "Copilot analysis complete", true, Map.of("model", model));

            StringBuilder report = new StringBuilder();
            report.append("# Doctor Agents: Deterministic SQL Optimization (Copilot CLI)\n\n");
            report.append("## 1. Query\n\n```sql\n").append(query).append("\n```\n\n");
            report.append("## 2. EXPLAIN ANALYZE\n\n```\n").append(explain).append("```\n\n");
            report.append(copilotMarkdown).append("\n");

            Path reportPath = workspace.resolve(reportFile);
            Files.writeString(reportPath, report.toString(), StandardCharsets.UTF_8);

            auditTrail.put("finishedAt", LocalDateTime.now().format(DateTimeFormatter.ISO_LOCAL_DATE_TIME));
            Path auditPath = workspace.resolve(auditFile);
            writeAuditTrail(auditPath, auditTrail);

            return Result.ok("Wrote report.md and run.json", Map.of(
                    "report", reportPath.toString(),
                    "audit", auditPath.toString(),
                    "case", casePath.toString()));
        } catch (Exception e) {
            String error = e.getMessage() != null ? e.getMessage() : e.getClass().getName();
            log.warn("pg-query-doctor failed: {}", error, e);
            addStep(auditTrail, "ERROR", "Execution failed", false, Map.of("error", error));

            try {
                Path auditPath = workspace.resolve(auditFile);
                writeAuditTrail(auditPath, auditTrail);
            } catch (Exception ignored) {
                // Best-effort audit trail; do not mask original failure.
            }

            return Result.fail("Execution failed: " + error);
        }
    }

    private static String buildPrompt(String query, String explain) {
        return """
                You are a PostgreSQL Database Administrator expert.
                Analyze the following SQL query and its EXPLAIN ANALYZE output.

                Query:
                ```sql
                %s
                ```

                EXPLAIN ANALYZE Output:
                ```
                %s
                ```

                Task:
                1. Identify any performance issues (e.g., Sequential Scans on large tables).
                2. Recommend specific indexes to fix the issues. Provide the exact `CREATE INDEX` SQL command.
                3. Explain WHY the index will help.

                Output Format:
                Provide the response in Markdown.
                Use a section "## 3. Analysis" for the diagnosis.
                Use a section "## 4. Recommendations" for the solution.
                Wrap SQL commands in code blocks.
                """.formatted(query, explain);
    }

    private static String runCopilot(String model, String prompt) throws Exception {
        List<String> command = new ArrayList<>();
        command.add("copilot");
        command.add("--no-color");
        command.add("--model");
        command.add(model);
        command.add("-p");
        command.add(prompt);

        ProcessBuilder pb = new ProcessBuilder(command);
        pb.redirectErrorStream(true);

        Process p;
        try {
            p = pb.start();
        } catch (Exception e) {
            throw new IllegalStateException(
                    "No se pudo ejecutar 'copilot'. Asegúrate de tener instalado GitHub Copilot CLI y estar autenticado.",
                    e);
        }

        String output;
        boolean finished = p.waitFor(COPILOT_TIMEOUT.toMillis(), java.util.concurrent.TimeUnit.MILLISECONDS);
        if (!finished) {
            p.destroyForcibly();
            throw new IllegalStateException("Copilot CLI no respondió en " + COPILOT_TIMEOUT.toSeconds() + "s");
        }

        output = new String(p.getInputStream().readAllBytes(), StandardCharsets.UTF_8).trim();
        int code = p.exitValue();
        if (code != 0) {
            throw new IllegalStateException("Copilot CLI falló (exit=" + code + "):\n" + output);
        }
        return output;
    }

    private static String normalizeCopilotMarkdown(String raw) {
        if (raw == null) {
            return "";
        }

        // Strip the CLI footer (usage/duration/cost) when present.
        int footerStart = indexOfAny(raw, "\nTotal usage", "\nTotal duration", "\nUsage by model");
        String trimmed = footerStart >= 0 ? raw.substring(0, footerStart).trim() : raw.trim();

        // Copilot CLI sometimes prefixes bullets with a heavy dot (e.g., "● ")
        StringBuilder sb = new StringBuilder(trimmed.length());
        for (String line : trimmed.split("\\R", -1)) {
            if (line.startsWith("● ")) {
                sb.append(line.substring(2));
            } else {
                sb.append(line);
            }
            sb.append('\n');
        }
        return sb.toString().trim();
    }

    private static int indexOfAny(String s, String... needles) {
        int best = -1;
        for (String n : needles) {
            int idx = s.indexOf(n);
            if (idx >= 0 && (best < 0 || idx < best)) {
                best = idx;
            }
        }
        return best;
    }

    private static void writeAuditTrail(Path auditPath, Map<String, Object> auditTrail) throws Exception {
        ObjectMapper mapper = new ObjectMapper();
        mapper.enable(SerializationFeature.INDENT_OUTPUT);
        mapper.writeValue(auditPath.toFile(), auditTrail);
    }

    private static void addStep(Map<String, Object> auditTrail, String state, String description, boolean success,
            Object data) {
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> steps = (List<Map<String, Object>>) auditTrail.get("steps");

        Map<String, Object> step = new LinkedHashMap<>();
        step.put("state", state);
        step.put("description", description);
        step.put("success", success);
        step.put("timestamp", LocalDateTime.now().format(DateTimeFormatter.ISO_LOCAL_DATE_TIME));
        if (data != null) {
            step.put("data", data);
        }
        steps.add(step);
    }

    private static String asString(Object v) {
        return v == null ? null : String.valueOf(v);
    }
}
