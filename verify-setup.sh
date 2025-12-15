#!/bin/bash

# Script de verificación del setup para pg-query-doctor-agent

echo "🔍 Verificando setup de pg-query-doctor-agent..."
echo "================================================"
echo ""

EXIT_CODE=0

# 1. Java
echo -n "Java 21: "
if java -version 2>&1 | grep -q "version \"21"; then
    JAVA_VERSION=$(java -version 2>&1 | head -n 1 | cut -d'"' -f2)
    echo "✅ ($JAVA_VERSION)"
else
    echo "❌ No encontrado o versión incorrecta"
    echo "   Instala Java 21: https://adoptium.net/"
    EXIT_CODE=1
fi

# 2. Docker
echo -n "Docker: "
if docker ps > /dev/null 2>&1; then
    DOCKER_VERSION=$(docker --version | cut -d' ' -f3 | tr -d ',')
    echo "✅ ($DOCKER_VERSION)"
else
    echo "❌ Docker no está corriendo"
    echo "   Inicia Docker Desktop o ejecuta: systemctl start docker"
    EXIT_CODE=1
fi

# 3. Docker Compose
echo -n "Docker Compose: "
if docker compose version > /dev/null 2>&1; then
    COMPOSE_VERSION=$(docker compose version --short)
    echo "✅ ($COMPOSE_VERSION)"
else
    echo "❌ Docker Compose no encontrado"
    EXIT_CODE=1
fi

# 4. PostgreSQL container
echo -n "PostgreSQL: "
if docker compose ps 2>/dev/null | grep -q "postgres.*healthy"; then
    echo "✅ (healthy)"
elif docker compose ps 2>/dev/null | grep -q "postgres"; then
    echo "⚠️  Running pero no healthy (esperando...)"
    echo "   Ejecuta: docker compose logs postgres"
else
    echo "❌ No está corriendo"
    echo "   Ejecuta: docker compose up -d"
    EXIT_CODE=1
fi

# 5. Ollama
echo -n "Ollama: "
if command -v ollama > /dev/null 2>&1; then
    if curl -s http://localhost:11434/api/tags > /dev/null 2>&1; then
        echo "✅ (corriendo)"
    else
        echo "⚠️  Instalado pero no corriendo"
        echo "   Ejecuta: ollama serve"
        EXIT_CODE=1
    fi
else
    echo "❌ No instalado"
    echo "   Instala desde: https://ollama.ai/"
    EXIT_CODE=1
fi

# 6. Modelo Ollama
echo -n "Modelo llama3.1:8b: "
if ollama list 2>/dev/null | grep -q "llama3.1.*8b"; then
    echo "✅ (descargado)"
elif ollama list 2>/dev/null | grep -q "llama3.1"; then
    echo "⚠️  Otra versión de llama3.1 encontrada"
    echo "   Puedes usar la que tienes o descargar: ollama pull llama3.1:8b"
else
    echo "❌ No encontrado"
    echo "   Ejecuta: ollama pull llama3.1:8b"
    EXIT_CODE=1
fi

# 7. Maven wrapper
echo -n "Maven wrapper: "
if [ -f "./mvnw" ]; then
    echo "✅"
else
    echo "❌ mvnw no encontrado"
    echo "   ¿Estás en el directorio correcto?"
    EXIT_CODE=1
fi

# 8. jq (opcional)
echo -n "jq (opcional): "
if command -v jq > /dev/null 2>&1; then
    JQ_VERSION=$(jq --version 2>&1)
    echo "✅ ($JQ_VERSION)"
else
    echo "⚠️  No instalado (recomendado para ver JSON bonito)"
    echo "   Instala: brew install jq (macOS) o apt install jq (Linux)"
fi

echo ""
echo "================================================"

if [ $EXIT_CODE -eq 0 ]; then
    echo "🎉 ¡Todo listo!"
    echo ""
    echo "Siguiente paso:"
    echo "  ./mvnw spring-boot:run"
    echo ""
    echo "O usa el script de inicio rápido:"
    echo "  ./start.sh"
else
    echo "⚠️  Hay problemas que necesitan resolverse"
    echo ""
    echo "Revisa los errores arriba y consulta TROUBLESHOOTING.md"
fi

echo ""
exit $EXIT_CODE
