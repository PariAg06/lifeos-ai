
# ==========================================
# Stage 1: Build Spring Boot application
# ==========================================
FROM maven:3.9-eclipse-temurin-21 AS java-build

WORKDIR /build

COPY pom.xml .
COPY src ./src

RUN mvn -B -DskipTests clean package


# ==========================================
# Stage 2: Single runtime container
# ==========================================
FROM eclipse-temurin:21-jre-jammy

WORKDIR /app

# Install Python and required system libraries
RUN apt-get update && apt-get install -y --no-install-recommends \
    python3 \
    python3-pip \
    python3-venv \
    libgomp1 \
    ca-certificates \
    && rm -rf /var/lib/apt/lists/*

# Create Python virtual environment
RUN python3 -m venv /opt/venv

# Environment configuration
ENV PATH="/opt/venv/bin:$PATH"
ENV PYTHONUNBUFFERED=1
ENV RAG_HOST=127.0.0.1
ENV RAG_PORT=8001
ENV RAG_DATA_DIR=/var/data/rag
ENV UPLOAD_DIR=/var/data/uploads

# Install Python dependencies
COPY ai-python/requirements.txt /app/ai-python/requirements.txt

RUN pip install --no-cache-dir --upgrade pip && \
    pip install --no-cache-dir -r /app/ai-python/requirements.txt

# Copy Python RAG application
COPY ai-python/ /app/ai-python/

# Copy compiled Spring Boot JAR
COPY --from=java-build /build/target/*.jar /app/app.jar

# Copy startup script
COPY start.sh /app/start.sh

RUN chmod +x /app/start.sh && \
    mkdir -p /var/data/rag /var/data/uploads

# Render public application port
EXPOSE 8081

# Start Python and Spring Boot together
CMD ["/app/start.sh"]
