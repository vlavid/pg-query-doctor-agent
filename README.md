# PG Query Doctor Agent Repository

Este repositorio contiene una serie de agentes de IA para la optimización de consultas PostgreSQL, demostrando la evolución desde un asistente básico hasta un sistema determinista y seguro.

## Estructura del Proyecto

### [1. Basic Agent](1.basic-agent/)
El agente original.
- **Enfoque**: Asistente conversacional con herramientas (Function Calling).
- **Stack**: Spring Boot 3, Spring AI, Ollama.
- **Funcionalidad**: Ejecuta `EXPLAIN ANALYZE`, diagnostica problemas y sugiere índices.
- **Ideal para**: Demos rápidas y uso interactivo.

### [2. Deterministic Agent](2.deterministic-agent/)
La evolución hacia la ingeniería seria.
- **Enfoque**: Máquina de Estados Finitos (FSM) con Advisors y Judges.
- **Stack**: Spring AI, Testcontainers, Flyway.
- **Características**:
    - **Determinismo**: Flujo de ejecución garantizado.
    - **Seguridad**: Jueces que validan las migraciones (no DROP/DELETE).
    - **Reproducibilidad**: Sandbox con Docker y Seeds para pruebas consistentes.
    - **Auditoría**: Logs estructurados de cada paso.
- **Ideal para**: CI/CD, entornos productivos y equipos de plataforma.

## Requisitos Globales

- Java 21+
- Docker (para Ollama y Testcontainers)
- Ollama corriendo localmente (por defecto con `qwen2.5:7b`)

## Cómo empezar

Cada carpeta es un proyecto independiente. Consulta el `README.md` dentro de cada una para instrucciones detalladas.

```bash
# Para ejecutar el agente básico
cd 1.basic-agent
./mvnw spring-boot:run

# Para ejecutar el agente determinista
cd 2.deterministic-agent
./mvnw spring-boot:run -Dspring-boot.run.arguments="--case cases/case-001"
```
