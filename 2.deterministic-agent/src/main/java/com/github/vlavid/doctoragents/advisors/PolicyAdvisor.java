package com.github.vlavid.doctoragents.advisors;

public class PolicyAdvisor {
    public void validateSql(String sql) {
        if (sql == null || sql.isBlank()) {
            throw new IllegalArgumentException("SQL cannot be empty");
        }
        String trimmed = sql.trim().toUpperCase();
        if (!trimmed.startsWith("SELECT")) {
            throw new IllegalArgumentException(
                    "Policy Violation: Only SELECT statements are allowed. Found: " + trimmed.split("\\s+")[0]);
        }
        if (trimmed.contains("PG_SLEEP") || trimmed.contains("COPY")) {
            throw new IllegalArgumentException("Policy Violation: Forbidden functions detected.");
        }
    }
}
