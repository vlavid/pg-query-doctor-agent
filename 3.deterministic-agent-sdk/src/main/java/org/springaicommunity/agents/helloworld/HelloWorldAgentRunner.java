package org.springaicommunity.agents.helloworld;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;

import org.springaicommunity.agents.core.AgentRunner;
import org.springaicommunity.agents.core.LauncherSpec;
import org.springaicommunity.agents.core.Result;
import org.springaicommunity.agents.core.SetupContext;

public class HelloWorldAgentRunner implements AgentRunner {

    @Override
    public Result run(SetupContext context, LauncherSpec spec) throws Exception {
        Object pathValue = spec.inputs().get("path");
        if (!(pathValue instanceof String path) || path.isBlank()) {
            return Result.fail("Missing required input: path");
        }

        Object contentValue = spec.inputs().get("content");
        String content = (contentValue instanceof String s && !s.isBlank()) ? s : "HelloWorld";

        Path cwd = spec.cwd().toAbsolutePath().normalize();
        Path outputPath = cwd.resolve(path).normalize();

        if (!outputPath.startsWith(cwd)) {
            return Result.fail("Refusing to write outside --case directory: " + path);
        }

        Path parent = outputPath.getParent();
        if (parent != null) {
            Files.createDirectories(parent);
        }

        Files.writeString(outputPath, content, StandardCharsets.UTF_8);
        return Result.ok("Wrote file: " + cwd.relativize(outputPath), Map.of("path", outputPath.toString()));
    }
}
