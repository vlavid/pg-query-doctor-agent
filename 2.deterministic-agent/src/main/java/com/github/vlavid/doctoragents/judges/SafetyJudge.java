package com.github.vlavid.doctoragents.judges;

public class SafetyJudge {
    public boolean isSafeMigration(String migrationSql) {
        if (migrationSql == null)
            return false;
        String upper = migrationSql.toUpperCase();
        // Block destructive operations
        if (upper.contains("DROP ") || upper.contains("DELETE ") || upper.contains("TRUNCATE")) {
            return false;
        }
        // Block structural changes other than indexes
        if (upper.contains("ALTER TABLE") || upper.contains("CREATE TABLE")) {
            return false;
        }
        // Only allow index creation
        return upper.contains("CREATE INDEX");
    }
}
