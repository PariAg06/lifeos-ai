
#!/bin/bash
set -e

echo "Starting LifeOS Python RAG service..."

cd /app/ai-python
python3 main.py &
PYTHON_PID=$!

echo "Starting LifeOS Spring Boot..."

cd /app
java -jar app.jar --server.port="${PORT:-8081}" &
JAVA_PID=$!

# Stop both processes if either exits
cleanup() {
    kill "$PYTHON_PID" "$JAVA_PID" 2>/dev/null || true
}

trap cleanup SIGTERM SIGINT

wait -n "$PYTHON_PID" "$JAVA_PID"
STATUS=$?

cleanup
exit "$STATUS"
