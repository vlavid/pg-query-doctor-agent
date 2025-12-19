#!/bin/bash

# Script de verificación del setup para deterministic-agent

echo "🔍 Verificando setup de deterministic-agent..."
echo "============================================"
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

# 2. Docker (Necesario para Testcontainers)
echo -n "Docker: "
if docker ps > /dev/null 2>&1; then
    DOCKER_VERSION=$(docker --version | cut -d' ' -f3 | tr -d ',')
    echo "✅ ($DOCKER_VERSION)"
else
    echo "❌ Docker no está corriendo"
    echo "   Inicia Docker Desktop o ejecuta: systemctl start docker"
    EXIT_CODE=1
fi

# 3. Ollama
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

# 4. Modelo Ollama
echo -n "Modelo qwen2.5:7b: "
if ollama list 2>/dev/null | grep -q "qwen2.5.*7b"; then
    echo "✅ (descargado)"
elif ollama list 2>/dev/null | grep -q "qwen2.5"; then
    echo "⚠️  Otra versión de qwen2.5 encontrada"
    echo "   Puedes usar la que tienes o descargar: ollama pull qwen2.5:7b"
else
    echo "❌ No encontrado"
    echo "   Ejecuta: ollama pull qwen2.5:7b"
    EXIT_CODE=1
fi

# 5. Maven wrapper
echo -n "Maven wrapper: "
if [ -f "./mvnw" ]; then
    echo "✅"
else
    echo "❌ mvnw no encontrado"
    echo "   ¿Estás en el directorio correcto?"
    EXIT_CODE=1
fi

echo ""
echo "============================================"

if [ $EXIT_CODE -eq 0 ]; then
    echo "🎉 ¡Todo listo!"
    echo ""
    echo "Siguiente paso:"
    echo "  ./start.sh"
else
    echo "⚠️  Hay problemas que necesitan resolverse"
    echo ""
    echo "Revisa los errores arriba."
fi

echo ""
exit $EXIT_CODE
