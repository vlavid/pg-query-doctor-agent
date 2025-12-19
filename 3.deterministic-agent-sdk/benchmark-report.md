# Benchmark Report

- Agent: `pg-query-doctor`
- Case: `/Users/vlavid/Documents/GitHub/pg-query-doctor-agent/3.deterministic-agent-sdk/cases/case-001`
- Generated: 2025-12-19T20:02:56.542665Z

| Model | Success | Duration (ms) | Report | Audit |
|---|---:|---:|---|---|
|gpt-5|✅|12259|report-gpt-5.md|run-gpt-5.json|

## Notes

- Each model run writes `report-<model>.md` and `run-<model>.json` to avoid overwriting outputs.
- A run can fail if Copilot CLI is not authenticated or times out.
