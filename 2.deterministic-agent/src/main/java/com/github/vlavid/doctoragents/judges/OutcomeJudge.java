package com.github.vlavid.doctoragents.judges;

public class OutcomeJudge {
    public String evaluate(double costBefore, double costAfter) {
        double improvement = (costBefore - costAfter) / costBefore * 100;

        if (improvement > 10.0) {
            return "HIGH_CONFIDENCE_IMPROVEMENT";
        } else if (improvement > 0) {
            return "LOW_CONFIDENCE_IMPROVEMENT";
        } else {
            return "NO_IMPROVEMENT";
        }
    }
}
