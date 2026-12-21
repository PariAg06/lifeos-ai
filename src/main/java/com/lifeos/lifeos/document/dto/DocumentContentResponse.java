package com.lifeos.lifeos.document.dto;

import java.util.UUID;

/** Page text response sourced from Chroma, not a JPA entity. */
public record DocumentContentResponse(
        UUID id,
        UUID documentId,
        Integer pageNumber,
        String content
) {
}
