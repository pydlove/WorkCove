#!/bin/bash
set -euo pipefail

SCRIPT_DIR="$(cd "$(dirname "$0")" && pwd)"
PROJECT_DIR="$(cd "$SCRIPT_DIR/../.." && pwd)"
LOG_DIR="$PROJECT_DIR/log"
PID_FILE="$LOG_DIR/backend.pid"
LOG_FILE="$LOG_DIR/backend.log"
BUILD_LOG="$LOG_DIR/backend-build.log"
HEALTH_URL="http://127.0.0.1:8790/actuator/health"
BACKEND_LABEL="com.workcove.local.backend"
LAUNCHD_DOMAIN="gui/$(id -u)"
RELEASE_INFO="$PROJECT_DIR/workcove-desktop/release-info.json"

if [ -f "$RELEASE_INFO" ]; then
  export WORKCOVE_VERSION="${WORKCOVE_VERSION:-$(
    node -p "require(process.argv[1]).version" "$RELEASE_INFO"
  )}"
  export WORKCOVE_RELEASE_CODE="${WORKCOVE_RELEASE_CODE:-$(
    node -p "require(process.argv[1]).releaseCode" "$RELEASE_INFO"
  )}"
fi

mkdir -p "$LOG_DIR"

if command -v launchctl >/dev/null 2>&1 \
  && launchctl print "$LAUNCHD_DOMAIN/$BACKEND_LABEL" >/dev/null 2>&1; then
  if curl -fsS "$HEALTH_URL" >/dev/null 2>&1; then
    echo "后端服务已在运行 (launchd)"
    exit 0
  fi
  launchctl remove "$BACKEND_LABEL" >/dev/null 2>&1 || true
fi

if [ -f "$PID_FILE" ]; then
  PID="$(cat "$PID_FILE")"
  if kill -0 "$PID" 2>/dev/null; then
    echo "后端服务已在运行 (PID: $PID)"
    exit 0
  fi
  rm -f "$PID_FILE"
fi

if lsof -nP -iTCP:8790 -sTCP:LISTEN >/dev/null 2>&1; then
  echo "端口 8790 已被其他进程占用，请先运行 ./deploy/local/status.sh"
  exit 1
fi

JAR="$(find "$PROJECT_DIR/workcove-boot/target" -maxdepth 1 -type f \
  -name 'workcove-boot-*.jar' ! -name '*.original' 2>/dev/null | head -n 1)"

NEEDS_BUILD=false
if [ -z "$JAR" ] || [ ! -f "$JAR" ]; then
  NEEDS_BUILD=true
elif find "$PROJECT_DIR" \
  \( -path '*/target' -o -path '*/node_modules' -o -path '*/.git' -o -path '*/log' \) -prune -o \
  -type f \( \
    -name '*.java' -o \
    -name '*.xml' -o \
    -name '*.yml' -o \
    -name '*.yaml' -o \
    -name '*.sql' \
  \) -newer "$JAR" -print -quit | grep -q .; then
  NEEDS_BUILD=true
fi

if [ "$NEEDS_BUILD" = true ]; then
  echo "后端源码已更新，正在构建..."
  (
    cd "$PROJECT_DIR"
    mvn -q -DskipTests clean package
  ) >>"$BUILD_LOG" 2>&1
  JAR="$(find "$PROJECT_DIR/workcove-boot/target" -maxdepth 1 -type f \
    -name 'workcove-boot-*.jar' ! -name '*.original' | head -n 1)"
fi

if [ -z "$JAR" ] || [ ! -f "$JAR" ]; then
  echo "后端 JAR 不存在，构建日志: $BUILD_LOG"
  exit 1
fi

{
  printf '\n[%s] starting backend\n' "$(date '+%Y-%m-%d %H:%M:%S')"
  echo "jar: $JAR"
} >>"$LOG_FILE"

nohup java -jar "$JAR" >>"$LOG_FILE" 2>&1 &
PID=$!
echo "$PID" >"$PID_FILE"

for _ in {1..30}; do
  if curl -fsS "$HEALTH_URL" >/dev/null 2>&1; then
    echo "后端服务启动成功 (PID: $PID)"
    echo "日志: $LOG_FILE"
    exit 0
  fi
  if ! kill -0 "$PID" 2>/dev/null; then
    echo "后端服务启动失败，最近日志:"
    tail -n 30 "$LOG_FILE"
    rm -f "$PID_FILE"
    exit 1
  fi
  sleep 1
done

echo "后端服务未在 30 秒内就绪，请查看日志: $LOG_FILE"
exit 1
