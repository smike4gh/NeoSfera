#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."

part="${1:-patch}"
case "$part" in
  major|minor|patch) ;;
  *) echo "Использование: $0 major|minor|patch" >&2; exit 2 ;;
esac

if [ ! -f pom.xml ]; then
  echo "pom.xml не найден" >&2
  exit 1
fi

current=$(awk '
  /<artifactId>task-manager<\/artifactId>/ { seen=1; next }
  seen && /<version>/ {
    line=$0
    sub(/.*<version>/, "", line)
    sub(/<\/version>.*/, "", line)
    print line
    exit
  }
' pom.xml)

if [ -z "$current" ]; then
  echo "Не удалось найти версию проекта в pom.xml" >&2
  exit 1
fi
if ! [[ "$current" =~ ^([0-9]+)\.([0-9]+)\.([0-9]+)$ ]]; then
  echo "Версия '$current' не в формате X.Y.Z" >&2
  exit 1
fi

major="${BASH_REMATCH[1]}"
minor="${BASH_REMATCH[2]}"
patch="${BASH_REMATCH[3]}"

case "$part" in
  major) major=$((major + 1)); minor=0; patch=0 ;;
  minor) minor=$((minor + 1)); patch=0 ;;
  patch) patch=$((patch + 1)) ;;
esac

new="$major.$minor.$patch"
tmp=$(mktemp)
awk -v new="$new" '
  /<artifactId>task-manager<\/artifactId>/ { seen=1; print; next }
  seen && !done && /<version>/ {
    sub(/<version>[^<]+<\/version>/, "<version>" new "</version>")
    done=1
  }
  { print }
' pom.xml > "$tmp"
mv "$tmp" pom.xml
echo "Версия: $current -> $new ($part)"
