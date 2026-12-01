package com.lifeadmin.model;

import java.nio.file.Path;
import java.time.LocalDate;
import java.time.LocalDateTime;

/** A file stored in LifeAdmin's document locker, attached to a chore. */
public class Document {

    private long id;
    private long choreId;
    private String originalName;
    private Path storedPath;
    private DocumentType type = DocumentType.OTHER;
    private LocalDate extractedDate;
    private String ocrText;
    private LocalDateTime uploadedAt = LocalDateTime.now();

    public long getId() { return id; }
    public void setId(long id) { this.id = id; }

    public long getChoreId() { return choreId; }
    public void setChoreId(long choreId) { this.choreId = choreId; }

    public String getOriginalName() { return originalName; }
    public void setOriginalName(String originalName) { this.originalName = originalName; }

    public Path getStoredPath() { return storedPath; }
    public void setStoredPath(Path storedPath) { this.storedPath = storedPath; }

    public DocumentType getType() { return type; }
    public void setType(DocumentType type) { this.type = type; }

    public LocalDate getExtractedDate() { return extractedDate; }
    public void setExtractedDate(LocalDate extractedDate) { this.extractedDate = extractedDate; }

    public String getOcrText() { return ocrText; }
    public void setOcrText(String ocrText) { this.ocrText = ocrText; }

    public LocalDateTime getUploadedAt() { return uploadedAt; }
    public void setUploadedAt(LocalDateTime uploadedAt) { this.uploadedAt = uploadedAt; }

    @Override
    public String toString() {
        return originalName + " [" + type.label() + "]";
    }
}
