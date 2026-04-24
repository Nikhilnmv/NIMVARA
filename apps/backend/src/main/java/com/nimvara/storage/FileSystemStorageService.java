package com.nimvara.storage;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.FileSystemException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

/**
 * Basic local filesystem storage service.
 * Used for local V2 MVP development to handle course materials.
 */
@Service
@Slf4j
public class FileSystemStorageService {

    private final Path rootLocation;

    /**
     * Allowed MIME types for file uploads.
     * Rejects potentially dangerous types like executables, HTML, SVG (script injection).
     */
    private static final Set<String> ALLOWED_MIME_TYPES = Set.of(
            // Documents
            "application/pdf",
            "application/msword",
            "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
            "application/vnd.ms-excel",
            "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
            "application/vnd.ms-powerpoint",
            "application/vnd.openxmlformats-officedocument.presentationml.presentation",
            "text/plain",
            "text/csv",
            // Images
            "image/png",
            "image/jpeg",
            "image/gif",
            "image/webp",
            // Video
            "video/mp4",
            "video/webm",
            "video/quicktime",
            "video/x-msvideo",
            "video/x-matroska",
            "video/mpeg",
            "video/3gpp",
            // Audio
            "audio/mpeg",
            "audio/wav",
            "audio/ogg",
            "audio/mp4"
    );

    public FileSystemStorageService(@Value("${app.storage.location:uploads}") String storageLocation) {
        this.rootLocation = Paths.get(storageLocation);
        try {
            Files.createDirectories(rootLocation);
        } catch (IOException e) {
            throw new RuntimeException("Could not initialize storage location", e);
        }
    }

    /**
     * Stores the given file in the specified subdirectory under the root location.
     * Generates a safe, unique filename.
     *
     * @param file         the multipart file to store
     * @param subDirectory e.g., "courses/1"
     * @return the relative path to the stored file (e.g., "courses/1/uuid-filename.pdf")
     */
    public String store(MultipartFile file, String subDirectory) {
        String originalFilename = StringUtils.cleanPath(Objects.requireNonNull(file.getOriginalFilename()));
        if (originalFilename.contains("..")) {
            throw new IllegalArgumentException("Cannot store file with relative path outside current directory: " + originalFilename);
        }
        if (file.isEmpty()) {
            throw new IllegalArgumentException("Failed to store empty file: " + originalFilename);
        }
        validateMimeType(file.getContentType(), originalFilename);

        // Generate unique filename to avoid collisions
        String extension = "";
        int i = originalFilename.lastIndexOf('.');
        if (i > 0) {
            extension = originalFilename.substring(i);
        }
        String safeFilename = UUID.randomUUID().toString() + extension;

        try {
            Path targetDir = rootLocation.resolve(subDirectory).normalize().toAbsolutePath();
            if (!targetDir.startsWith(rootLocation.toAbsolutePath())) {
                throw new SecurityException("Cannot store file outside current directory.");
            }
            Files.createDirectories(targetDir);

            Path destinationFile = targetDir.resolve(safeFilename);
            try (InputStream inputStream = file.getInputStream()) {
                Files.copy(inputStream, destinationFile, StandardCopyOption.REPLACE_EXISTING);
            }
            
            // Return relative path for DB persistence
            return Paths.get(subDirectory).resolve(safeFilename).toString();
        } catch (IOException e) {
            throw new RuntimeException("Failed to store file", e);
        }
    }

    public String store(InputStream inputStream, String originalFilename, String subDirectory) {
        return store(inputStream, originalFilename, subDirectory, null);
    }

    public String store(InputStream inputStream, String originalFilename, String subDirectory, String mimeType) {
        String cleanedFilename = StringUtils.cleanPath(Objects.requireNonNullElse(originalFilename, "upload.bin"));
        if (cleanedFilename.contains("..")) {
            throw new IllegalArgumentException("Cannot store file with relative path outside current directory: " + cleanedFilename);
        }
        if (mimeType != null) {
            validateMimeType(mimeType, cleanedFilename);
        }

        String extension = "";
        int i = cleanedFilename.lastIndexOf('.');
        if (i > 0) {
            extension = cleanedFilename.substring(i);
        }
        String safeFilename = UUID.randomUUID() + extension;

        try {
            Path targetDir = rootLocation.resolve(subDirectory).normalize().toAbsolutePath();
            if (!targetDir.startsWith(rootLocation.toAbsolutePath())) {
                throw new SecurityException("Cannot store file outside current directory.");
            }
            Files.createDirectories(targetDir);

            Path destinationFile = targetDir.resolve(safeFilename);
            Files.copy(inputStream, destinationFile, StandardCopyOption.REPLACE_EXISTING);
            return Paths.get(subDirectory).resolve(safeFilename).toString();
        } catch (IOException exception) {
            throw new RuntimeException("Failed to store input stream", exception);
        }
    }

    public Path resolve(String relativePath) {
        Path file = rootLocation.resolve(relativePath).normalize().toAbsolutePath();
        if (!file.startsWith(rootLocation.toAbsolutePath())) {
            throw new SecurityException("Cannot access file outside current directory.");
        }
        return file;
    }

    public org.springframework.core.io.Resource loadAsResource(String relativePath) {
        try {
            Path file = resolve(relativePath);
            if (!Files.exists(file)) {
                throw new FileSystemException("File does not exist: " + relativePath);
            }
            return new org.springframework.core.io.UrlResource(file.toUri());
        } catch (IOException exception) {
            throw new RuntimeException("Failed to load stored file", exception);
        }
    }

    /**
     * Deletes a file by its relative path.
     */
    public void delete(String relativePath) {
        try {
            Path file = rootLocation.resolve(relativePath).normalize().toAbsolutePath();
            if (!file.startsWith(rootLocation.toAbsolutePath())) {
                throw new SecurityException("Cannot delete file outside current directory.");
            }
            Files.deleteIfExists(file);
        } catch (IOException e) {
            log.error("Failed to delete file: " + relativePath, e);
        }
    }

    private void validateMimeType(String mimeType, String filename) {
        if (mimeType == null || mimeType.isBlank()) {
            log.warn("No MIME type provided for file: {}. Allowing upload.", filename);
            return;
        }
        String normalizedMimeType = mimeType.toLowerCase().split(";")[0].trim();
        if (!ALLOWED_MIME_TYPES.contains(normalizedMimeType)) {
            throw new IllegalArgumentException(
                    String.format("File type '%s' is not allowed. Accepted types: documents, images, video, audio.", normalizedMimeType));
        }
    }
}
