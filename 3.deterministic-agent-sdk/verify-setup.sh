#!/bin/bash

# Script de verificación del setup para deterministic-agent-sdk

set -euo pipefail

echo "🔍 Verificando setup de deterministic-agent-sdk..."
echo "==============================================="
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
  echo "   Inicia Docker Desktop"
  EXIT_CODE=1
fi

# 3. Copilot CLI
# Este repo usa el binario 'copilot' (Copilot CLI) en modo no interactivo: copilot -p "...".
echo -n "Copilot CLI (binario 'copilot'): "
if command -v copilot > /dev/null 2>&1; then
  COPILOT_VERSION=$(copilot --version 2>/dev/null | head -n 1 || true)
  if [ -n "$COPILOT_VERSION" ]; then
    echo "✅ ($COPILOT_VERSION)"
  else
    echo "✅ (instalado)"
  fi
else
  echo "❌ No instalado"
  echo "   Instala GitHub Copilot CLI y vuelve a intentar."
  EXIT_CODE=1
fi

# 4. GitHub auth (best effort)
echo -n "GitHub auth (gh): "
if command -v gh > /dev/null 2>&1; then
  if gh auth status > /dev/null 2>&1; then
    echo "✅ (ok)"
  else
    echo "⚠️  gh instalado pero no autenticado"
    echo "   Ejecuta: gh auth login"
  fi
else
  echo "⚠️  gh no está instalado (recomendado)"
fi

# 5. Maven wrapper
echo -n "Maven wrapper: "
if [ -f "./mvnw" ]; then
  echo "✅"
else
  echo "❌ mvnw no encontrado"
  EXIT_CODE=1
fi

echo ""
echo "==============================================="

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
