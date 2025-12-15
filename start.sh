#!/bin/bash

# Script de inicio rápido para pg-query-doctor-agent

echo "🩺 pg-query-doctor-agent - Quick Start"
echo "======================================"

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

# 1. Arrancar PostgreSQL
echo "📦 Arrancando PostgreSQL con Docker..."
docker compose up -d

echo "⏳ Esperando que PostgreSQL esté listo..."
sleep 5

# Verificar que Postgres esté healthy
until docker compose ps | grep -q "healthy"; do
    echo "   Esperando a PostgreSQL..."
    sleep 2
done

echo "✅ PostgreSQL está listo"
echo ""

# 2. Verificar Ollama
echo "🤖 Verificando modelo Ollama..."
if ! ollama list | grep -q "llama3.1:8b"; then
    echo "📥 Descargando llama3.1:8b (esto puede tardar unos minutos)..."
    ollama pull llama3.1:8b
fi

echo "✅ Modelo Ollama listo"
echo ""

# 3. Arrancar la aplicación
echo "🚀 Arrancando pg-query-doctor-agent..."
echo ""

if [ -f "./mvnw" ]; then
    ./mvnw spring-boot:run
else
    echo "❌ No se encontró mvnw. ¿Estás en el directorio correcto?"
    exit 1
fi
