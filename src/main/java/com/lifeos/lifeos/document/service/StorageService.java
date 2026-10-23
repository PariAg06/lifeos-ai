package com.lifeos.lifeos.document.service;

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.core.sync.ResponseTransformer;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.GetObjectRequest;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.UUID;

@Service
public class StorageService {

    private final Path rootLocation = Paths.get("uploads").toAbsolutePath().normalize();
    private final String provider;
    private final String bucket;
    private final S3Client s3Client;

    public StorageService(
            ObjectProvider<S3Client> s3ClientProvider,
            @Value("${storage.provider:local}") String provider,
            @Value("${aws.s3.bucket:}") String bucket) throws IOException {
        this.provider = provider.trim().toLowerCase();
        this.bucket = bucket;
        this.s3Client = s3ClientProvider.getIfAvailable();

        if ("local".equals(this.provider)) {
            Files.createDirectories(rootLocation);
        } else if ("s3".equals(this.provider)) {
            if (this.s3Client == null) {
                throw new IllegalStateException("S3 storage is enabled but S3Client is not configured");
            }
            if (bucket == null || bucket.isBlank()) {
                throw new IllegalStateException("Set aws.s3.bucket when storage.provider=s3");
            }
        } else {
            throw new IllegalArgumentException("storage.provider must be 'local' or 's3'");
        }
    }

    public String store(MultipartFile file) throws IOException {
        String storageKey = "documents/" + UUID.randomUUID() + ".pdf";

        if ("s3".equals(provider)) {
            try (InputStream input = file.getInputStream()) {
                s3Client.putObject(
                        PutObjectRequest.builder()
                                .bucket(bucket)
                                .key(storageKey)
                                .contentType("application/pdf")
                                .build(),
                        RequestBody.fromInputStream(input, file.getSize())
                );
            }
        } else {
            Path destination = resolveLocal(storageKey);
            Files.createDirectories(destination.getParent());
            try (InputStream input = file.getInputStream()) {
                Files.copy(input, destination);
            }
        }
        return storageKey;
    }

    /** Downloads/copies the stored PDF into a temporary local file for PDFBox. */
    public Path downloadToTempFile(String storageKey) throws IOException {
        Path tempFile = Files.createTempFile("lifeos-document-", ".pdf");
        try {
            if ("s3".equals(provider)) {
                s3Client.getObject(
                        GetObjectRequest.builder().bucket(bucket).key(validateKey(storageKey)).build(),
                        ResponseTransformer.toFile(tempFile)
                );
            } else {
                Files.copy(resolveLocal(storageKey), tempFile,
                        java.nio.file.StandardCopyOption.REPLACE_EXISTING);
            }
            return tempFile;
        } catch (RuntimeException | IOException ex) {
            Files.deleteIfExists(tempFile);
            throw ex;
        }
    }

    private Path resolveLocal(String storageKey) {
        Path destination = rootLocation.resolve(validateKey(storageKey)).normalize();
        if (!destination.startsWith(rootLocation)) {
            throw new IllegalArgumentException("Invalid storage key");
        }
        return destination;
    }

    private String validateKey(String storageKey) {
        if (storageKey == null || storageKey.isBlank() || storageKey.startsWith("/")
                || storageKey.contains("..") || storageKey.contains("\\")) {
            throw new IllegalArgumentException("Invalid storage key");
        }
        return storageKey;
    }
}
