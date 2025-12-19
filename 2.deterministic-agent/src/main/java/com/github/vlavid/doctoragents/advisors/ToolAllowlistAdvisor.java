package com.github.vlavid.doctoragents.advisors;

import com.github.vlavid.doctoragents.DoctorGoal;
import java.util.Set;

public class ToolAllowlistAdvisor {
    public Set<String> getAllowedTools(DoctorGoal goal) {
        return switch (goal) {
            case EXPLAIN_ANALYZE -> Set.of("explainAnalyze");
            case GET_SCHEMA -> Set.of("getSchema");
            case PROPOSE_MIGRATION -> Set.of("proposeMigration"); // In a real agent, this might be a tool call
            default -> Set.of();
        };
    }

    public void validateToolUsage(DoctorGoal goal, String toolName) {
        Set<String> allowed = getAllowedTools(goal);
        if (!allowed.contains(toolName)) {
            throw new SecurityException("Tool '" + toolName + "' is not allowed in state " + goal);
        }
    }
}
