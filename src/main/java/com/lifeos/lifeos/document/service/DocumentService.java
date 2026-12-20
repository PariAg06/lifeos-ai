package com.lifeos.lifeos.document.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.lifeos.lifeos.ai.service.PythonRagClient;
import com.lifeos.lifeos.document.dto.DocumentContentResponse;
import com.lifeos.lifeos.document.entity.Document;
import com.lifeos.lifeos.document.entity.DocumentStatus;
import com.lifeos.lifeos.document.repository.DocumentRepository;
import com.lifeos.lifeos.user.entity.User;
import com.lifeos.lifeos.user.repository.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.UUID;

@Service
public class DocumentService {

    private final DocumentRepository documentRepository;
    private final UserRepository userRepository;
    private final StorageService storageService;
    private final PythonRagClient pythonRagClient;

    public DocumentService(DocumentRepository documentRepository,
                           UserRepository userRepository,
                           StorageService storageService,
                           PythonRagClient pythonRagClient) {
        this.documentRepository = documentRepository;
        this.userRepository = userRepository;
        this.storageService = storageService;
        this.pythonRagClient = pythonRagClient;
    }

    public Document uploadDocument(UUID userId, MultipartFile file) throws IOException {
        validateFile(file);
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new IllegalArgumentException("User not found"));

        String storageKey = storageService.store(file);
        Document document = new Document();
        document.setUser(user);
        document.setFileName(file.getOriginalFilename());
        document.setFileType(file.getContentType());
        document.setFileSize(file.getSize());
        document.setStorageKey(storageKey);
        document.setStatus(DocumentStatus.UPLOADED);
        return documentRepository.save(document);
    }

    private void validateFile(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new IllegalArgumentException("File must not be empty");
        }
        if (!"application/pdf".equalsIgnoreCase(file.getContentType())) {
            throw new IllegalArgumentException("Only PDF files are allowed");
        }
        if (file.getSize() > 10 * 1024 * 1024) {
            throw new IllegalArgumentException("File size must not exceed 10 MB");
        }
    }

    /** Python LangChain loads, splits and indexes the PDF in Chroma. */
    public void extractText(UUID userId, UUID documentId) throws IOException {
        Document document = findOwnedDocument(userId, documentId);
        byte[] pdfBytes = Files.readAllBytes(storageService.load(document.getStorageKey()));
        String encodedPdf = Base64.getEncoder().encodeToString(pdfBytes);
        pythonRagClient.ingest(documentId.toString(), document.getFileName(), encodedPdf);
    }

    /**
     * Reads original page-level text from Chroma. PostgreSQL is not used
     * for extracted PDF content; it remains the metadata/authentication store.
     */
    public List<DocumentContentResponse> getDocumentTextFromChroma(
            UUID userId, UUID documentId) {
        findOwnedDocument(userId, documentId);

        JsonNode pages = pythonRagClient.getDocumentText(documentId.toString());
        List<DocumentContentResponse> response = new ArrayList<>();

        if (pages == null || !pages.isArray()) {
            return response;
        }

        for (JsonNode page : pages) {
            int pageNumber = page.path("pageNumber").asInt();
            String content = page.path("content").asText("");
            UUID pageId = UUID.nameUUIDFromBytes(
                    (documentId + ":page:" + pageNumber).getBytes(StandardCharsets.UTF_8)
            );
            response.add(new DocumentContentResponse(
                    pageId, documentId, pageNumber, content
            ));
        }

        response.sort((left, right) ->
                Integer.compare(left.pageNumber(), right.pageNumber()));
        return response;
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
