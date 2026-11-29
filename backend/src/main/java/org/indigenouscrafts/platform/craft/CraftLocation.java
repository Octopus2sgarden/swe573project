package org.indigenouscrafts.platform.craft;

import org.indigenouscrafts.platform.location.Location;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;

/**
 * Links a craft to a place on the map (a row in {@code craft_location}, #39).
 * Like {@link CraftTerm}: it only exists together with the craft.
 */
@Embeddable
public class CraftLocation {

    /** What you can do there (wiki "Database-Schema"). */
    public enum Role { PRACTICED, SEEN, BOUGHT, LEARNED, EXHIBITED }

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "location_id", nullable = false)
    private Location location;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private Role role;

    @Column(length = 200)
    private String note;

    @Column(name = "added_by")
    private Long addedBy;

    /** Required by JPA. */
    protected CraftLocation() {
    }

    public CraftLocation(Location location, Role role, String note, Long addedBy) {
        this.location = location;
        this.role = role;
        this.note = note;
        this.addedBy = addedBy;
    }

    public Location getLocation() { return location; }
    public Role getRole() { return role; }
    public String getNote() { return note; }
    public Long getAddedBy() { return addedBy; }
}
