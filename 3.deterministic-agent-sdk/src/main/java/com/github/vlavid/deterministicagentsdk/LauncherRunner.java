package com.github.vlavid.deterministicagentsdk;

import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;
import org.springaicommunity.agents.core.AgentSpec;
import org.springaicommunity.agents.core.AgentSpecLoader;
import org.springaicommunity.agents.core.Launcher;
import org.springaicommunity.agents.core.LauncherSpec;
import org.springaicommunity.agents.core.Result;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.LinkedHashMap;
import java.util.Map;

@Component
public class LauncherRunner implements CommandLineRunner {

    private static final Launcher LAUNCHER = new Launcher(Map.of(
            "pg-query-doctor", new PgQueryDoctorAgentRunner(),
            "hello-world", new org.springaicommunity.agents.helloworld.HelloWorldAgentRunner()));

    @Override
    public void run(String... args) throws Exception {
        ParsedArgs parsed = ParsedArgs.parse(args);

        if (parsed.caseDir() == null || parsed.caseDir().isBlank()) {
            System.out.println("Usage: --case <path> [--model <model>] [agentId]");
            System.out.println("Example: --case cases/case-001 --model gpt-5 pg-query-doctor");
            return;
        }

        String agentId = parsed.agentId() != null ? parsed.agentId() : "pg-query-doctor";

        // Keep outputs (report.md/run.json) in current working directory, like
        // 2.deterministic-agent
        Path workingDir = Path.of(System.getProperty("user.dir")).toAbsolutePath().normalize();
        Files.createDirectories(workingDir);

        AgentSpec agentSpec = AgentSpecLoader.loadAgentSpec(agentId);
        if (agentSpec == null) {
            throw new IllegalArgumentException(
                    "No se encontró el AgentSpec para agentId='" + agentId
                            + "'. Asegúrate de que exista /agents/" + agentId + ".yaml en el classpath, o .agents/"
                            + agentId
                            + ".yaml en el directorio de ejecución.");
        }

        Map<String, Object> inputs = new LinkedHashMap<>(parsed.inputs());
        inputs.put("caseDir", Path.of(parsed.caseDir()).toAbsolutePath().normalize().toString());
        if (parsed.benchmark()) {
            List<String> models = parsed.models();
            if (models.isEmpty()) {
                models = List.of("gpt-5");
            }
            runBenchmark(agentId, agentSpec, inputs, workingDir, models);
            return;
        }

        if (parsed.model() != null && !parsed.model().isBlank()) {
            inputs.put("model", parsed.model());
        }

        LauncherSpec spec = new LauncherSpec(agentSpec, inputs, workingDir, Map.of());
        Result result = LAUNCHER.executeInternal(spec);

        System.out.println(result.message());
        if (!result.success()) {
            throw new IllegalStateException("Ejecución fallida: " + result.message());
        }
    }

    private static void runBenchmark(
            String agentId,
            AgentSpec agentSpec,
            Map<String, Object> baseInputs,
            Path workingDir,
            List<String> models) throws Exception {

        List<BenchmarkResult> results = new ArrayList<>();

        for (String model : models) {
            String safeModel = toSafeFileToken(model);
            Map<String, Object> inputs = new LinkedHashMap<>(baseInputs);
            inputs.put("model", model);
            inputs.put("reportFile", "report-" + safeModel + ".md");
            inputs.put("auditFile", "run-" + safeModel + ".json");

            LauncherSpec spec = new LauncherSpec(agentSpec, inputs, workingDir, Map.of());

            long start = System.currentTimeMillis();
            Result result = LAUNCHER.executeInternal(spec);
            long durationMs = System.currentTimeMillis() - start;

            results.add(new BenchmarkResult(model, durationMs, result.success(), result.message(),
                    String.valueOf(inputs.get("reportFile")),
                    String.valueOf(inputs.get("auditFile"))));

            System.out
                    .println("Model " + model + ": " + (result.success() ? "OK" : "FAIL") + " (" + durationMs + "ms)");
        }

        Path benchmarkPath = workingDir.resolve("benchmark-report.md");
        Files.writeString(benchmarkPath, renderBenchmarkReport(agentId, baseInputs, results), StandardCharsets.UTF_8);
        System.out.println("Benchmark report: " + benchmarkPath.toAbsolutePath());
    }

    private static String renderBenchmarkReport(String agentId, Map<String, Object> baseInputs,
            List<BenchmarkResult> results) {
        StringBuilder sb = new StringBuilder();
        sb.append("# Benchmark Report\n\n");
        sb.append("- Agent: `").append(agentId).append("`\n");
        sb.append("- Case: `").append(baseInputs.get("caseDir")).append("`\n");
        sb.append("- Generated: ").append(Instant.now()).append("\n\n");

        sb.append("| Model | Success | Duration (ms) | Report | Audit |\n");
        sb.append("|---|---:|---:|---|---|\n");
        for (BenchmarkResult r : results) {
            sb.append("|")
                    .append(r.model)
                    .append("|")
                    .append(r.success ? "✅" : "❌")
                    .append("|")
                    .append(r.durationMs)
                    .append("|")
                    .append(r.reportFile)
                    .append("|")
                    .append(r.auditFile)
                    .append("|\n");
        }

        sb.append("\n## Notes\n\n");
        sb.append("- Each model run writes `report-<model>.md` and `run-<model>.json` to avoid overwriting outputs.\n");
        sb.append("- A run can fail if Copilot CLI is not authenticated or times out.\n");
        return sb.toString();
    }

    private static String toSafeFileToken(String s) {
        return s.replaceAll("[^a-zA-Z0-9._-]+", "_");
    }

    private static final class BenchmarkResult {
        final String model;
        final long durationMs;
        final boolean success;
        final String message;
        final String reportFile;
        final String auditFile;

        private BenchmarkResult(String model, long durationMs, boolean success, String message, String reportFile,
                String auditFile) {
            this.model = model;
            this.durationMs = durationMs;
            this.success = success;
            this.message = message;
            this.reportFile = reportFile;
            this.auditFile = auditFile;
        }
    }

    static final class ParsedArgs {
        private final String agentId;
        private final String caseDir;
        private final String model;
        private final boolean benchmark;
        private final List<String> models;
        private final Map<String, Object> inputs;

        private ParsedArgs(String agentId, String caseDir, String model, boolean benchmark, List<String> models,
                Map<String, Object> inputs) {
            this.agentId = agentId;
            this.caseDir = caseDir;
            this.model = model;
            this.benchmark = benchmark;
            this.models = models;
            this.inputs = inputs;
        }

        static ParsedArgs parse(String[] args) {
            String agentId = null;
            String caseDir = null;
            String model = null;
            boolean benchmark = false;
            List<String> models = new ArrayList<>();
            Map<String, Object> inputs = new LinkedHashMap<>();

            for (int i = 0; i < args.length; i++) {
                String token = args[i];
                if (token == null || token.isBlank()) {
                    continue;
                }

                if ("--case".equals(token) && i + 1 < args.length) {
                    caseDir = args[++i];
                    continue;
                }
                if (token.startsWith("--case=")) {
                    caseDir = token.substring("--case=".length());
                    continue;
                }

                if ("--model".equals(token) && i + 1 < args.length) {
                    model = args[++i];
                    continue;
                }
                if (token.startsWith("--model=")) {
                    model = token.substring("--model=".length());
                    continue;
                }

                if ("--benchmark".equals(token)) {
                    benchmark = true;
                    continue;
                }

                if ("--models".equals(token) && i + 1 < args.length) {
                    models = Arrays.stream(args[++i].split(","))
                            .map(String::trim)
                            .filter(s -> !s.isBlank())
                            .toList();
                    continue;
                }
                if (token.startsWith("--models=")) {
                    models = Arrays.stream(token.substring("--models=".length()).split(","))
                            .map(String::trim)
                            .filter(s -> !s.isBlank())
                            .toList();
                    continue;
                }

                if ("--agent".equals(token) && i + 1 < args.length) {
                    agentId = args[++i];
                    continue;
                }
                if (token.startsWith("--agent=")) {
                    agentId = token.substring("--agent=".length());
                    continue;
                }

                // Support for --key=value style inputs
                if (token.startsWith("--") && token.contains("=")) {
                    KeyVal kv = KeyVal.parse(token.substring(2));
                    inputs.put(kv.key(), kv.value());
                    continue;
                }

                // Support for key=value tokens
                if (token.contains("=")) {
                    KeyVal kv = KeyVal.parse(token);
                    inputs.put(kv.key(), kv.value());
                    continue;
                }

                // First positional non key=value token is treated as agentId
                if (!token.startsWith("--") && agentId == null) {
                    agentId = token;
                }
            }

            // Also accept --path/--content without '='
            for (int i = 0; i < args.length; i++) {
                if ("--path".equals(args[i]) && i + 1 < args.length) {
                    inputs.put("path", args[i + 1]);
                    i++;
                } else if ("--content".equals(args[i]) && i + 1 < args.length) {
                    inputs.put("content", args[i + 1]);
                    i++;
                }
            }

            return new ParsedArgs(agentId, caseDir, model, benchmark, models, inputs);
        }

        String agentId() {
            return agentId;
        }

        String caseDir() {
            return caseDir;
        }

        String model() {
            return model;
        }

        boolean benchmark() {
            return benchmark;
        }

        List<String> models() {
            return models;
        }

        Map<String, Object> inputs() {
            return inputs;
        }
    }

    record KeyVal(String key, String value) {
        static KeyVal parse(String token) {
            int eq = token.indexOf('=');
            if (eq <= 0) {
                throw new IllegalArgumentException("Se esperaba key=value, got: " + token);
            }
            String key = token.substring(0, eq);
            String val = token.substring(eq + 1);
            return new KeyVal(key, val);
        }
    }
}
