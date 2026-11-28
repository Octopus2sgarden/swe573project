package org.indigenouscrafts.platform.craft.dto;

import org.indigenouscrafts.platform.craft.CraftImage;

/** A photo as the API returns it. The page shows it from {@code url}. */
public record ImageResponse(Long id, String url, String caption, String credit, boolean cover) {

    public static String urlOf(Long imageId) {
        return "/api/images/" + imageId;
    }

    public static ImageResponse from(CraftImage image) {
        return new ImageResponse(image.getId(), urlOf(image.getId()), image.getCaption(), image.getCredit(), image.isCover());
    }
}
