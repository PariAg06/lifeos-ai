#!/usr/bin/env bash
set -Eeuo pipefail

# Stop glibc from reserving many memory arenas per process.
export MALLOC_ARENA_MAX=2

echo "[LifeOS] Starting private Python RAG service..."
cd /app/ai-python
python /app/ai-python/main.py &
PYTHON_PID=$!

cleanup() {
  echo "[LifeOS] Stopping application processes..."
  kill "${JAVA_PID:-}" "${PYTHON_PID:-}" 2>/dev/null || true
}
trap cleanup SIGTERM SIGINT EXIT

# Do not start Spring until the internal RAG endpoint is listening.
for attempt in $(seq 1 60); do
  if python -c "import urllib.request; urllib.request.urlopen('http://127.0.0.1:${RAG_PORT:-8001}/health', timeout=1).read()" >/dev/null 2>&1; then
    break
  fi
  if ! kill -0 "$PYTHON_PID" 2>/dev/null; then
    echo "[LifeOS] Python RAG process exited during startup." >&2
    wait "$PYTHON_PID" || true
    exit 1
  fi
  if [ "$attempt" -eq 60 ]; then
    echo "[LifeOS] Python RAG service did not become healthy." >&2
    exit 1
  fi
  sleep 1
done

echo "[LifeOS] Starting Spring Boot on port ${PORT:-8081}..."
cd /app
java -Xms32m -Xmx128m -Xss512k -XX:+UseSerialGC -XX:MaxMetaspaceSize=160m \
  -XX:ReservedCodeCacheSize=48m -XX:TieredStopAtLevel=1 -XX:+ExitOnOutOfMemoryError \
  -jar /app/app.jar --server.port="${PORT:-8081}" &
JAVA_PID=$!

set +e
wait -n "$PYTHON_PID" "$JAVA_PID"
STATUS=$?
set -e
exit "$STATUS"
