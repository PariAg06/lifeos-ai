# Build the Spring Boot application.
FROM maven:3.9-eclipse-temurin-21 AS java-build
WORKDIR /build
COPY pom.xml .
COPY src ./src
RUN mvn -B -DskipTests clean package

# One runtime image contains the Java app and its private Python RAG process.
FROM eclipse-temurin:21-jre-jammy
WORKDIR /app

RUN apt-get update && apt-get install -y --no-install-recommends \\
      python3 python3-pip python3-venv libgomp1 ca-certificates \\
    && rm -rf /var/lib/apt/lists/*

RUN python3 -m venv /opt/venv
ENV PATH="/opt/venv/bin:$PATH" \\
    PYTHONUNBUFFERED=1 \\
    RAG_HOST=127.0.0.1 \\
    RAG_PORT=8001 \\
    RAG_DATA_DIR=/var/data/rag \\
    UPLOAD_DIR=/var/data/uploads

COPY ai-python/requirements.txt /app/ai-python/requirements.txt
RUN pip install --no-cache-dir --upgrade pip && \\
    pip install --no-cache-dir -r /app/ai-python/requirements.txt

# Download the embedding model at build time, not during the first user request.
RUN python -c "from chromadb.utils.embedding_functions import ONNXMiniLM_L6_V2 as M; M()(['warmup'])"

COPY ai-python/ /app/ai-python/
COPY --from=java-build /build/target/*.jar /app/app.jar
COPY start.sh /app/start.sh
RUN chmod +x /app/start.sh && mkdir -p /var/data/rag /var/data/uploads

EXPOSE 8081
CMD ["/app/start.sh"]
