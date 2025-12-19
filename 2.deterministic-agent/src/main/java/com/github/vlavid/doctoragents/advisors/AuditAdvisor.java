package com.github.vlavid.doctoragents.advisors;

import java.util.LinkedHashMap;
import java.util.Map;

public class AuditAdvisor {
    private final Map<String, Object> auditLog = new LinkedHashMap<>();

    public void log(String key, Object value) {
        auditLog.put(key, value);
    }

    public Map<String, Object> getAuditLog() {
        return auditLog;
    }
}
