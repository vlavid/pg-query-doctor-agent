#!/bin/bash

# Script de prueba E2E para deterministic-agent
# Colores para output
RED='\033[0;31m'
GREEN='\033[0;32m'
YELLOW='\033[1;33m'
BLUE='\033[0;34m'
NC='\033[0m' # No Color

echo -e "${BLUE}╔════════════════════════════════════════════════════╗${NC}"
echo -e "${BLUE}║  🧪 Test E2E - Deterministic Agent               ║${NC}"
echo -e "${BLUE}╚════════════════════════════════════════════════════╝${NC}"
echo ""

# Función para verificar servicios
check_service() {
    local service=$1
    local check_cmd=$2
    
    if eval "$check_cmd"; then
        echo -e "${GREEN}✓${NC} $service está listo"
        return 0
    else
        echo -e "${RED}✗${NC} $service NO está disponible"
        return 1
    fi
}

# ============================================
# VERIFICACIÓN DE SERVICIOS
# ============================================
echo -e "${BLUE}🔍 Verificando servicios...${NC}"
echo ""

all_ok=true

# Verificar Docker
if check_service "Docker" "docker ps > /dev/null 2>&1"; then
    true
else
    echo -e "${YELLOW}Intenta iniciar Docker Desktop${NC}"
    all_ok=false
fi

# Verificar Ollama
if check_service "Ollama" "curl -s http://localhost:11434/api/tags > /dev/null"; then
    true
else
    echo -e "${YELLOW}Intenta: ollama serve${NC}"
    all_ok=false
fi

if [ "$all_ok" = false ]; then
    echo ""
    echo -e "${RED}❌ No se pueden ejecutar los tests. Servicios no disponibles.${NC}"
    exit 1
fi

echo ""
echo -e "${GREEN}✅ Todos los servicios están listos${NC}"

# ============================================
# TEST CASE #1: Ejecutar Case 001
# ============================================
echo ""
echo -e "${YELLOW}═══════════════════════════════════════════════════${NC}"
echo -e "${YELLOW}TEST #1: Ejecutar Case 001${NC}"
echo -e "${YELLOW}═══════════════════════════════════════════════════${NC}"
echo ""

# Ejecutar el agente
echo -e "${BLUE}Ejecutando agente...${NC}"
./mvnw spring-boot:run -Dspring-boot.run.arguments="--case cases/case-001 --model qwen2.5:7b" > /tmp/agent_output.log 2>&1
EXIT_CODE=$?

# Mostrar output (últimas 20 líneas)
echo -e "${BLUE}Output (últimas 20 líneas):${NC}"
tail -n 20 /tmp/agent_output.log

if [ $EXIT_CODE -eq 0 ]; then
    echo ""
    echo -e "${GREEN}✓ Test completado exitosamente (Exit Code 0)${NC}"
else
    echo ""
    echo -e "${RED}✗ Test falló (Exit Code $EXIT_CODE)${NC}"
    echo -e "${YELLOW}Revisa el log completo en /tmp/agent_output.log${NC}"
    exit 1
fi

# ============================================
# RESUMEN FINAL
# ============================================
echo ""
echo -e "${BLUE}╔════════════════════════════════════════════════════╗${NC}"
echo -e "${BLUE}║  📊 Resumen de Tests                              ║${NC}"
echo -e "${BLUE}╚════════════════════════════════════════════════════╝${NC}"
echo ""
echo -e "${GREEN}✓${NC} Tests ejecutados: 1"
echo -e "${BLUE}📁${NC} Log guardado en: /tmp/agent_output.log"
echo ""
echo -e "${GREEN}✅ Tests completados${NC}"
