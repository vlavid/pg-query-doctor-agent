#!/bin/bash

# Script de prueba E2E para deterministic-agent-sdk

set -euo pipefail

# Colores para output
RED='\033[0;31m'
GREEN='\033[0;32m'
YELLOW='\033[1;33m'
BLUE='\033[0;34m'
NC='\033[0m'

echo -e "${BLUE}╔════════════════════════════════════════════════════╗${NC}"
echo -e "${BLUE}║  🧪 Test E2E - Deterministic Agent SDK           ║${NC}"
echo -e "${BLUE}╚════════════════════════════════════════════════════╝${NC}"
echo ""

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

echo -e "${BLUE}🔍 Verificando servicios...${NC}"
echo ""

all_ok=true

# Docker
if check_service "Docker" "docker ps > /dev/null 2>&1"; then
  true
else
  echo -e "${YELLOW}Intenta iniciar Docker Desktop${NC}"
  all_ok=false
fi

# Copilot CLI
if check_service "Copilot CLI" "command -v copilot > /dev/null 2>&1"; then
  true
else
  echo -e "${YELLOW}Instala Copilot CLI y autentícate${NC}"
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
# TEST CASE #1: Ejecutar Case 001 (pg-query-doctor)
# ============================================
echo ""
echo -e "${YELLOW}═══════════════════════════════════════════════════${NC}"
echo -e "${YELLOW}TEST #1: Ejecutar Case 001 (pg-query-doctor)${NC}"
echo -e "${YELLOW}═══════════════════════════════════════════════════${NC}"
echo ""

rm -f report.md run.json

echo -e "${BLUE}Ejecutando agente...${NC}"
./mvnw spring-boot:run -Dspring-boot.run.arguments="--case cases/case-001 --model gpt-5 pg-query-doctor" > /tmp/agent_sdk_output.log 2>&1
EXIT_CODE=$?

echo -e "${BLUE}Output (últimas 30 líneas):${NC}"
tail -n 30 /tmp/agent_sdk_output.log || true

if [ $EXIT_CODE -ne 0 ]; then
  echo ""
  echo -e "${RED}✗ Test falló (Exit Code $EXIT_CODE)${NC}"
  echo -e "${YELLOW}Revisa el log completo en /tmp/agent_sdk_output.log${NC}"
  exit 1
fi

if [ ! -f report.md ] || [ ! -f run.json ]; then
  echo ""
  echo -e "${RED}✗ Test falló: no se generaron report.md y/o run.json${NC}"
  echo -e "${YELLOW}Revisa el log completo en /tmp/agent_sdk_output.log${NC}"
  exit 1
fi

echo ""
echo -e "${GREEN}✓ Test completado exitosamente (report.md/run.json generados)${NC}"

# ============================================
# TEST CASE #2: Benchmark (1 modelo)
# ============================================
echo ""
echo -e "${YELLOW}═══════════════════════════════════════════════════${NC}"
echo -e "${YELLOW}TEST #2: Benchmark (1 modelo)${NC}"
echo -e "${YELLOW}═══════════════════════════════════════════════════${NC}"
echo ""

rm -f benchmark-report.md report-gpt-5.md run-gpt-5.json

echo -e "${BLUE}Ejecutando agente (benchmark)...${NC}"
./mvnw spring-boot:run -Dspring-boot.run.arguments="--case cases/case-001 --benchmark --models gpt-5 pg-query-doctor" > /tmp/agent_sdk_benchmark_output.log 2>&1
EXIT_CODE=$?

echo -e "${BLUE}Output benchmark (últimas 30 líneas):${NC}"
tail -n 30 /tmp/agent_sdk_benchmark_output.log || true

if [ $EXIT_CODE -ne 0 ]; then
  echo ""
  echo -e "${RED}✗ Test falló (Exit Code $EXIT_CODE)${NC}"
  echo -e "${YELLOW}Revisa el log completo en /tmp/agent_sdk_benchmark_output.log${NC}"
  exit 1
fi

if [ ! -f benchmark-report.md ] || [ ! -f report-gpt-5.md ] || [ ! -f run-gpt-5.json ]; then
  echo ""
  echo -e "${RED}✗ Test falló: no se generaron benchmark-report.md y/o report-gpt-5.md y/o run-gpt-5.json${NC}"
  echo -e "${YELLOW}Revisa el log completo en /tmp/agent_sdk_benchmark_output.log${NC}"
  exit 1
fi

echo ""
echo -e "${GREEN}✓ Test completado exitosamente (benchmark-report.md + salidas por modelo generadas)${NC}"

# ============================================
# RESUMEN FINAL
# ============================================
echo ""
echo -e "${BLUE}╔════════════════════════════════════════════════════╗${NC}"
echo -e "${BLUE}║  📊 Resumen de Tests                              ║${NC}"
echo -e "${BLUE}╚════════════════════════════════════════════════════╝${NC}"
echo ""
echo -e "${GREEN}✓${NC} Tests ejecutados: 2"
echo -e "${BLUE}📁${NC} Log (single-run): /tmp/agent_sdk_output.log"
echo -e "${BLUE}📁${NC} Log (benchmark): /tmp/agent_sdk_benchmark_output.log"
echo ""
echo -e "${GREEN}✅ Tests completados${NC}"
