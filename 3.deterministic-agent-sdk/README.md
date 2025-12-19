# deterministic-agent-sdk

Ejemplo con el **mismo caso de uso** que el resto del repo (optimización de una query PostgreSQL en una carpeta `cases/case-XXX/`), pero implementado con **Spring AI Agents** y usando **GitHub Copilot CLI** como motor.

Flujo (equivalente a `2.deterministic-agent`):

- Lee `query.sql`, `schema.sql`, `seed.sql` desde el `--case`.
- Levanta un Postgres efímero con Testcontainers, aplica schema+seed.
- Ejecuta `EXPLAIN ANALYZE`.
- Pide a Copilot CLI un análisis y recomendaciones (incluyendo `CREATE INDEX`).
- Genera `report.md` y `run.json` en el directorio actual.

Este módulo también conserva el agente `hello-world` como ejemplo mínimo.

## Requisitos

- Java 21
- Docker (para Testcontainers)
- GitHub Copilot CLI instalado y autenticado (`copilot -p "..."`)

> Nota: Este ejemplo depende de artefactos `0.1.0-SNAPSHOT` publicados en el repositorio de snapshots de Sonatype.

## Ejecutar

Desde `3.deterministic-agent-sdk/`:

```bash
./mvnw spring-boot:run -Dspring-boot.run.arguments="--case cases/case-001 --model gpt-5 pg-query-doctor"
```

- `--case <dir>`: directorio del caso (debe contener `query.sql`, `schema.sql`, `seed.sql`).
- `--model <model>`: modelo para Copilot CLI (por defecto `gpt-5`).
- `pg-query-doctor`: agentId (opcional; por defecto `pg-query-doctor`).

Tras ejecutarlo, deberías ver `report.md` y `run.json` en el directorio actual.

## Benchmark

Para comparar varios modelos de Copilot CLI:

```bash
./mvnw spring-boot:run -Dspring-boot.run.arguments="--case cases/case-001 --benchmark --models gpt-5,claude-sonnet-4 pg-query-doctor"
```

- Genera `benchmark-report.md`.
- Para evitar sobreescribir salidas, cada modelo escribe `report-<model>.md` y `run-<model>.json`.

Ejemplo mínimo (hello-world):

```bash
./mvnw spring-boot:run -Dspring-boot.run.arguments="--case cases/case-001 hello-world path=greeting.txt content=Hola"
```
