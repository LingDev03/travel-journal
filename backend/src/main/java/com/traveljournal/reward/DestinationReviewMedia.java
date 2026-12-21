package com.traveljournal.reward;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

@Entity @Table(name = "destination_review_media")
public class DestinationReviewMedia {
    @Id private UUID id;
    @Column(name = "review_id", nullable = false) private UUID reviewId;
    @Column(name = "uploaded_by", nullable = false) private UUID uploadedBy;
    @Column(name = "storage_key", nullable = false, unique = true, length = 255) private String storageKey;
    @Column(name = "file_name", nullable = false, length = 255) private String fileName;
    @Column(name = "mime_type", nullable = false, length = 100) private String mimeType;
    @Column(name = "file_size", nullable = false) private long fileSize;
    @Column(name = "created_at", nullable = false) private Instant createdAt;
    protected DestinationReviewMedia() {}
    public DestinationReviewMedia(UUID reviewId, UUID uploadedBy, String storageKey, String fileName, String mimeType, long fileSize) {
        this.id = UUID.randomUUID(); this.reviewId = reviewId; this.uploadedBy = uploadedBy; this.storageKey = storageKey;
        this.fileName = fileName; this.mimeType = mimeType; this.fileSize = fileSize; this.createdAt = Instant.now();
    }
    public UUID getId() { return id; }
    public UUID getReviewId() { return reviewId; }
    public UUID getUploadedBy() { return uploadedBy; }
    public String getStorageKey() { return storageKey; }
    public String getFileName() { return fileName; }
    public String getMimeType() { return mimeType; }
    public long getFileSize() { return fileSize; }
}
