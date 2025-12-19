#!/bin/bash

set -euo pipefail

echo "🧪 deterministic-agent-sdk - Quick Start"
echo "========================================"

CASE="cases/case-001"
AGENT="pg-query-doctor"
MODEL="gpt-5"
MODE="single"
MODELS="gpt-5"
PATH_ARG="greeting.txt"
CONTENT_ARG="HelloWorld"

while [[ $# -gt 0 ]]; do
  case $1 in
    --benchmark)
      MODE="benchmark"
      shift
      ;;
    --case)
      CASE="$2"
      shift 2
      ;;
    --agent)
      AGENT="$2"
      shift 2
      ;;
    --model)
      MODEL="$2"
      shift 2
      ;;
    --models)
      MODELS="$2"
      shift 2
      ;;
    --path)
      PATH_ARG="$2"
      shift 2
      ;;
    --content)
      CONTENT_ARG="$2"
      shift 2
      ;;
    *)
      shift
      ;;
  esac
done

# Verificar Docker (Testcontainers)
if ! command -v docker &> /dev/null; then
  echo "❌ Docker no está instalado. Por favor instala Docker primero."
  exit 1
fi
if ! docker ps > /dev/null 2>&1; then
  echo "❌ Docker no está corriendo. Inicia Docker Desktop."
  exit 1
fi

# Verificar Java
if ! command -v java &> /dev/null; then
  echo "❌ Java no está instalado. Necesitas Java 21."
  exit 1
fi

# Verificar Copilot CLI (solo requerido para pg-query-doctor)
if [[ "$AGENT" == "pg-query-doctor" ]]; then
  if ! command -v copilot &> /dev/null; then
    echo "❌ Copilot CLI no está instalado (binario 'copilot')."
    echo "   Instálalo y autentícate antes de ejecutar pg-query-doctor."
    exit 1
  fi
fi

if [[ "$AGENT" == "hello-world" ]]; then
  ./mvnw spring-boot:run -Dspring-boot.run.arguments="--case $CASE hello-world path=$PATH_ARG content=$CONTENT_ARG"
else
  if [[ "$MODE" == "benchmark" ]]; then
    echo "🏁 Modo Benchmark"
    echo "   Modelos: $MODELS"
    ./mvnw spring-boot:run -Dspring-boot.run.arguments="--case $CASE --benchmark --models $MODELS $AGENT"
  else
    ./mvnw spring-boot:run -Dspring-boot.run.arguments="--case $CASE --model $MODEL $AGENT"
  fi
fi
