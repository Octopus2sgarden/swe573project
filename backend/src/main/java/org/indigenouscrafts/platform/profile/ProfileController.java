package org.indigenouscrafts.platform.profile;

import org.indigenouscrafts.platform.craft.dto.CraftSummary;
import org.indigenouscrafts.platform.craft.dto.PageResponse;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import jakarta.validation.Valid;

/**
 * Profiles (#47). Public pages use the username in the URL (/api/users/seda) because it is
 * what people see and share; editing uses /api/me, so nobody can edit someone else's profile.
 */
@RestController
public class ProfileController {

    private final ProfileService profileService;

    public ProfileController(ProfileService profileService) {
        this.profileService = profileService;
    }

    @GetMapping("/api/users/{username}")
    public ProfileResponse get(@PathVariable String username) {
        return profileService.get(username);
    }

    @GetMapping("/api/users/{username}/crafts")
    public PageResponse<CraftSummary> crafts(@PathVariable String username,
                                             @RequestParam(defaultValue = "0") int page,
                                             @RequestParam(defaultValue = "12") int size) {
        return profileService.crafts(username, page, size);
    }

    @PutMapping("/api/me/profile")
    public ProfileResponse update(@Valid @RequestBody UpdateProfileRequest request, @AuthenticationPrincipal Jwt jwt) {
        return profileService.update(Long.valueOf(jwt.getSubject()), request);
    }
}
