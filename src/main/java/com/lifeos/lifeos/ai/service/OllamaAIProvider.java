
package com.lifeos.lifeos.ai.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;

@Service
public class OllamaAIProvider extends AIProvider {

    private final ObjectMapper objectMapper;
    private final String apiKey;
    private final String model;
    private final HttpClient httpClient;

    public OllamaAIProvider(
            ObjectMapper objectMapper,
            @Value("${gemini.api-key}") String apiKey,
            @Value("${gemini.model:gemini-3.8-flash}") String model) {

        this.objectMapper = objectMapper;
        this.apiKey = apiKey;
        this.model = model;
        this.httpClient = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(20))
                .build();
    }

    @Override
    public String generate(String prompt) {

        try {
            // Build the Gemini request body.

            var requestJson = objectMapper.createObjectNode();

            var parts = objectMapper.createArrayNode();
            parts.add(objectMapper.createObjectNode().put("text", prompt));

            var content = objectMapper.createObjectNode();
            content.set("parts", parts);

            var contents = objectMapper.createArrayNode();
            contents.add(content);

            requestJson.set("contents", contents);

            String requestBody = objectMapper.writeValueAsString(requestJson);


            // Send the request to Gemini.
            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(
                            "https://generativelanguage.googleapis.com/v1beta/models/"
                                    + model + ":generateContent"))
                    .timeout(Duration.ofSeconds(90))
                    .header("Content-Type", "application/json")
                    .header("x-goog-api-key", apiKey)
                    .POST(HttpRequest.BodyPublishers.ofString(requestBody))
                    .build();

            HttpResponse<String> response = httpClient.send(
                    request,
                    HttpResponse.BodyHandlers.ofString()
            );

            if (response.statusCode() != 200) {
                throw new RuntimeException(
                        "Gemini returned HTTP " + response.statusCode()
                                + ": " + response.body()
                );
            }

            JsonNode json = objectMapper.readTree(response.body());

            JsonNode textNode = json.path("candidates")
                    .path(0)
                    .path("content")
                    .path("parts")
                    .path(0)
                    .path("text");

            if (textNode.isMissingNode() || textNode.isNull()) {
                throw new RuntimeException(
                        "Gemini returned no text. Response: " + response.body()
                );
            }

            return textNode.asText();

        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new RuntimeException("Gemini request was interrupted", e);

        } catch (Exception e) {
            throw new RuntimeException("Failed to communicate with Gemini", e);
        }
    }
}
