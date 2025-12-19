package com.github.vlavid.doctoragents.sandbox;

import org.testcontainers.containers.PostgreSQLContainer;

public class PostgresSandbox implements AutoCloseable {
    private final PostgreSQLContainer<?> postgres;

    public PostgresSandbox() {
        this.postgres = new PostgreSQLContainer<>("postgres:16-alpine")
                .withDatabaseName("sandbox")
                .withUsername("doctor")
                .withPassword("secret");
        this.postgres.start();
    }

    public String getJdbcUrl() {
        return postgres.getJdbcUrl();
    }

    public String getUsername() {
        return postgres.getUsername();
    }

    public String getPassword() {
        return postgres.getPassword();
    }

    @Override
    public void close() {
        postgres.stop();
    }
}
