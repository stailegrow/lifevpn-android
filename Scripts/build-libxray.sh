#!/usr/bin/env bash
# Собирает нативную библиотеку ядра (libXray.aar, обёртка над Xray-core
# через gomobile) и кладёт её в app/libs/.
#
# Требует доступа к официальным Go-модулям, GitHub и установленного NDK.
# Версии закреплены в XRAY_VERSION и LIBXRAY_COMMIT рядом с проектом.
#
# Зависимости: git, go (golang.org), python3 и Android NDK — его ставит
# сама Android Studio: Settings → Languages & Frameworks → Android SDK →
# вкладка SDK Tools → отметь "NDK (Side by side)" и "CMake" → Apply.
set -euo pipefail

ROOT="$(cd "$(dirname "$0")/.." && pwd)"
DEST="${ROOT}/app/libs"
LIBXRAY_REF="$(tr -d '[:space:]' < "${ROOT}/LIBXRAY_COMMIT")"
CACHE="${HOME}/Library/Caches/lifevpn/libxray-src-${LIBXRAY_REF}"

log() { echo "$1" >&2; }

for tool in git go python3; do
  command -v "$tool" >/dev/null 2>&1 || { log "Не найден '$tool' — установи его и запусти скрипт снова."; exit 1; }
done

# gomobile bind компилирует Java-обвязку через javac — ему нужен JDK.
# Ловушка: на голом маке "java" на PATH обычно ЕСТЬ — это системная
# заглушка /usr/bin/java, которая существует как файл (command -v её
# находит), но при запуске только показывает диалог "скачай Java с
# java.com" и падает. Поэтому command -v тут не годится — реального JDK
# от Android Studio (JBR) она не заменяет, ищем его сами и проверяем
# рабочим вызовом, а не просто наличием файла.
JAVA_HOME_CANDIDATE="$(/usr/libexec/java_home 2>/dev/null || true)"
if [ -z "$JAVA_HOME_CANDIDATE" ] || [ ! -x "${JAVA_HOME_CANDIDATE}/bin/java" ]; then
  for candidate in \
    "/Applications/Android Studio.app/Contents/jbr/Contents/Home" \
    "/Applications/Android Studio.app/Contents/jre/Contents/Home"; do
    if [ -x "${candidate}/bin/java" ]; then
      JAVA_HOME_CANDIDATE="$candidate"
      break
    fi
  done
fi
if [ -n "$JAVA_HOME_CANDIDATE" ]; then
  export JAVA_HOME="$JAVA_HOME_CANDIDATE"
  export PATH="${JAVA_HOME}/bin:${PATH}"
fi
if ! java -version >/dev/null 2>&1; then
  log "Не нашёл рабочую Java (javac) — она нужна gomobile для сборки Java-обвязки."
  log "У macOS на PATH часто есть заглушка /usr/bin/java, которая ничего не"
  log "запускает, а только предлагает скачать Java с java.com — это не то."
  log "Обычно рабочий JDK уже есть внутри Android Studio.app; если он не"
  log "нашёлся по стандартному пути (/Applications/Android Studio.app) —"
  log "поставь любой JDK 17+, например: brew install openjdk@17, и запусти снова."
  exit 1
fi

# gomobile ищет NDK внутри Android SDK. Если ANDROID_HOME не задан в шелле
# (обычная ситуация для голого Терминала — его выставляет только сама
# Android Studio), берём путь из local.properties, который она сама создаёт
# при первом открытии проекта.
if [ -z "${ANDROID_HOME:-}" ]; then
  PROPS="${ROOT}/local.properties"
  if [ -f "$PROPS" ]; then
    SDK_DIR="$(sed -n 's/^sdk\.dir=//p' "$PROPS" | tail -1)"
    [ -n "$SDK_DIR" ] && export ANDROID_HOME="$SDK_DIR"
  fi
fi
if [ -z "${ANDROID_HOME:-}" ] || [ ! -d "${ANDROID_HOME:-/nonexistent}" ]; then
  log "Не нашёл Android SDK (ANDROID_HOME). Открой проект в Android Studio хотя бы"
  log "один раз, чтобы она создала local.properties, и запусти скрипт снова."
  exit 1
fi
if [ -z "$(ls -d "${ANDROID_HOME}"/ndk/*/ 2>/dev/null)" ]; then
  log "Не нашёл Android NDK в ${ANDROID_HOME}/ndk."
  log "Поставь его: Android Studio → Settings → Languages & Frameworks → Android SDK →"
  log "вкладка SDK Tools → отметь \"NDK (Side by side)\" и \"CMake\" → Apply."
  exit 1
fi
log "Android SDK: ${ANDROID_HOME}"

mkdir -p "$CACHE" "$DEST"
if [ -d "${CACHE}/.git" ]; then
  [ "$(git -C "$CACHE" rev-parse HEAD)" = "$LIBXRAY_REF" ] || { log "Неверная ревизия в $CACHE"; exit 1; }
  [ -z "$(git -C "$CACHE" status --porcelain --untracked-files=no)" ] || { log "Изменённые исходники в $CACHE"; exit 1; }
else
  git init "$CACHE" >&2
  git -C "$CACHE" remote add origin https://github.com/XTLS/libXray.git
  git -C "$CACHE" fetch --depth 1 origin "$LIBXRAY_REF" >&2
  git -C "$CACHE" checkout --detach FETCH_HEAD >&2
fi

export GOBIN="${CACHE}/.life-tools"
mkdir -p "$GOBIN"
export PATH="${GOBIN}:${PATH}"

log "Ставлю инструменты сборки (gomobile) и компилирую под Android — это"
log "тянет Go-модули и исходники Xray-core; первый раз может занять 10-20 минут."
( cd "$CACHE"
  export LIBXRAY_GOMOBILE_VERSION="$(go list -m -f '{{.Version}}' golang.org/x/mobile)"
  EXPECTED_CORE="$(tr -d '[:space:]' < "${ROOT}/XRAY_CORE_VERSION")"
  ACTUAL_CORE="$(go list -m -f '{{.Version}}' github.com/xtls/xray-core)"
  [ "$ACTUAL_CORE" = "$EXPECTED_CORE" ] || { log "libXray использует другое ядро: $ACTUAL_CORE"; exit 1; }
  go install "golang.org/x/mobile/cmd/gomobile@${LIBXRAY_GOMOBILE_VERSION}"
  go install "golang.org/x/mobile/cmd/gobind@${LIBXRAY_GOMOBILE_VERSION}"
  gomobile init
  gomobile bind -target android/arm64 -androidapi 21 -trimpath \
    '-ldflags=-checklinkname=0 -s -w -buildid= -extldflags=-Wl,-z,max-page-size=16384' \
    -o "${CACHE}/libXray.aar"
)

if [ ! -f "${CACHE}/libXray.aar" ]; then
  log "Сборка отработала без ошибки, но libXray.aar не появился — что-то сломалось выше."
  exit 1
fi

cp "${CACHE}/libXray.aar" "${DEST}/libXray.aar"
[ -f "${CACHE}/libXray-sources.jar" ] && cp "${CACHE}/libXray-sources.jar" "${DEST}/libXray-sources.jar"

log ""
log "Готово: ${DEST}/libXray.aar"
log "Дальше: в Android Studio — File → Sync Project with Gradle Files, потом обычная сборка."
