package com.jobportal.service;

import com.jobportal.model.SystemSettings;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.*;

/**
 * Validates, stores, and retrieves candidate resume files safely.
 * Enforces allowed file types, file-signature (magic bytes) checks, size limits,
 * UUID filename generation, and strict path traversal prevention.
 */
public class ResumeService {
    private final Path uploadRoot;

    public static class ResumeUploadResult {
        private final String originalFileName;
        private final String storedFileName;
        private final String fileUrl;
        private final long sizeBytes;

        public ResumeUploadResult(String originalFileName, String storedFileName, String fileUrl, long sizeBytes) {
            this.originalFileName = originalFileName;
            this.storedFileName = storedFileName;
            this.fileUrl = fileUrl;
            this.sizeBytes = sizeBytes;
        }

        public String getOriginalFileName() { return originalFileName; }
        public String getStoredFileName() { return storedFileName; }
        public String getFileUrl() { return fileUrl; }
        public long getSizeBytes() { return sizeBytes; }
    }

    public static class ResumeValidationException extends IllegalArgumentException {
        public ResumeValidationException(String message) {
            super(message);
        }
    }

    public ResumeService(String uploadDirectory) {
        Path root = Paths.get((uploadDirectory == null || uploadDirectory.isBlank()) ? "uploads" : uploadDirectory)
            .toAbsolutePath().normalize();
        try {
            Files.createDirectories(root);
        } catch (IOException e) {
            throw new IllegalStateException("Could not initialize uploads directory: " + root, e);
        }
        this.uploadRoot = root;
    }

    /**
     * Validates and stores an uploaded resume byte payload inside the sandboxed upload directory.
     */
    public ResumeUploadResult storeResume(String userId, String rawFileName, byte[] content, SystemSettings settings) throws IOException {
        if (rawFileName == null || rawFileName.isBlank()) {
            throw new ResumeValidationException("Filename is required.");
        }
        if (content == null || content.length == 0) {
            throw new ResumeValidationException("Uploaded resume file is empty.");
        }

        // Prevent path traversal in submitted filename
        if (rawFileName.contains("..") || rawFileName.contains("/") || rawFileName.contains("\\") || rawFileName.indexOf('\0') >= 0) {
            throw new ResumeValidationException("Invalid filename: path traversal characters are not allowed.");
        }

        String sanitizedOriginal = sanitizeDisplayFilename(rawFileName);
        String ext = extractExtension(sanitizedOriginal);

        List<String> allowedFormats = (settings != null && settings.getAllowedResumeFormats() != null && !settings.getAllowedResumeFormats().isEmpty())
            ? settings.getAllowedResumeFormats()
            : Arrays.asList("pdf", "docx", "doc");

        boolean allowedExt = false;
        for (String fmt : allowedFormats) {
            if (fmt != null && fmt.trim().equalsIgnoreCase(ext)) {
                allowedExt = true;
                break;
            }
        }
        if (!allowedExt) {
            throw new ResumeValidationException("Unsupported resume format '." + ext + "'. Allowed formats: " + String.join(", ", allowedFormats));
        }

        int maxMb = (settings != null && settings.getMaxResumeSizeMB() > 0) ? settings.getMaxResumeSizeMB() : 10;
        long maxBytes = (long) maxMb * 1024L * 1024L;
        if (content.length > maxBytes) {
            throw new ResumeValidationException("Resume file exceeds maximum allowed size of " + maxMb + " MB.");
        }

        if (!matchesMagicBytes(ext, content)) {
            throw new ResumeValidationException("File contents do not match the declared '." + ext + "' resume format.");
        }

        String safeUserPrefix = (userId != null && !userId.isBlank())
            ? userId.replaceAll("[^a-zA-Z0-9_-]", "")
            : "candidate";
        String storedFileName = "resume_" + safeUserPrefix + "_" + UUID.randomUUID().toString().replace("-", "").substring(0, 12) + "." + ext;

        Path destination = resolveSafePath(storedFileName);
        Files.write(destination, content);

        return new ResumeUploadResult(sanitizedOriginal, storedFileName, "/uploads/" + storedFileName, content.length);
    }

    /**
     * Resolves a stored resume filename safely, rejecting any path traversal attempts.
     */
    public Path resolveSafePath(String storedFileName) {
        if (storedFileName == null || storedFileName.isBlank()
            || storedFileName.contains("..") || storedFileName.contains("/")
            || storedFileName.contains("\\") || storedFileName.indexOf('\0') >= 0) {
            throw new ResumeValidationException("Invalid resume path requested.");
        }
        Path candidate = uploadRoot.resolve(storedFileName).normalize();
        if (!candidate.startsWith(uploadRoot)) {
            throw new ResumeValidationException("Access denied: path escapes upload directory.");
        }
        return candidate;
    }

    public byte[] readResumeBytes(String storedFileName) throws IOException {
        Path path = resolveSafePath(storedFileName);
        File file = path.toFile();
        if (!file.exists() || !file.isFile()) {
            return null;
        }
        return Files.readAllBytes(path);
    }

    public Path getUploadRoot() {
        return uploadRoot;
    }

    public static String sanitizeDisplayFilename(String name) {
        String base = Paths.get(name).getFileName().toString();
        String cleaned = base.replaceAll("[^a-zA-Z0-9._-]", "_");
        return cleaned.isEmpty() ? "resume.pdf" : cleaned;
    }

    private static String extractExtension(String filename) {
        int dot = filename.lastIndexOf('.');
        if (dot <= 0 || dot == filename.length() - 1) {
            throw new ResumeValidationException("Resume file must have a valid file extension (e.g., .pdf, .docx).");
        }
        return filename.substring(dot + 1).toLowerCase(Locale.ROOT);
    }

    private static boolean matchesMagicBytes(String ext, byte[] bytes) {
        if ("pdf".equals(ext)) {
            // Standard PDF header "%PDF-"
            if (bytes.length < 5) return false;
            String header = new String(bytes, 0, 5, StandardCharsets.US_ASCII);
            return "%PDF-".equals(header);
        }
        if ("docx".equals(ext)) {
            // DOCX is a ZIP container ("PK\x03\x04")
            return bytes.length >= 4
                && bytes[0] == 0x50 && bytes[1] == 0x4B
                && bytes[2] == 0x03 && bytes[3] == 0x04;
        }
        if ("doc".equals(ext)) {
            // Legacy OLE2 Compound Document (D0 CF 11 E0)
            return bytes.length >= 4
                && (bytes[0] & 0xFF) == 0xD0 && (bytes[1] & 0xFF) == 0xCF
                && (bytes[2] & 0xFF) == 0x11 && (bytes[3] & 0xFF) == 0xE0;
        }
        return false;
    }
}
