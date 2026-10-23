
package com.lifeos.lifeos.ai.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.lifeos.lifeos.ai.dto.AISummaryResponse;
import com.lifeos.lifeos.document.entity.Document;
import com.lifeos.lifeos.document.entity.DocumentContent;
import com.lifeos.lifeos.document.repository.DocumentContentRepository;
import com.lifeos.lifeos.document.repository.DocumentRepository;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
public class AISummaryService {

    private final DocumentRepository documentRepository;
    private final DocumentContentRepository documentContentRepository;
    private final ObjectMapper objectMapper;
    private final AIProvider aiProvider;

    public AISummaryService(
            DocumentRepository documentRepository,
            DocumentContentRepository documentContentRepository,
            ObjectMapper objectMapper,
            AIProvider aiProvider
    ) {
        this.documentRepository = documentRepository;
        this.documentContentRepository = documentContentRepository;
        this.objectMapper = objectMapper;
        this.aiProvider = aiProvider;
    }

    public AISummaryResponse summarize(
            UUID userId,
            UUID documentId
    ) {

        // 1. Find document
        Document document = documentRepository
                .findById(documentId)
                .orElseThrow(() ->
                        new IllegalArgumentException(
                                "Document not found"
                        )
                );

        // 2. Check document ownership
        if (!document.getUser().getId().equals(userId)) {
            throw new IllegalArgumentException(
                    "You do not have access to this document"
            );
        }

        // 3. Retrieve extracted document text
        List<DocumentContent> contents =
                documentContentRepository
                        .findByDocumentIdOrderByPageNumberAsc(
                                documentId
                        );

        if (contents.isEmpty()) {
            throw new IllegalArgumentException(
                    "Document text has not been extracted yet"
            );
        }

        // 4. Combine text from all pages
        String documentText = contents.stream()
                .map(DocumentContent::getContent)
                .filter(content ->
                        content != null && !content.isBlank()
                )
                .collect(Collectors.joining("\n\n"));

        if (documentText.isBlank()) {
            throw new IllegalArgumentException(
                    "Document contains no readable text"
            );
        }

        // 5. Build the AI prompt
        String prompt = """
                You are a document summarization assistant.

                Summarize the document provided below.

                IMPORTANT:
                - Use ONLY information present in the document.
                - Do not invent facts.
                - Do not assume information that is not present.
                - Keep the summary concise but useful.
                - Extract the most important facts as key points.
                - If something is unclear or missing, do not make it up.
                - Return only valid JSON.
                - Do not include Markdown code fences or explanations.

                Return JSON in exactly this structure:

                {
                  "summary": "A concise summary of the document",
                  "keyPoints": [
                    "Important point 1",
                    "Important point 2",
                    "Important point 3"
                  ]
                }

                DOCUMENT:
                --------------------
                %s
                --------------------
                """.formatted(documentText);

        // 6. Call the configured AI provider (Gemini)
        String aiOutput = aiProvider.generate(prompt);

        // 7. Check the AI response
        if (aiOutput == null || aiOutput.isBlank()) {
            throw new IllegalStateException(
                    "AI returned an empty response"
            );
        }

        // 8. Clean and parse the JSON response
        try {
            String cleanedOutput = cleanJsonResponse(aiOutput);

            AIResponse aiResponse = objectMapper.readValue(
                    cleanedOutput,
                    AIResponse.class
            );

            // Validate required fields
            if (aiResponse.summary() == null
                    || aiResponse.keyPoints() == null) {
                throw new IllegalStateException(
                        "AI response is missing summary or keyPoints"
                );
            }

            return new AISummaryResponse(
                    documentId,
                    aiResponse.summary(),
                    aiResponse.keyPoints()
            );

        } catch (Exception e) {
            throw new IllegalStateException(
                    "Failed to parse AI response as JSON",
                    e
            );
        }
    }

    /**
     * Removes Markdown code fences when the AI wraps
     * its JSON response in ```json ... ```.
     */
    private String cleanJsonResponse(String response) {
        String cleaned = response.trim();

        // Remove opening code fence, such as ```json
        if (cleaned.startsWith("```")) {
            int firstNewLine = cleaned.indexOf('\n');

            if (firstNewLine != -1) {
                cleaned = cleaned.substring(firstNewLine + 1);
            }
        }

        // Remove closing code fence
        if (cleaned.endsWith("```")) {
            cleaned = cleaned.substring(
                    0,
                    cleaned.length() - 3
            );
        }

        return cleaned.trim();
    }

    // Represents the JSON structure returned by the AI
    private record AIResponse(
            String summary,
            List<String> keyPoints
    ) {
    }
}
