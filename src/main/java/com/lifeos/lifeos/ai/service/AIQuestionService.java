package com.lifeos.lifeos.ai.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.lifeos.lifeos.ai.dto.AIQuestionResponse;
import com.lifeos.lifeos.document.entity.Document;
import com.lifeos.lifeos.document.repository.DocumentRepository;
import org.springframework.stereotype.Service;

import java.util.UUID;

@Service
public class AIQuestionService {

    private final DocumentRepository documentRepository;
    private final PythonRagClient pythonRagClient;

    public AIQuestionService(DocumentRepository documentRepository, PythonRagClient pythonRagClient) {
        this.documentRepository = documentRepository;
        this.pythonRagClient = pythonRagClient;
    }

    public AIQuestionResponse ask(UUID userId, UUID documentId, String question) {
        if (question == null || question.isBlank()) {
            throw new IllegalArgumentException("Question cannot be empty");
        }

        Document document = findOwnedDocument(userId, documentId);
        JsonNode result = pythonRagClient.ask(document.getId().toString(), question.trim());

        String answer = result.path("answer").asText();
        String source = result.path("source").asText("No source metadata returned");
        if (answer.isBlank()) {
            throw new IllegalStateException("The AI service returned an empty answer");
        }
        return new AIQuestionResponse(answer, source);
    }

    private Document findOwnedDocument(UUID userId, UUID documentId) {
        Document document = documentRepository.findById(documentId)
                .orElseThrow(() -> new IllegalArgumentException("Document not found"));
        if (!document.getUser().getId().equals(userId)) {
            throw new IllegalArgumentException("You do not have access to this document");
        }
        return document;
    }
}
