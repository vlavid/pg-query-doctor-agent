# Doctor Agents: Deterministic SQL Optimization

This module implements a deterministic, auditable, and safe AI agent for PostgreSQL query optimization.

## Architecture

- **Goal**: Finite State Machine (Validate -> Explain -> Propose -> Verify)
- **Advisors**: Enforce policies, allowlist tools, and ensure determinism.
- **Judges**: Evaluate safety and performance outcomes.
- **Sandbox**: Reproducible execution environment using Testcontainers.

## Usage

Run the agent against a specific case:

```bash
# From the root directory
./mvnw -f doctor-agents/pom.xml spring-boot:run -Dspring-boot.run.arguments="--case cases/case-001 --model qwen2.5:7b"
```

## Structure

- `advisors/`: Policy and control logic.
- `judges/`: Evaluation logic.
- `sandbox/`: Database environment.
- `cases/`: Test cases (schema, seed, query).
