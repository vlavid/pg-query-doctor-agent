# pg-query-doctor-agent 🩺🐘

**Pega tu SQL → el agente ejecuta `EXPLAIN (ANALYZE, BUFFERS, FORMAT JSON)` → te devuelve un diagnóstico humano + warnings + migración Flyway del índice + "antes/después" (micro-bench).**

Stack: **Spring Boot 3 + Spring AI + Ollama + PostgreSQL + Flyway**

> Viral porque NO "opina": **mide** (EXPLAIN ANALYZE) y **actúa** (genera la migración).

---

## ✨ Qué hace

Dado un SQL (idealmente `SELECT`), el agente:

- Explica el plan de ejecución en **español** (qué está pasando y por qué duele)
- Detecta **warnings típicos**: `Seq Scan`, falta de índices, filtros no selectivos, joins caros, sort/hash, cardinalidades raras, etc.
- Propone **índices concretos** y genera una **migración Flyway** `Vxxx__add_index_*.sql`
- Ejecuta un **micro-benchmark** (simple) para mostrar un "antes/después" estimado

---

## 🤖 Por qué esto es "agentic" (de verdad)

El modelo tiene **herramientas** (tool/function calling) y decide cuándo usarlas:

**Tools (3 y listo)**

1. `explainAnalyze(sql)` → ejecuta `EXPLAIN (ANALYZE, BUFFERS, FORMAT JSON)` en Postgres
2. `getSchema(table)` → devuelve columnas e índices existentes
3. `proposeMigration(explainJson, schema)` → genera `Vxxx__add_index.sql`

Sin tools, sería solo un chatbot. Con tools, es un **doctor que mide**.

---

## 🧪 Demo (rápida)

```bash
curl -s http://localhost:8080/doctor \
  -H 'Content-Type: application/json' \
  -d '{
    "sql": "SELECT * FROM orders WHERE user_id = 42 AND created_at >= now() - interval '\''7 days'\'' ORDER BY created_at DESC LIMIT 50"
  }' | jq
```

**Respuesta típica (resumen):**

```json
{
  "explain": {
    "summary_es": "La query hace un Seq Scan completo en orders...",
    "plan_json": { ... }
  },
  "warnings": [
    "Seq Scan on orders (cost=0.00..25.50)",
    "Sort usando memoria temporal"
  ],
  "recommended_indexes": [
    {
      "table": "orders",
      "columns": ["user_id", "created_at"],
      "type": "btree",
      "reason": "Filtra por user_id y ordena por created_at"
    }
  ],
  "flyway": {
    "version": "V003",
    "filename": "V003__add_index_orders_user_id_created_at.sql",
    "migration_sql": "CREATE INDEX CONCURRENTLY IF NOT EXISTS idx_orders_user_id_created_at\nON orders USING btree (user_id, created_at DESC);\n"
  },
  "benchmark": {
    "before_ms": 38.4,
    "after_ms": 6.1,
    "notes": "Micro-bench aproximado basado en EXPLAIN ANALYZE..."
  }
}
```

---

## ✅ Requisitos

- **Java 21**
- **Ollama** corriendo en `http://localhost:11434`
- **Docker** (para Postgres)
- **jq** (opcional, para ver bonito)

---

## 🚀 Quickstart (2 minutos)

### 1) Arranca Postgres (Docker)

```bash
docker compose up -d
```

Espera a que esté healthy:

```bash
docker compose ps
```

### 2) Ollama: descarga un modelo

```bash
ollama pull llama3.1:8b
```

> También funciona con `llama3.2`, `mistral`, `qwen2.5`, etc.

### 3) Ejecuta la app

**Maven:**

```bash
./mvnw spring-boot:run
```

**O si prefieres compilar primero:**

```bash
./mvnw clean package
java -jar target/pg-query-doctor-agent-0.1.0-SNAPSHOT.jar
```

La app arranca en `http://localhost:8080`

### 4) Prueba con una query de ejemplo

```bash
curl -s http://localhost:8080/doctor \
  -H 'Content-Type: application/json' \
  -d '{
    "sql": "SELECT * FROM orders WHERE user_id = 1 AND status = '\''completed'\'' ORDER BY created_at DESC LIMIT 10"
  }' | jq
```

Deberías ver:
- ✅ Un análisis del plan de ejecución
- ✅ Warnings detectados
- ✅ Índices recomendados
- ✅ Migración Flyway generada
- ✅ Benchmarks aproximados

---

## ⚙️ Configuración (application.yml)

El proyecto viene con valores por defecto. Puedes ajustarlos en [src/main/resources/application.yml](src/main/resources/application.yml):

```yaml
spring:
  datasource:
    url: jdbc:postgresql://localhost:5432/doctor
    username: doctor
    password: doctor

  ai:
    ollama:
      base-url: http://localhost:11434
      chat:
        options:
          model: llama3.1:8b
          temperature: 0.2

doctor:
  safety:
    statement-timeout-ms: 2000
    max-rows: 5000
    allow-only-select: true
```

También puedes usar **variables de entorno**:

```bash
export SPRING_AI_OLLAMA_BASE_URL=http://localhost:11434
export SPRING_AI_OLLAMA_MODEL=llama3.1:8b
export SPRING_DATASOURCE_URL=jdbc:postgresql://localhost:5432/doctor
export SPRING_DATASOURCE_USERNAME=doctor
export SPRING_DATASOURCE_PASSWORD=doctor

./mvnw spring-boot:run
```

---

## 🧩 Endpoints

### `POST /doctor`

Analiza una query SQL y devuelve diagnóstico + recomendaciones.

**Request:**

```json
{
  "sql": "SELECT * FROM orders WHERE user_id = 42 ORDER BY created_at DESC"
}
```

**Response:**

```json
{
  "explain": {
    "summary_es": "Explicación en español del plan",
    "plan_json": { ... }
  },
  "warnings": ["Seq Scan on orders", "Sort using memory"],
  "recommended_indexes": [
    {
      "table": "orders",
      "columns": ["user_id", "created_at"],
      "type": "btree",
      "reason": "Para filtrar por user_id y ordenar por created_at"
    }
  ],
  "flyway": {
    "version": "V003",
    "filename": "V003__add_index_orders_user_id_created_at.sql",
    "migration_sql": "CREATE INDEX CONCURRENTLY..."
  },
  "benchmark": {
    "before_ms": 38.4,
    "after_ms": 6.1,
    "notes": "Micro-bench aproximado..."
  }
}
```

### `GET /doctor/health`

Health check simple.

```bash
curl http://localhost:8080/doctor/health
```

---

## 🧱 Migraciones Flyway

El proyecto incluye esquema inicial con tablas de ejemplo:

- `V001__init.sql` - Tablas `users`, `orders`, `products`, `order_items` + datos de ejemplo
- `V002__example.sql` - Placeholder para ver cómo se ven las migraciones

Las **migraciones generadas por el agente** las podrás copiar y agregar manualmente:

1. El agente genera `V003__add_index_xxx.sql` (en el JSON de respuesta)
2. Copias el contenido a `src/main/resources/db/migration/V003__add_index_xxx.sql`
3. Reinicias la app o ejecutas Flyway manualmente
4. Listo, índice creado 🎉

---

## 🔒 Seguridad / Guardrails

Este proyecto está pensado para **diagnóstico**, no para ejecutar cualquier cosa.

**Guardrails incluidos:**

- ✅ Solo permite `SELECT` (bloquea `INSERT`, `UPDATE`, `DELETE`, `DROP`, etc.)
- ✅ `statement_timeout` de 2 segundos por defecto
- ✅ Sanitización básica de inputs
- ✅ Tools allowlisted (solo 3 funciones disponibles para el LLM)
- ✅ Usa `EXPLAIN ANALYZE` (no modifica datos, solo lee)

**Para producción, considera:**

- Usar un usuario de BD con permisos READ ONLY
- Ejecutar queries en una réplica read-only
- Implementar rate limiting en el endpoint
- Agregar autenticación/autorización

---

## 🧠 Cómo funciona por dentro

```mermaid
sequenceDiagram
    participant User
    participant API
    participant Agent
    participant Tools
    participant PostgreSQL

    User->>API: POST /doctor {sql}
    API->>Agent: analyzeQuery(sql)
    Agent->>Tools: explainAnalyze(sql)
    Tools->>PostgreSQL: EXPLAIN ANALYZE
    PostgreSQL-->>Tools: Plan JSON
    Tools-->>Agent: Plan result
    Agent->>Tools: getSchema(table)
    Tools->>PostgreSQL: Query schema
    PostgreSQL-->>Tools: Columns + indexes
    Tools-->>Agent: Schema info
    Agent->>Tools: proposeMigration(...)
    Tools-->>Agent: Migration SQL
    Agent-->>API: Complete analysis
    API-->>User: JSON response
```

1. Usuario envía SQL
2. Spring AI invoca el agente con system prompt + user prompt
3. El agente **decide** qué tools llamar (function calling)
4. Ejecuta `explainAnalyze(sql)` → obtiene el plan
5. Analiza el plan, detecta problemas
6. Si necesita info de tabla, llama `getSchema(table)`
7. Propone índice y llama `proposeMigration(...)`
8. Genera respuesta JSON completa
9. Controller devuelve el resultado

---

## 🗺️ Roadmap

Ideas para seguir creciendo (PRs bienvenidas):

- [ ] Endpoint `/doctor/batch` (analizar múltiples queries)
- [ ] Modo "safe" (solo `EXPLAIN` sin `ANALYZE`)
- [ ] Export a Markdown report para PRs
- [ ] GitHub Action que comenta en PRs con diagnóstico
- [ ] Dashboard web simple (React/Vue) para visualizar planes
- [ ] Soporte para otros motores (MySQL, MariaDB)
- [ ] Más detectores de warnings (N+1, missing joins, etc.)
- [ ] Integración con OpenAI/Anthropic (además de Ollama)

---

## 📸 Para hacerlo viral en LinkedIn

**Receta:**

1. **GIF de 15s**: mostrar cURL → respuesta con índice + migración
2. **Frase ganadora**: "No alucina: ejecuta EXPLAIN ANALYZE y genera Flyway"
3. **Comparativa**: "Before: 38ms → After: 6ms 🚀"
4. **Código abierto**: enlace al repo
5. **CTA**: "¿Cuántas queries lentas tienes en producción? 🤔"

**Copy sugerido:**

> 🩺 Construí un AI Agent que diagnostica queries SQL (de verdad)
>
> No es un chatbot que "opina":
> ✅ Ejecuta EXPLAIN ANALYZE en Postgres
> ✅ Detecta Seq Scans, sorts caros, joins malos
> ✅ Propone índices concretos
> ✅ Genera la migración Flyway lista para usar
> ✅ Muestra antes/después (38ms → 6ms)
>
> Stack: Spring Boot + Spring AI + Ollama + PostgreSQL
> Function calling real: el modelo decide qué herramientas usar
>
> Repo: [enlace]
> Demo en comentarios 👇

---

## 🤝 Contribuir

PRs bienvenidas para:

- Nuevos detectores de warnings
- Mejor heurística de índices
- Más modelos probados (Ollama, OpenAI, Anthropic)
- Ejemplos de queries reales
- Tests
- Documentación

**Cómo contribuir:**

1. Fork el repo
2. Crea una branch: `git checkout -b feature/nueva-feature`
3. Commit: `git commit -m "Add: nueva feature"`
4. Push: `git push origin feature/nueva-feature`
5. Abre un PR

---

## 📄 Licencia

MIT

---

## 🙏 Créditos

Hecho con ❤️ por [vlavid](https://github.com/vlavid)

Inspirado por la necesidad de tener un "segundo par de ojos" para optimización de queries que realmente **mida** antes de opinar.

---

## 📚 Recursos

- [Spring AI Docs](https://docs.spring.io/spring-ai/reference/)
- [Ollama](https://ollama.ai/)
- [PostgreSQL EXPLAIN](https://www.postgresql.org/docs/current/sql-explain.html)
- [Flyway](https://flywaydb.org/)

---

**¿Preguntas? Abre un [issue](https://github.com/vlavid/pg-query-doctor-agent/issues) o conecta en [LinkedIn](https://linkedin.com/in/vlavid)**
