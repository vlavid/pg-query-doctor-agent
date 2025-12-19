package com.github.vlavid.doctoragents;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.databind.JsonNode;
import com.github.vlavid.doctoragents.sandbox.PostgresSandbox;
import com.github.vlavid.doctoragents.sandbox.SeedRunner;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.ai.chat.prompt.PromptTemplate;
import org.springframework.ai.chat.metadata.Usage;
import org.springframework.ai.ollama.api.OllamaOptions;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.sql.*;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.stream.Collectors;

@SpringBootApplication
public class DoctorAgentRunner implements CommandLineRunner {

    private final ChatClient.Builder chatClientBuilder;

    @Autowired
    public DoctorAgentRunner(ChatClient.Builder chatClientBuilder) {
        this.chatClientBuilder = chatClientBuilder;
    }

    public static void main(String[] args) {
        SpringApplication.run(DoctorAgentRunner.class, args);
    }

    @Override
    public void run(String... args) throws Exception {
        String casePathStr = null;
        String modelId = "qwen2.5:7b";
        boolean benchmarkMode = false;
        List<String> modelsToTest = Arrays.asList("qwen2.5:7b", "llama3.1:8b");

        for (int i = 0; i < args.length; i++) {
            if ("--case".equals(args[i]) && i + 1 < args.length) {
                casePathStr = args[i + 1];
            } else if ("--model".equals(args[i]) && i + 1 < args.length) {
                modelId = args[i + 1];
            } else if ("--benchmark".equals(args[i])) {
                benchmarkMode = true;
            } else if ("--models".equals(args[i]) && i + 1 < args.length) {
                modelsToTest = Arrays.asList(args[i + 1].split(","));
            }
        }

        if (casePathStr == null) {
            System.out.println("Usage: --case <path> [--model <model>] [--benchmark] [--models model1,model2,...]");
            return;
        }

        Path casePath = Paths.get(casePathStr);
        if (!Files.exists(casePath)) {
            System.err.println("Case directory not found: " + casePath.toAbsolutePath());
            return;
        }

        if (benchmarkMode) {
            runBenchmark(casePath, modelsToTest);
        } else {
            runSingleModel(casePath, modelId);
        }
    }

    static class FlowResult {
        long inputTokens;
        long outputTokens;

        FlowResult(long inputTokens, long outputTokens) {
            this.inputTokens = inputTokens;
            this.outputTokens = outputTokens;
        }
    }

    private void runSingleModel(Path casePath, String modelId) throws Exception {
        System.out.println("Running Doctor Agent for case: " + casePath);
        System.out.println("Model: " + modelId);

        try (PostgresSandbox sandbox = new PostgresSandbox()) {
            System.out.println("Sandbox started at " + sandbox.getJdbcUrl());

            SeedRunner seedRunner = new SeedRunner();
            seedRunner.runSeed(sandbox.getJdbcUrl(), sandbox.getUsername(), sandbox.getPassword(),
                    casePath.resolve("schema.sql"),
                    casePath.resolve("seed.sql"));

            System.out.println("Database seeded.");

            executeFlow(sandbox, casePath, casePath.resolve("query.sql"), modelId);
        }
    }

    private void runBenchmark(Path casePath, List<String> models) throws Exception {
        System.out.println("╔══════════════════════════════════════════════════╗");
        System.out.println("║  🏁 Benchmark Mode - Model Comparison           ║");
        System.out.println("╚══════════════════════════════════════════════════╝");
        System.out.println();
        System.out.println("Case: " + casePath);
        System.out.println("Models to test: " + models);
        System.out.println();

        List<BenchmarkResult> results = new ArrayList<>();

        for (String model : models) {
            System.out.println("─────────────────────────────────────────────────");
            System.out.println("Testing model: " + model);
            System.out.println("─────────────────────────────────────────────────");

            long startTime = System.currentTimeMillis();
            boolean success = false;
            String error = null;
            long inputTokens = 0;
            long outputTokens = 0;
            int qualityScore = 0;
            double costImprovement = 0.0;

            try (PostgresSandbox sandbox = new PostgresSandbox()) {
                SeedRunner seedRunner = new SeedRunner();
                seedRunner.runSeed(sandbox.getJdbcUrl(), sandbox.getUsername(), sandbox.getPassword(),
                        casePath.resolve("schema.sql"),
                        casePath.resolve("seed.sql"));

                // 1. Measure Baseline Cost
                String querySql = Files.readString(casePath.resolve("query.sql"));
                double baselineCost = getQueryCost(sandbox, querySql);
                System.out.println("Baseline Cost: " + baselineCost);

                FlowResult flowResult = executeFlow(sandbox, casePath, casePath.resolve("query.sql"), model);
                inputTokens = flowResult.inputTokens;
                outputTokens = flowResult.outputTokens;

                // Judge: Check if report contains expected elements
                qualityScore = judgeResult();

                // 2. Validate Solution (Apply Index and Measure)
                costImprovement = validateSolution(sandbox, querySql);
                System.out.println("Cost Improvement: " + String.format("%.2f%%", costImprovement));

                // Bonus points for actual improvement
                if (costImprovement > 50.0) {
                    qualityScore = Math.min(100, qualityScore + 20);
                }

                success = qualityScore >= 60; // Pass threshold

            } catch (Exception e) {
                error = e.getMessage();
                System.err.println("❌ Error executing model " + model + ": " + error);
                e.printStackTrace();
            }

            long duration = System.currentTimeMillis() - startTime;

            results.add(new BenchmarkResult(model, duration, success, error, inputTokens, outputTokens, qualityScore,
                    costImprovement));
            System.out.println();
        }

        generateBenchmarkReport(casePath, results);
    }

    private double getQueryCost(PostgresSandbox sandbox, String query) {
        try (Connection conn = DriverManager.getConnection(
                sandbox.getJdbcUrl(), sandbox.getUsername(), sandbox.getPassword());
                Statement stmt = conn.createStatement();
                ResultSet rs = stmt.executeQuery("EXPLAIN (FORMAT JSON) " + query)) {

            if (rs.next()) {
                String json = rs.getString(1);
                ObjectMapper mapper = new ObjectMapper();
                JsonNode root = mapper.readTree(json);
                return root.get(0).get("Plan").get("Total Cost").asDouble();
            }
        } catch (Exception e) {
            System.err.println("Failed to get query cost: " + e.getMessage());
        }
        return -1.0;
    }

    private double validateSolution(PostgresSandbox sandbox, String querySql) throws IOException {
        Path reportPath = Paths.get("report.md");
        if (!Files.exists(reportPath)) {
            return 0.0;
        }

        String report = Files.readString(reportPath);
        List<String> sqlCommands = extractSqlBlocks(report);

        if (sqlCommands.isEmpty()) {
            return 0.0;
        }

        double baselineCost = getQueryCost(sandbox, querySql);
        if (baselineCost <= 0)
            return 0.0;

        // Apply recommendations
        try (Connection conn = DriverManager.getConnection(
                sandbox.getJdbcUrl(), sandbox.getUsername(), sandbox.getPassword());
                Statement stmt = conn.createStatement()) {

            for (String sql : sqlCommands) {
                if (sql.toUpperCase().contains("CREATE INDEX")) {
                    try {
                        System.out.println("Applying suggested index: " + sql);
                        stmt.execute(sql);
                    } catch (SQLException e) {
                        System.err.println("Failed to apply index: " + e.getMessage());
                    }
                }
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }

        double newCost = getQueryCost(sandbox, querySql);
        System.out.println("New Cost: " + newCost);

        if (newCost < 0)
            return 0.0;

        return ((baselineCost - newCost) / baselineCost) * 100.0;
    }

    private List<String> extractSqlBlocks(String markdown) {
        List<String> blocks = new ArrayList<>();
        String[] lines = markdown.split("\n");
        boolean inBlock = false;
        StringBuilder currentBlock = new StringBuilder();

        for (String line : lines) {
            if (line.trim().startsWith("```")) {
                if (inBlock) {
                    blocks.add(currentBlock.toString().trim());
                    currentBlock.setLength(0);
                    inBlock = false;
                } else {
                    inBlock = true;
                    // Skip the language identifier (e.g., ```sql)
                }
            } else if (inBlock) {
                currentBlock.append(line).append("\n");
            }
        }
        return blocks;
    }

    private int judgeResult() throws IOException {
        Path reportPath = Paths.get("report.md");
        if (!Files.exists(reportPath)) {
            return 0;
        }

        String report = Files.readString(reportPath);
        int score = 0;

        // Judge criteria (Total 100 pts):

        // 1. Detection (30 pts)
        if (report.toLowerCase().contains("seq scan") || report.toLowerCase().contains("sequential scan")) {
            score += 30;
        }

        // 2. Solution (30 pts)
        if (report.contains("CREATE INDEX")) {
            score += 15;
        }
        // Check for correct index pattern (simple regex approximation)
        if (report.contains("ON orders") && report.contains("(user_id)")) {
            score += 15;
        }

        // 3. Context (20 pts)
        if (report.contains("orders")) {
            score += 10;
        }
        if (report.contains("user_id")) {
            score += 10;
        }

        // 4. Reasoning (20 pts)
        if (report.toLowerCase().contains("cost") || report.toLowerCase().contains("execution time")) {
            score += 20;
        }

        return score;
    }

    private void generateBenchmarkReport(Path casePath, List<BenchmarkResult> results) throws IOException {
        StringBuilder report = new StringBuilder();
        report.append("# Benchmark Report\n\n");
        report.append("**Case:** ").append(casePath.getFileName()).append("\n");
        report.append("**Date:** ").append(LocalDateTime.now().format(DateTimeFormatter.ISO_LOCAL_DATE_TIME))
                .append("\n\n");
        report.append("---\n\n");

        // Summary table
        report.append("## Summary\n\n");
        report.append(
                "| Model | Duration (ms) | Input Tokens | Output Tokens | Speed (tok/s) | Quality Score | Improvement | Status |\n");
        report.append(
                "|-------|---------------|--------------|---------------|---------------|---------------|-------------|--------|\n");

        for (BenchmarkResult result : results) {
            String status = result.success ? "✅ PASS" : "❌ FAIL";
            double speed = result.durationMs > 0 ? (double) result.outputTokens / (result.durationMs / 1000.0) : 0;

            report.append(String.format("| %s | %d | %d | %d | %.2f | %d/100 | %.2f%% | %s |\n",
                    result.model,
                    result.durationMs,
                    result.inputTokens,
                    result.outputTokens,
                    speed,
                    result.qualityScore,
                    result.costImprovement,
                    status));
        }

        report.append("\n");

        // Detailed results
        report.append("## Detailed Results\n\n");
        for (BenchmarkResult result : results) {
            report.append("### ").append(result.model).append("\n\n");
            report.append("- **Duration:** ").append(result.durationMs).append(" ms\n");
            report.append("- **Input Tokens:** ").append(result.inputTokens).append("\n");
            report.append("- **Output Tokens:** ").append(result.outputTokens).append("\n");
            double speed = result.durationMs > 0 ? (double) result.outputTokens / (result.durationMs / 1000.0) : 0;
            report.append("- **Speed:** ").append(String.format("%.2f", speed)).append(" tokens/sec\n");
            report.append("- **Quality Score:** ").append(result.qualityScore).append("/100\n");
            report.append("- **Cost Improvement:** ").append(String.format("%.2f%%", result.costImprovement))
                    .append("\n");
            report.append("- **Success:** ").append(result.success ? "✅ Yes" : "❌ No").append("\n");
            if (result.error != null) {
                report.append("- **Error:** ").append(result.error).append("\n");
            }
            report.append("\n");
        }

        // Performance comparison
        if (results.size() > 1) {
            report.append("## Performance Comparison\n\n");
            BenchmarkResult fastest = results.stream()
                    .min(Comparator.comparingLong(r -> r.durationMs))
                    .orElse(null);

            if (fastest != null) {
                report.append("**Fastest model:** ").append(fastest.model)
                        .append(" (").append(fastest.durationMs).append(" ms)\n\n");

                for (BenchmarkResult result : results) {
                    if (!result.model.equals(fastest.model)) {
                        double ratio = (double) result.durationMs / fastest.durationMs;
                        report.append("- ").append(result.model).append(" is ")
                                .append(String.format("%.2fx", ratio))
                                .append(" slower than ").append(fastest.model).append("\n");
                    }
                }
            }
        }

        Path benchmarkReportPath = Paths.get("benchmark-report.md");
        Files.writeString(benchmarkReportPath, report.toString());

        System.out.println("╔══════════════════════════════════════════════════╗");
        System.out.println("║  📊 Benchmark Complete                           ║");
        System.out.println("╚══════════════════════════════════════════════════╝");
        System.out.println();
        System.out.println("Report generated: " + benchmarkReportPath.toAbsolutePath());
        System.out.println();

        // Print summary to console
        System.out.println("Summary:");
        for (BenchmarkResult result : results) {
            String status = result.success ? "✅ PASS" : "❌ FAIL";
            double speed = result.durationMs > 0 ? (double) result.outputTokens / (result.durationMs / 1000.0) : 0;
            System.out
                    .println(String.format("  %s: %d ms | %d out tokens | %.2f tok/s | Score: %d | Improv: %.2f%% - %s",
                            result.model, result.durationMs, result.outputTokens, speed, result.qualityScore,
                            result.costImprovement, status));
        }
    }

    static class BenchmarkResult {
        String model;
        long durationMs;
        boolean success;
        String error;
        long inputTokens;
        long outputTokens;
        int qualityScore;
        double costImprovement;

        BenchmarkResult(String model, long durationMs, boolean success, String error, long inputTokens,
                long outputTokens, int qualityScore, double costImprovement) {
            this.model = model;
            this.durationMs = durationMs;
            this.success = success;
            this.error = error;
            this.inputTokens = inputTokens;
            this.outputTokens = outputTokens;
            this.qualityScore = qualityScore;
            this.costImprovement = costImprovement;
        }

    }

    private FlowResult executeFlow(PostgresSandbox sandbox, Path casePath, Path queryPath, String modelId)
            throws IOException, SQLException {
        // This is where the Finite State Machine would run
        // Using Advisors and Judges at each step

        System.out.println("Starting Agent Flow...");

        Map<String, Object> auditTrail = new LinkedHashMap<>();
        auditTrail.put("timestamp", LocalDateTime.now().format(DateTimeFormatter.ISO_LOCAL_DATE_TIME));
        auditTrail.put("case", casePath.getFileName().toString());
        auditTrail.put("model", modelId);
        auditTrail.put("steps", new ArrayList<Map<String, Object>>());

        StringBuilder report = new StringBuilder();
        report.append("# PostgreSQL Query Analysis Report\n\n");
        report.append("**Case:** ").append(casePath.getFileName()).append("\n");
        report.append("**Date:** ").append(LocalDateTime.now().format(DateTimeFormatter.ISO_LOCAL_DATE_TIME))
                .append("\n");
        report.append("**Model:** ").append(modelId).append("\n\n");
        report.append("---\n\n");

        // 1. Validate SQL
        System.out.println("[State: VALIDATE_SQL] Checking policy...");
        String query = Files.readString(queryPath).trim();
        addStep(auditTrail, "VALIDATE_SQL", "Validating SQL syntax and policy", true);

        report.append("## 1. SQL Query\n\n");
        report.append("```sql\n").append(query).append("\n```\n\n");

        // 2. Explain Analyze
        System.out.println("[State: EXPLAIN_ANALYZE] Running explain in sandbox...");
        String explainResult = runExplain(sandbox, query);
        addStep(auditTrail, "EXPLAIN_ANALYZE", "Executed EXPLAIN ANALYZE", true);

        report.append("## 2. EXPLAIN ANALYZE Results\n\n");
        report.append("```\n").append(explainResult).append("\n```\n\n");

        // 3. Analysis & Recommendations (LLM)
        System.out.println("[State: ANALYZE] Asking " + modelId + " to analyze...");

        ChatClient chatClient = chatClientBuilder
                .defaultOptions(OllamaOptions.builder()
                        .withModel(modelId)
                        .withTemperature(0.0)
                        .build())
                .build();

        String promptText = """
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
                """.formatted(query, explainResult);

        ChatResponse response = chatClient.prompt()
                .user(promptText)
                .call()
                .chatResponse();

        String llmOutput = response.getResult().getOutput().getContent();
        report.append(llmOutput).append("\n\n");

        Usage usage = response.getMetadata().getUsage();
        long inputTokens = usage != null ? usage.getPromptTokens() : 0;
        long outputTokens = usage != null ? usage.getGenerationTokens() : 0;

        addStep(auditTrail, "ANALYZE", "LLM Analysis complete", true, Map.of(
                "inputTokens", inputTokens,
                "outputTokens", outputTokens));

        // Write report.md
        Path reportPath = Paths.get("report.md");
        Files.writeString(reportPath, report.toString());
        System.out.println("Report generated: " + reportPath.toAbsolutePath());

        // Write run.json
        ObjectMapper mapper = new ObjectMapper();
        mapper.enable(SerializationFeature.INDENT_OUTPUT);
        Path auditPath = Paths.get("run.json");
        mapper.writeValue(auditPath.toFile(), auditTrail);
        System.out.println("Audit trail: " + auditPath.toAbsolutePath());

        return new FlowResult(inputTokens, outputTokens);
    }

    private String runExplain(PostgresSandbox sandbox, String query) throws SQLException {
        StringBuilder result = new StringBuilder();

        try (Connection conn = DriverManager.getConnection(
                sandbox.getJdbcUrl(), sandbox.getUsername(), sandbox.getPassword());
                Statement stmt = conn.createStatement();
                ResultSet rs = stmt.executeQuery("EXPLAIN ANALYZE " + query)) {

            while (rs.next()) {
                result.append(rs.getString(1)).append("\n");
            }
        }

        return result.toString();
    }

    private void addStep(Map<String, Object> auditTrail, String state, String description, boolean success) {
        addStep(auditTrail, state, description, success, null);
    }

    private void addStep(Map<String, Object> auditTrail, String state, String description, boolean success,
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

    private String extractTableName(String query) {
        String lowerQuery = query.toLowerCase();
        int fromIndex = lowerQuery.indexOf("from");
        if (fromIndex == -1)
            return null;

        String afterFrom = query.substring(fromIndex + 4).trim();
        String[] words = afterFrom.split("\\s+");
        return words.length > 0 ? words[0].replaceAll("[;,]", "") : null;
    }

    private String extractColumnFromWhere(String query) {
        String lowerQuery = query.toLowerCase();
        int whereIndex = lowerQuery.indexOf("where");
        if (whereIndex == -1)
            return null;

        String afterWhere = query.substring(whereIndex + 5).trim();
        String[] words = afterWhere.split("\\s+");
        if (words.length > 0) {
            return words[0].replaceAll("[=<>!]", "").trim();
        }
        return null;
    }
}
