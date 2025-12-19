#!/bin/bash

# Script de inicio rápido para deterministic-agent

echo "🩺 deterministic-agent - Quick Start"
echo "===================================="

# Valores por defecto
MODE="single"
CASE="cases/case-001"
MODELS="qwen2.5:7b,llama3.1:8b"

# Parsear argumentos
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
        --models)
            MODELS="$2"
            shift 2
            ;;
        *)
            shift
            ;;
    esac
done

# Verificar Docker
if ! command -v docker &> /dev/null; then
    echo "❌ Docker no está instalado. Por favor instala Docker primero."
    exit 1
fi

# Verificar Ollama
if ! command -v ollama &> /dev/null; then
    echo "⚠️  Ollama no está instalado."
    echo "   Instala desde: https://ollama.ai/"
    exit 1
fi

# Verificar Java
if ! command -v java &> /dev/null; then
    echo "❌ Java no está instalado. Necesitas Java 21."
    exit 1
fi

echo ""
echo "✅ Prerequisitos verificados"
echo ""

if [ "$MODE" = "benchmark" ]; then
    echo "🏁 Modo Benchmark"
    echo "   Modelos: $MODELS"
    
    # Verificar y descargar modelos si es necesario
    IFS=',' read -ra MODEL_ARRAY <<< "$MODELS"
    for model in "${MODEL_ARRAY[@]}"; do
        echo "🤖 Verificando modelo: $model"
        if ! ollama list | grep -q "$model"; then
            echo "📥 Descargando $model..."
            ollama pull $model
        fi
    done
    
    echo ""
    echo "🚀 Arrancando benchmark..."
    ./mvnw spring-boot:run -Dspring-boot.run.arguments="--case $CASE --benchmark --models $MODELS"
else
    echo "🤖 Verificando modelo Ollama..."
    if ! ollama list | grep -q "qwen2.5:7b"; then
        echo "📥 Descargando qwen2.5:7b..."
        ollama pull qwen2.5:7b
    fi
    
    echo "✅ Modelo Ollama listo"
    echo ""
    echo "🚀 Arrancando deterministic-agent..."
    ./mvnw spring-boot:run -Dspring-boot.run.arguments="--case $CASE --model qwen2.5:7b"
fi
