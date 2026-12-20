
# Stage 1: Build Spring Boot
FROM maven:3.9-eclipse-temurin-21 AS java-build

WORKDIR /app

COPY pom.xml .
COPY src ./src

RUN mvn clean package -DskipTests

# Stage 2: Run Java and Python together
FROM eclipse-temurin:21-jre-jammy

WORKDIR /app

RUN apt-get update && apt-get install -y --no-install-recommends \
    python3 python3-pip python3-venv \
    && rm -rf /var/lib/apt/lists/*

# Install Python dependencies in a virtual environment
RUN python3 -m venv /opt/venv
ENV PATH="/opt/venv/bin:$PATH"

COPY ai-python/requirements.txt /app/ai-python/requirements.txt

RUN pip install --no-cache-dir -r /app/ai-python/requirements.txt

# Copy application files
COPY ai-python /app/ai-python
COPY --from=java-build /app/target/*.jar /app/app.jar

COPY start.sh /app/start.sh
RUN chmod +x /app/start.sh

ENV RAG_HOST=127.0.0.1
ENV RAG_PORT=8001
ENV RAG_DATA_DIR=/var/data/rag

EXPOSE 8081

CMD ["/app/start.sh"]
