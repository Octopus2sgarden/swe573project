package org.indigenouscrafts.platform.profile;

import jakarta.validation.constraints.Size;

/** What a user may change on their own profile. Username and e-mail stay as they are. */
public record UpdateProfileRequest(
        @Size(max = 60) String displayName,
        @Size(max = 1000) String bio,
        @Size(max = 100) String location) {
}
