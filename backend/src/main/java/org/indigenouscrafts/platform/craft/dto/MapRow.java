package org.indigenouscrafts.platform.craft.dto;

import org.indigenouscrafts.platform.craft.CraftLocation;

/** What the map query returns (#39): a {@link MapMarker} without the cover photo, which is loaded separately. */
public record MapRow(Long craftId, String craftName, Long locationId, String locationName, String country,
                     double latitude, double longitude, CraftLocation.Role role) {

    public MapMarker withCover(String coverUrl) {
        return new MapMarker(craftId, craftName, coverUrl, locationId, locationName, country,
                latitude, longitude, role);
    }
}
