package org.indigenouscrafts.platform.craft.dto;

import org.indigenouscrafts.platform.craft.CraftLocation;

/**
 * One craft at one place, for the map page (#39, FR-5.6). The page groups markers that share
 * a locationId, so a museum with three crafts shows one pin with three entries.
 */
public record MapMarker(Long craftId, String craftName, String coverUrl,
                        Long locationId, String locationName, String country,
                        double latitude, double longitude, CraftLocation.Role role) {
}
