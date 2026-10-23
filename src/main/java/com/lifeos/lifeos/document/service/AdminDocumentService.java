package com.lifeos.lifeos.document.service;

import com.lifeos.lifeos.document.dto.AdminDocumentResponse;
import com.lifeos.lifeos.document.entity.Document;
import com.lifeos.lifeos.document.repository.DocumentRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;

@Service
public class AdminDocumentService {

    private final DocumentRepository documentRepository;

    public AdminDocumentService(
            DocumentRepository documentRepository
    ) {
        this.documentRepository = documentRepository;
    }

    public Page<AdminDocumentResponse> getAllDocuments(
            int page,
            int size
    ) {
        if (page < 0 || size < 1 || size > 100) {
            throw new IllegalArgumentException(
                    "Page must be >= 0 and size must be between 1 and 100"
            );
        }

        Pageable pageable = PageRequest.of(
                page,
                size,
                Sort.by(Sort.Direction.DESC, "createdAt")
        );

        return documentRepository.findAll(pageable)
                .map(this::toResponse);
    }

    private AdminDocumentResponse toResponse(Document document) {
        return new AdminDocumentResponse(
                document.getId(),
                document.getUser().getId(),
                document.getFileName(),
                document.getFileType(),
                document.getFileSize(),
                String.valueOf(document.getStatus()),
                document.getCreatedAt() == null
                        ? null
                        : document.getCreatedAt().toString()
        );
    }
}

