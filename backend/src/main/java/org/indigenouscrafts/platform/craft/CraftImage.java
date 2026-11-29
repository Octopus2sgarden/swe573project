package org.indigenouscrafts.platform.craft;

import java.time.Instant;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

/**
 * A photo of a craft, stored in {@code craft_image} (V6). The file itself is in
 * {@link org.indigenouscrafts.platform.storage.FileStorage}; here we keep its key and details.
 * A real entity (not an element collection) because production steps will point to it.
 */
@Entity
@Table(name = "craft_image")
public class CraftImage {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "craft_id", nullable = false, updatable = false)
    private Craft craft;

    @Column(name = "uploaded_by")
    private Long uploadedById;

    @Column(name = "file_key", nullable = false, unique = true, length = 200)
    private String fileKey;

    @Column(name = "content_type", nullable = false, length = 20)
    private String contentType;

    @Column(name = "size_bytes", nullable = false)
    private int sizeBytes;

    @Column(length = 200)
    private String caption;

    @Column(length = 200)
    private String credit;

    @Column(name = "is_cover", nullable = false)
    private boolean cover;

    @Column(name = "sort_order", nullable = false)
    private int sortOrder;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    /** Required by JPA. */
    protected CraftImage() {
    }

    public CraftImage(Craft craft, Long uploadedById, String fileKey, String contentType, int sizeBytes,
                      String caption, String credit, boolean cover, int sortOrder) {
        this.craft = craft;
        this.uploadedById = uploadedById;
        this.fileKey = fileKey;
        this.contentType = contentType;
        this.sizeBytes = sizeBytes;
        this.caption = caption;
        this.credit = credit;
        this.cover = cover;
        this.sortOrder = sortOrder;
        this.createdAt = Instant.now();
    }

    public Long getId() { return id; }
    public Craft getCraft() { return craft; }
    public Long getUploadedById() { return uploadedById; }
    public String getFileKey() { return fileKey; }
    public String getContentType() { return contentType; }
    public int getSizeBytes() { return sizeBytes; }
    public String getCaption() { return caption; }
    public String getCredit() { return credit; }
    public boolean isCover() { return cover; }
    public int getSortOrder() { return sortOrder; }
    public Instant getCreatedAt() { return createdAt; }

    public void setCover(boolean cover) { this.cover = cover; }
}
