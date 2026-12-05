package org.indigenouscrafts.platform.profile;

import java.time.Instant;

/** A public profile (#47). The e-mail is never shown to others (wiki). */
public record ProfileResponse(Long id, String username, String displayName, String bio, String location,
                              Instant joinedAt, long craftCount, String avatarUrl) {
}
