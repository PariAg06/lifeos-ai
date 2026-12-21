package com.lifeos.lifeos.ai.service;

import tools.jackson.databind.JsonNode;
import com.lifeos.lifeos.ai.dto.AISummaryResponse;
import com.lifeos.lifeos.document.entity.Document;
import com.lifeos.lifeos.document.repository.DocumentRepository;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Service
public class AISummaryService {

    private final DocumentRepository documentRepository;
    private final PythonRagClient pythonRagClient;

    public AISummaryService(DocumentRepository documentRepository, PythonRagClient pythonRagClient) {
        this.documentRepository = documentRepository;
        this.pythonRagClient = pythonRagClient;
    }

    public AISummaryResponse summarize(UUID userId, UUID documentId) {
        Document document = documentRepository.findById(documentId)
                .orElseThrow(() -> new IllegalArgumentException("Document not found"));
        if (!document.getUser().getId().equals(userId)) {
            throw new IllegalArgumentException("You do not have access to this document");
        }

        JsonNode result = pythonRagClient.summarize(documentId.toString());
        String summary = result.path("summary").asString("");
        if (summary.isBlank()) {
            throw new IllegalStateException("The AI service returned an empty summary");
        }

        List<String> keyPoints = new ArrayList<>();
        JsonNode points = result.path("keyPoints");
        if (points.isArray()) {
            points.forEach(point -> keyPoints.add(point.asString("")));
        }
        return new AISummaryResponse(documentId, summary, keyPoints);
    }
}
