package com.lifeos.lifeos.ai.service;

import com.fasterxml.jackson.databind.JsonNode;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.util.Map;

/** Small HTTP client that delegates every RAG operation to the Python/LangChain service. */
@Component
public class PythonRagClient {

    private final RestClient restClient;

    public PythonRagClient(
            RestClient.Builder builder,
            @Value("${ai.python.base-url}") String baseUrl) {
        this.restClient = builder.baseUrl(baseUrl).build();
    }

    public JsonNode ingest(String documentId, String fileName, String fileBase64) {
        return restClient.post()
                .uri("/ingest")
                .contentType(MediaType.APPLICATION_JSON)
                .body(Map.of(
                        "document_id", documentId,
                        "file_name", fileName,
                        "file_base64", fileBase64))
                .retrieve()
                .body(JsonNode.class);
    }

    public JsonNode ask(String documentId, String question) {
        return restClient.post()
                .uri("/ask")
                .contentType(MediaType.APPLICATION_JSON)
                .body(Map.of("document_id", documentId, "question", question))
                .retrieve()
                .body(JsonNode.class);
    }

    public JsonNode summarize(String documentId) {
        return restClient.post()
                .uri("/summarize")
                .contentType(MediaType.APPLICATION_JSON)
                .body(Map.of("document_id", documentId))
                .retrieve()
                .body(JsonNode.class);
    }
    public JsonNode getDocumentText(String documentId) {
        return restClient.post()
                .uri("/pages")
                .contentType(MediaType.APPLICATION_JSON)
                .body(Map.of("document_id", documentId))
                .retrieve()
                .body(JsonNode.class);
    }
}
