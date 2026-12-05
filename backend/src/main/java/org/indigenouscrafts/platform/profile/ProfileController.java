package org.indigenouscrafts.platform.profile;

import java.time.Duration;

import org.indigenouscrafts.platform.craft.CraftImageService.StoredImage;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.multipart.MultipartFile;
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

    // #63: the profile photo. Public (SecurityConfig). The URL has ?v=<file name>, so a new photo
    // has a new URL and the browser may keep a photo for 30 days.
    @GetMapping("/api/users/{username}/avatar")
    public ResponseEntity<byte[]> avatar(@PathVariable String username) {
        StoredImage image = profileService.loadAvatar(username);
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(image.contentType()))
                .cacheControl(CacheControl.maxAge(Duration.ofDays(30)).cachePublic())
                .body(image.bytes());
    }

    @PostMapping(path = "/api/me/avatar", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ProfileResponse uploadAvatar(@RequestParam("file") MultipartFile file, @AuthenticationPrincipal Jwt jwt) {
        return profileService.uploadAvatar(Long.valueOf(jwt.getSubject()), file);
    }

    @DeleteMapping("/api/me/avatar")
    public ProfileResponse removeAvatar(@AuthenticationPrincipal Jwt jwt) {
        return profileService.removeAvatar(Long.valueOf(jwt.getSubject()));
    }

    @PutMapping("/api/me/profile")
    public ProfileResponse update(@Valid @RequestBody UpdateProfileRequest request, @AuthenticationPrincipal Jwt jwt) {
        return profileService.update(Long.valueOf(jwt.getSubject()), request);
    }
}
