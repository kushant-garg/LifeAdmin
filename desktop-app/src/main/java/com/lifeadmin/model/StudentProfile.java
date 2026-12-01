package com.lifeadmin.model;

import java.nio.file.Path;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * A student's identity details: what a guard sees after scanning their QR.
 * The roll number lives on the User (it can't be changed here).
 */
public class StudentProfile {

    /** Whether the mess card is valid on a given day. */
    public enum MessStatus {
        ACTIVE("Active"), EXPIRED("Expired"), NOT_STARTED("Not started"), NOT_SET("Not set");

        private final String label;

        MessStatus(String label) {
            this.label = label;
        }

        public String label() {
            return label;
        }
    }

    private long userId;
    private String fullName;
    private String hostel;
    private LocalDate messValidFrom;
    private LocalDate messValidTo;
    private Path photoPath;
    private Path idCardPath;
    private String idCardName;
    private long idCardSize;
    private LocalDateTime idCardUploadedAt;
    private RollCheck idCardRollCheck;
    private LocalDateTime updatedAt = LocalDateTime.now();

    public StudentProfile() {
    }

    public StudentProfile(long userId) {
        this.userId = userId;
    }

    public boolean hasIdCard() {
        return idCardPath != null;
    }

    public MessStatus messStatus(LocalDate today) {
        if (messValidFrom == null || messValidTo == null) {
            return MessStatus.NOT_SET;
        }
        if (today.isBefore(messValidFrom)) {
            return MessStatus.NOT_STARTED;
        }
        return today.isAfter(messValidTo) ? MessStatus.EXPIRED : MessStatus.ACTIVE;
    }

    public long getUserId() { return userId; }
    public void setUserId(long userId) { this.userId = userId; }

    public String getFullName() { return fullName; }
    public void setFullName(String fullName) { this.fullName = fullName; }

    public String getHostel() { return hostel; }
    public void setHostel(String hostel) { this.hostel = hostel; }

    public LocalDate getMessValidFrom() { return messValidFrom; }
    public void setMessValidFrom(LocalDate messValidFrom) { this.messValidFrom = messValidFrom; }

    public LocalDate getMessValidTo() { return messValidTo; }
    public void setMessValidTo(LocalDate messValidTo) { this.messValidTo = messValidTo; }

    public Path getPhotoPath() { return photoPath; }
    public void setPhotoPath(Path photoPath) { this.photoPath = photoPath; }

    public Path getIdCardPath() { return idCardPath; }
    public void setIdCardPath(Path idCardPath) { this.idCardPath = idCardPath; }

    /** The file name the student uploaded (the stored copy has a random name). */
    public String getIdCardName() { return idCardName; }
    public void setIdCardName(String idCardName) { this.idCardName = idCardName; }

    public long getIdCardSize() { return idCardSize; }
    public void setIdCardSize(long idCardSize) { this.idCardSize = idCardSize; }

    public LocalDateTime getIdCardUploadedAt() { return idCardUploadedAt; }
    public void setIdCardUploadedAt(LocalDateTime idCardUploadedAt) { this.idCardUploadedAt = idCardUploadedAt; }

    /** Null until the OCR check has run. */
    public RollCheck getIdCardRollCheck() { return idCardRollCheck; }
    public void setIdCardRollCheck(RollCheck idCardRollCheck) { this.idCardRollCheck = idCardRollCheck; }

    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }
}
