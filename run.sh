#!/usr/bin/env bash
# Запуск менеджера задач в dev-режиме
set -euo pipefail
cd "$(dirname "$0")"

if ! command -v java >/dev/null 2>&1; then
  export JAVA_HOME="${JAVA_HOME:-$HOME/tools/jdk25}"
  export PATH="$JAVA_HOME/bin:$PATH"
fi
if ! command -v mvn >/dev/null 2>&1; then
  export PATH="$HOME/tools/maven/bin:$PATH"
fi

exec mvn spring-boot:run "$@"
