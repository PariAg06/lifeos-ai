package com.lifeos.lifeos.document.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.UUID;

@Service
public class StorageService {

    private final Path rootLocation;

    public StorageService(@Value("${app.upload-dir:uploads}") String uploadDir) throws IOException {
        this.rootLocation = Paths.get(uploadDir).toAbsolutePath().normalize();
        Files.createDirectories(rootLocation);
    }

    public String store(MultipartFile file) throws IOException {
        String fileId = UUID.randomUUID().toString();
        String originalFileName = Paths.get(file.getOriginalFilename() == null
                ? "document.pdf" : file.getOriginalFilename()).getFileName().toString();

        String storageKey = "documents/" + fileId + "/" + originalFileName;
        Path destination = rootLocation.resolve(storageKey).normalize();

        if (!destination.startsWith(rootLocation)) {
            throw new IllegalArgumentException("Invalid storage path");
        }

        Files.createDirectories(destination.getParent());
        file.transferTo(destination);
        return storageKey;
    }

    public Path load(String storageKey) {
        Path file = rootLocation.resolve(storageKey).normalize();
        if (!file.startsWith(rootLocation)) {
            throw new IllegalArgumentException("Invalid storage key");
        }
        return file;
    }
}
