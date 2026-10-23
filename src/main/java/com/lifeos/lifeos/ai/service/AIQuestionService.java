package com.lifeos.lifeos.ai.service;

import com.lifeos.lifeos.ai.dto.AIQuestionResponse;
import com.lifeos.lifeos.document.entity.Document;
import com.lifeos.lifeos.document.entity.DocumentContent;
import com.lifeos.lifeos.document.repository.DocumentContentRepository;
import com.lifeos.lifeos.document.repository.DocumentRepository;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.UUID;

@Service
public class AIQuestionService {

    private final DocumentRepository documentRepository;
    private final DocumentContentRepository documentContentRepository;
    private final AIProvider aiProvider;

    public AIQuestionService(
            DocumentRepository documentRepository,
            DocumentContentRepository documentContentRepository,
            AIProvider aiProvider) {

        this.documentRepository = documentRepository;
        this.documentContentRepository = documentContentRepository;
        this.aiProvider = aiProvider;
    }

    public AIQuestionResponse ask(
            UUID userId,
            UUID documentId,
            String question) {

        // 1. Validate question
        if (question == null || question.isBlank()) {
            throw new IllegalArgumentException("Question cannot be empty");
        }

        // 2. Find document
        Document document = documentRepository.findById(documentId)
                .orElseThrow(() ->
                        new RuntimeException("Document not found"));

        // 3. Verify document belongs to current user
        if (!document.getUser().getId().equals(userId)) {
            throw new RuntimeException("You do not have access to this document");
        }

        // 4. Retrieve extracted document pages
        List<DocumentContent> contents =
                documentContentRepository
                        .findByDocumentIdOrderByPageNumberAsc(documentId);

        if (contents.isEmpty()) {
            throw new RuntimeException(
                    "No extracted text found for this document");
        }

        // 5. Build document context
        StringBuilder context = new StringBuilder();

        for (DocumentContent content : contents) {
            context.append("\n--- Page ")
                    .append(content.getPageNumber())
                    .append(" ---\n");

            context.append(content.getContent())
                    .append("\n");
        }

        // 6. Build grounded prompt
        String prompt = """
                You are answering a question about an uploaded document.

                Answer ONLY using information contained in the document.

                If the answer cannot be found in the document,
                say: "The answer is not available in the document."

                Do not use outside knowledge.
                Do not invent information.

                Question:
                %s

                Document:
                %s

                Answer the question clearly and concisely.
                At the end, add exactly one line in this format:
                Source pages: [1, 2]
                Only cite page numbers that directly support the answer. If no page supports
                the answer, write: Source pages: []
                Do not put any other text on the source-pages line.
                """.formatted(
                question,
                context
        );

        // 7. Ask the AI
        String answer = aiProvider.generate(prompt);

        if (answer == null || answer.isBlank()) {
            throw new RuntimeException("AI returned an empty answer");
        }

        // 8. Read explicit citations from the model, then validate that every
        // cited page exists in the extracted document. Never guess a page from
        // loose word overlap.
        Pattern citationPattern = Pattern.compile(
                "(?im)^\\s*Source pages?:\\s*\\[?([0-9,\\s]*)\\]?\\s*$"
        );
        Matcher matcher = citationPattern.matcher(answer);
        Set<Integer> validPageNumbers = contents.stream()
                .map(DocumentContent::getPageNumber)
                .collect(Collectors.toSet());
        Set<Integer> citedPages = new TreeSet<>();
        String cleanAnswer = answer.trim();

        if (matcher.find()) {
            String pageList = matcher.group(1).trim();
            if (!pageList.isBlank()) {
                for (String value : pageList.split(",")) {
                    try {
                        int page = Integer.parseInt(value.trim());
                        if (validPageNumbers.contains(page)) {
                            citedPages.add(page);
                        }
                    } catch (NumberFormatException ignored) {
                        // Ignore malformed citation tokens.
                    }
                }
            }
            cleanAnswer = (answer.substring(0, matcher.start())
                    + answer.substring(matcher.end())).trim();
        }

        String source = citedPages.isEmpty()
                ? "Source page not identified"
                : citedPages.stream()
                    .map(page -> "Page " + page)
                    .collect(Collectors.joining(", "));

        return new AIQuestionResponse(cleanAnswer, source);
    }
}
