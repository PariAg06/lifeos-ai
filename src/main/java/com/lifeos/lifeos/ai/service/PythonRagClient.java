package com.lifeos.lifeos.ai.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.util.Map;

/** HTTP client for the private Python/LangChain RAG process. */
@Component
public class PythonRagClient {

    private final RestClient restClient;
    private final ObjectMapper objectMapper;

    public PythonRagClient(
            RestClient.Builder builder,
            ObjectMapper objectMapper,
            @Value("${ai.python.base-url:http://127.0.0.1:8001}") String baseUrl) {
        this.restClient = builder.baseUrl(baseUrl).build();
        this.objectMapper = objectMapper;
    }

    private JsonNode postJson(String path, Map<String, String> payload) {
        try {
            // Send a concrete byte[] so the HTTP client can calculate Content-Length.
            // This avoids an ambiguous/streamed request body at the Python stdlib server.
            byte[] json = objectMapper.writeValueAsBytes(payload);
            return restClient.post()
                    .uri(path)
                    .contentType(MediaType.APPLICATION_JSON)
                    .contentLength(json.length)
                    .body(json)
                    .retrieve()
                    .body(JsonNode.class);
        } catch (JsonProcessingException exception) {
            throw new IllegalStateException("Could not serialize RAG request", exception);
        }
    }

    public JsonNode ingest(String documentId, String fileName, String fileBase64) {
        return postJson("/ingest", Map.of(
                "document_id", documentId,
                "file_name", fileName,
                "file_base64", fileBase64));
    }

    public JsonNode ask(String documentId, String question) {
        return postJson("/ask", Map.of(
                "document_id", documentId,
                "question", question));
    }

    public JsonNode summarize(String documentId) {
        return postJson("/summarize", Map.of("document_id", documentId));
    }

    public JsonNode getDocumentText(String documentId) {
        return postJson("/pages", Map.of("document_id", documentId));
    }
}
