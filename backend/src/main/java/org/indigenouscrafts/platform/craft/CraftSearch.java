package org.indigenouscrafts.platform.craft;

import java.util.List;

/**
 * What the user searches for on the crafts page (#43). Every part is optional.
 * Inside one vocabulary the terms are OR-ed (ceramics OR textiles), different parts are AND-ed
 * (ceramics AND blue AND from Anatolia), like the filter panels of most shops.
 *
 * @param text        words in the name, other names, description, tags or linked terms
 * @param placeRole   only crafts with a place of this role on the map (e.g. BOUGHT)
 * @param sort        "name" (A–Z) or anything else = newest first
 */
public record CraftSearch(
        String text,
        List<Long> categoryIds,
        List<Long> materialIds,
        List<Long> techniqueIds,
        List<Long> toolIds,
        List<Long> colorIds,
        List<Long> regionIds,
        List<Long> periodIds,
        CraftLocation.Role placeRole,
        String sort) {

    /** No filter at all: the plain list of #33. */
    public static CraftSearch none() {
        return new CraftSearch(null, null, null, null, null, null, null, null, null, null);
    }
}
