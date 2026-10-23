package com.lifeos.lifeos.document.dto;

import java.util.UUID;

public record AdminDocumentResponse(
        UUID id,
        UUID userId,
        String fileName,
        String fileType,
        Long fileSize,
        String status,
        String uploadedAt
) {
}

