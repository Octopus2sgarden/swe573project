package org.indigenouscrafts.platform.craft;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;

/**
 * A link to a video about the craft (#56), a row in {@code craft_video} (V6).
 * Only the link is stored: the video stays on YouTube or Vimeo, so it uses no disk on our server,
 * and its rights stay with the platform that hosts it. The page plays YouTube and Vimeo links in place.
 */
@Embeddable
public class CraftVideo {

    @Column(name = "sort_order", nullable = false)
    private int sortOrder;

    @Column(nullable = false, length = 500)
    private String url;

    @Column(length = 200)
    private String title;

    /** Required by JPA. */
    protected CraftVideo() {
    }

    public CraftVideo(int sortOrder, String url, String title) {
        this.sortOrder = sortOrder;
        this.url = url;
        this.title = title;
    }

    public int getSortOrder() { return sortOrder; }
    public String getUrl() { return url; }
    public String getTitle() { return title; }
}
