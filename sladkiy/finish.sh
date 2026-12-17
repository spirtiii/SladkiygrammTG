#!/usr/bin/env bash
# SladkiyGram: завершение обновления (после update.sh или после ручного исправления конфликтов).
#   bash sladkiy/finish.sh <папка_up>
set -euo pipefail
UP="$1"
MOD_URL="${MOD_URL:-https://github.com/spirtiii/SladkiygrammTG}"
cd "$UP"
read -r NEW_COMMIT NEW_VERSION < sladkiy/UPSTREAM
if git diff --name-only --diff-filter=U | grep -q .; then echo "Ещё есть конфликты"; exit 20; fi
if grep -rIl '^<<<<<<< ' --include=*.java --include=*.xml --include=*.gradle . 2>/dev/null | grep -q .; then
  echo "В файлах остались метки конфликтов <<<<<<<"; exit 20
fi
git add -A
# новый патч относительно новой версии Telegram
git diff --cached --binary "$NEW_COMMIT" -- . ':(exclude)gradle.properties' ':(exclude)sladkiy' > sladkiy/sladkiy.patch
git add -A
git fetch -q --depth 1 "$MOD_URL" main
TREE="$(git write-tree)"
COMMIT="$(git commit-tree "$TREE" -p FETCH_HEAD -m "SladkiyGram: обновление до Telegram $NEW_VERSION")"
git checkout -q -B main "$COMMIT"
git remote set-url origin "$MOD_URL"
echo "Готово: $COMMIT. Пуш: git -C $UP -c push.negotiate=true push origin main"
