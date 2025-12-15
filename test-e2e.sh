#!/bin/bash

# Script de prueba E2E para pg-query-doctor-agent
# Colores para output
RED='\033[0;31m'
GREEN='\033[0;32m'
YELLOW='\033[1;33m'
BLUE='\033[0;34m'
NC='\033[0m' # No Color

echo -e "${BLUE}╔════════════════════════════════════════════════════╗${NC}"
echo -e "${BLUE}║  🧪 Test E2E - PostgreSQL Query Doctor Agent     ║${NC}"
echo -e "${BLUE}╚════════════════════════════════════════════════════╝${NC}"
echo ""

# Función para verificar servicios
check_service() {
    local service=$1
    local url=$2
    
    if curl -s --max-time 5 "$url" > /dev/null 2>&1; then
        echo -e "${GREEN}✓${NC} $service está corriendo"
        return 0
    else
        echo -e "${RED}✗${NC} $service NO está disponible"
        return 1
    fi
}

# Función para ejecutar test case
run_test() {
    local test_num=$1
    local test_name=$2
    local sql=$3
    
    echo ""
    echo -e "${YELLOW}═══════════════════════════════════════════════════${NC}"
    echo -e "${YELLOW}TEST #$test_num: $test_name${NC}"
    echo -e "${YELLOW}═══════════════════════════════════════════════════${NC}"
    echo -e "${BLUE}Query:${NC} $sql"
    echo ""
    
    # Ejecutar request con timeout de 60 segundos
    response=$(curl -s -w "\nHTTP_STATUS:%{http_code}" --max-time 60 -X POST http://localhost:8080/api/v1/doctor \
        -H "Content-Type: application/json" \
        -d "{\"sql\": \"$sql\"}")
    
    # Separar body y status code
    http_code=$(echo "$response" | grep "HTTP_STATUS:" | cut -d':' -f2)
    body=$(echo "$response" | sed '/HTTP_STATUS:/d')
    
    # Verificar si hubo timeout
    if [ -z "$http_code" ]; then
        echo -e "${RED}✗ Status: Timeout${NC}"
        echo -e "${RED}Error:${NC} La petición tardó más de 60 segundos y fue cancelada"
        return 1
    fi
    
    if [ "$http_code" == "200" ]; then
        echo -e "${GREEN}✓ Status: 200 OK${NC}"
        echo ""
        
        # Parsear y mostrar resultados clave
        echo -e "${BLUE}📊 Resultados:${NC}"
        
        # Extraer warnings
        warnings=$(echo "$body" | jq -r '.warnings[]?' 2>/dev/null)
        if [ -n "$warnings" ]; then
            echo -e "${YELLOW}⚠️  Warnings detectados:${NC}"
            echo "$warnings" | while IFS= read -r line; do
                echo "   • $line"
            done
        fi
        
        # Extraer índices recomendados
        indexes=$(echo "$body" | jq -r '.recommended_indexes[]?' 2>/dev/null)
        if [ -n "$indexes" ]; then
            echo ""
            echo -e "${GREEN}💡 Índices recomendados:${NC}"
            echo "$body" | jq -r '.recommended_indexes[] | "   • Tabla: \(.table)\n     Columnas: [\(.columns | join(", "))]\n     Tipo: \(.type)\n     Razón: \(.reason)"' 2>/dev/null
        fi
        
        # Extraer migración Flyway
        migration=$(echo "$body" | jq -r '.flyway.migration_sql?' 2>/dev/null)
        if [ -n "$migration" ] && [ "$migration" != "null" ]; then
            echo ""
            echo -e "${BLUE}📝 Migración Flyway:${NC}"
            echo "   Versión: $(echo "$body" | jq -r '.flyway.version?' 2>/dev/null)"
            echo "   Archivo: $(echo "$body" | jq -r '.flyway.filename?' 2>/dev/null)"
            echo "   SQL: $migration"
        fi
        
        # Extraer benchmark
        before=$(echo "$body" | jq -r '.benchmark.before_ms?' 2>/dev/null)
        after=$(echo "$body" | jq -r '.benchmark.after_ms?' 2>/dev/null)
        if [ -n "$before" ] && [ "$before" != "null" ]; then
            echo ""
            echo -e "${GREEN}⚡ Performance:${NC}"
            echo "   Antes: ${before}ms"
            echo "   Después (estimado): ${after}ms"
            if [ "$after" != "null" ]; then
                improvement=$(echo "scale=1; (($before - $after) / $before) * 100" | bc 2>/dev/null)
                echo "   Mejora: ~${improvement}%"
            fi
        fi
        
        # Guardar respuesta completa en archivo
        echo "$body" | jq '.' > "/tmp/test${test_num}_response.json" 2>/dev/null
        echo ""
        echo -e "${BLUE}💾 Respuesta completa guardada en: /tmp/test${test_num}_response.json${NC}"
        
    elif [ "$http_code" == "400" ]; then
        echo -e "${RED}✗ Status: 400 Bad Request${NC}"
        echo -e "${RED}Error:${NC} $(echo "$body" | jq -r '.message' 2>/dev/null || echo "$body")"
    elif [ "$http_code" == "500" ]; then
        echo -e "${RED}✗ Status: 500 Internal Server Error${NC}"
        echo -e "${RED}Error:${NC} $(echo "$body" | jq -r '.message' 2>/dev/null || echo "$body")"
    else
        echo -e "${RED}✗ Status: $http_code${NC}"
        echo "$body"
    fi
}

# ============================================
# VERIFICACIÓN DE SERVICIOS
# ============================================
echo -e "${BLUE}🔍 Verificando servicios...${NC}"
echo ""

all_ok=true

# Verificar PostgreSQL
if check_service "PostgreSQL" "tcp://localhost:5433" 2>/dev/null || docker exec pg-doctor-db pg_isready -U doctor > /dev/null 2>&1; then
    echo -e "${GREEN}✓${NC} PostgreSQL está corriendo en puerto 5433"
else
    echo -e "${RED}✗${NC} PostgreSQL NO está disponible"
    echo -e "${YELLOW}Intenta: docker compose up -d${NC}"
    all_ok=false
fi

# Verificar aplicación Spring Boot
if check_service "Spring Boot App" "http://localhost:8080/actuator/health"; then
    true
else
    echo -e "${YELLOW}Intenta arrancar la app:${NC}"
    echo -e "  export SPRING_AI_OLLAMA_MODEL=llama3.1:latest"
    echo -e "  ./mvnw spring-boot:run"
    all_ok=false
fi

# Verificar Ollama
if check_service "Ollama" "http://localhost:11434/api/tags"; then
    true
else
    echo -e "${YELLOW}⚠️  Ollama puede no estar corriendo${NC}"
    echo -e "${YELLOW}Intenta: ollama serve${NC}"
fi

if [ "$all_ok" = false ]; then
    echo ""
    echo -e "${RED}❌ No se pueden ejecutar los tests. Servicios no disponibles.${NC}"
    exit 1
fi

echo ""
echo -e "${GREEN}✅ Todos los servicios están listos${NC}"

# ============================================
# TEST CASE #1: Query Simple con Sequential Scan
# ============================================
run_test 1 "Query con Sequential Scan en tabla orders" \
    "SELECT * FROM orders WHERE user_id = 1 ORDER BY created_at DESC"

# ============================================
# TEST CASE #2: Query con JOIN sin índices
# ============================================
run_test 2 "Query con JOIN entre orders y users" \
    "SELECT o.id, o.total_amount, o.status, u.name, u.email FROM orders o INNER JOIN users u ON o.user_id = u.id WHERE o.status = 'pending'"

# ============================================
# TEST CASE #3: Query con múltiples condiciones WHERE
# ============================================
run_test 3 "Query con múltiples filtros y ORDER BY" \
    "SELECT * FROM orders WHERE status = 'completed' AND total_amount > 100 AND created_at >= '2024-01-01' ORDER BY total_amount DESC LIMIT 10"

# ============================================
# RESUMEN FINAL
# ============================================
echo ""
echo -e "${BLUE}╔════════════════════════════════════════════════════╗${NC}"
echo -e "${BLUE}║  📊 Resumen de Tests                              ║${NC}"
echo -e "${BLUE}╚════════════════════════════════════════════════════╝${NC}"
echo ""
echo -e "${GREEN}✓${NC} Tests ejecutados: 3"
echo -e "${BLUE}📁${NC} Respuestas guardadas en:"
echo "   • /tmp/test1_response.json"
echo "   • /tmp/test2_response.json"
echo "   • /tmp/test3_response.json"
echo ""
echo -e "${YELLOW}💡 Tip:${NC} Puedes ver las respuestas completas con:"
echo "   jq '.' /tmp/test1_response.json"
echo "   jq '.' /tmp/test2_response.json"
echo "   jq '.' /tmp/test3_response.json"
echo "   jq '.' /tmp/test4_response.json"
echo ""
echo -e "${GREEN}✅ Tests completados${NC}"
