package com.github.vlavid.doctoragents.sandbox;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import java.nio.file.Files;
import java.nio.file.Path;

public class SeedRunner {
    public void runSeed(String jdbcUrl, String user, String password, Path schemaPath, Path seedPath) {
        DriverManagerDataSource dataSource = new DriverManagerDataSource(jdbcUrl, user, password);
        JdbcTemplate jdbcTemplate = new JdbcTemplate(dataSource);

        try {
            if (schemaPath != null && Files.exists(schemaPath)) {
                String schema = Files.readString(schemaPath);
                jdbcTemplate.execute(schema);
            }

            if (seedPath != null && Files.exists(seedPath)) {
                String seed = Files.readString(seedPath);
                jdbcTemplate.execute(seed);
            }
        } catch (Exception e) {
            throw new RuntimeException("Failed to seed database", e);
        }
    }
}
