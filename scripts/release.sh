#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."

if ! command -v gh >/dev/null 2>&1; then
  if [ -x "$HOME/tools/bin/gh" ]; then
    export PATH="$HOME/tools/bin:$PATH"
  else
    echo "ОШИБКА: gh CLI не найден" >&2
    exit 1
  fi
fi

version=$(awk '
  /<artifactId>task-manager<\/artifactId>/ { seen=1; next }
  seen && /<version>/ {
    line=$0
    sub(/.*<version>/, "", line)
    sub(/<\/version>.*/, "", line)
    print line
    exit
  }
' pom.xml)
tag="v${version}"
title="${1:-$tag}"
notes="${2:-}"

if [ -z "$notes" ]; then
  notes=$(git log -1 --pretty=%B)
fi

branch=$(git rev-parse --abbrev-ref HEAD)
local_sha=$(git rev-parse HEAD)
remote_sha=$(git ls-remote origin "refs/heads/$branch" | awk '{print $1}')
if [ "$local_sha" != "$remote_sha" ]; then
  echo "ОШИБКА: HEAD ($local_sha) не отправлен в origin/$branch ($remote_sha). Сначала выполните git push." >&2
  exit 1
fi

if gh release view "$tag" >/dev/null 2>&1; then
  echo "ОШИБКА: релиз $tag уже существует" >&2
  exit 1
fi
if git rev-parse -q --verify "refs/tags/$tag" >/dev/null; then
  echo "ОШИБКА: тег $tag уже существует локально" >&2
  exit 1
fi

git tag -a "$tag" -m "$title" -m "$notes"
git push origin "refs/tags/$tag"
gh release create "$tag" --title "$title" --notes "$notes" --verify-tag
echo "Релиз $tag создан: $title"
