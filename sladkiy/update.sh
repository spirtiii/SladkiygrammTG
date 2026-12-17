#!/usr/bin/env bash
# SladkiyGram: перенос мода на новую версию официального Telegram для Android.
#
#   bash sladkiy/update.sh <рабочая_папка>
#
# Что делает:
#   1. Узнаёт последний коммит DrKLO/Telegram и его версию (APP_VERSION_NAME).
#   2. Если он новее, чем в sladkiy/UPSTREAM, — клонирует его, накладывает sladkiy/sladkiy.patch
#      (git apply --3way, база — старый коммит из UPSTREAM).
#   3. Выставляет пакет и версию в gradle.properties, кладёт новый коммит поверх main этого репозитория.
#   4. Пушить НЕ пушит — это делает человек/агент после проверки (git push в папке WORK/up).
# Выход: 0 — обновление готово к пушу, 10 — обновлений нет, 20 — конфликты (см. WORK/up), прочее — ошибка.
set -euo pipefail

WORK="${1:-/tmp/sladkiy-update}"
MOD_URL="${MOD_URL:-https://github.com/spirtiii/SladkiygrammTG}"
UP_URL="https://github.com/DrKLO/Telegram"
HERE="$(cd "$(dirname "$0")" && pwd)"

read -r OLD_COMMIT OLD_VERSION < "$HERE/UPSTREAM"
NEW_COMMIT="$(git ls-remote "$UP_URL" HEAD | cut -f1)"
echo "Сейчас: $OLD_VERSION ($OLD_COMMIT)"
echo "Upstream HEAD: $NEW_COMMIT"
if [ "$NEW_COMMIT" = "$OLD_COMMIT" ] && [ "${FORCE:-0}" != "1" ]; then
  echo "Обновлений нет"; exit 10
fi

rm -rf "$WORK"; mkdir -p "$WORK"
git clone -q --depth 1 "$UP_URL" "$WORK/up"
cd "$WORK/up"
NEW_VERSION="$(grep '^APP_VERSION_NAME=' gradle.properties | cut -d= -f2)"
echo "Новая версия: $NEW_VERSION"
if [ "${FORCE:-0}" != "1" ] && [ "${ONLY_MAJOR:-1}" = "1" ] && [ "${NEW_VERSION%.*}" = "${OLD_VERSION%.*}" ]; then
  echo "Только мелкое обновление ($OLD_VERSION → $NEW_VERSION), пропускаю"; exit 10
fi

git fetch -q --depth 1 origin "$OLD_COMMIT"
git config user.name "spirtiii"
git config user.email "spirtiii@users.noreply.github.com"

STATUS=0
git apply --3way --binary "$HERE/sladkiy.patch" || STATUS=20

# gradle.properties — не из патча, а здесь, чтобы не было конфликтов на каждой версии
sed -i 's/^APP_PACKAGE=.*/APP_PACKAGE=com.spirtiii.sladkiygram/' gradle.properties
sed -i "s/^APP_VERSION_NAME=.*/APP_VERSION_NAME=${NEW_VERSION}-sladkiy/" gradle.properties
sed -i 's/-Xmx8g/-Xmx6g/' gradle.properties

# переносим папку sladkiy/ и обновляем метку версии
cp -r "$HERE" ./sladkiy
echo "$NEW_COMMIT $NEW_VERSION" > sladkiy/UPSTREAM

if [ "$STATUS" != "0" ]; then
  echo "КОНФЛИКТЫ при наложении патча. Исправь файлы в $WORK/up, потом: bash $WORK/up/sladkiy/finish.sh $WORK/up"
  exit 20
fi
bash ./sladkiy/finish.sh "$WORK/up"
