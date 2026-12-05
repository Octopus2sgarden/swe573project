package org.indigenouscrafts.platform.craft;

import org.indigenouscrafts.platform.activity.ActivityLog;
import org.indigenouscrafts.platform.activity.ActivityLogService;
import java.time.Duration;

import org.indigenouscrafts.platform.craft.CraftImageService.StoredImage;
import org.indigenouscrafts.platform.craft.dto.ImageResponse;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

/** Photo upload and photo files (#35), photo delete (#34). */
@RestController
public class ImageController {

    private final CraftImageService imageService;
    private final ActivityLogService activityLog;   // #64

    public ImageController(CraftImageService imageService, ActivityLogService activityLog) {
        this.imageService = imageService;
        this.activityLog = activityLog;
    }

    // multipart/form-data: the browser sends the file in a FormData with "file", "caption", "credit".
    @PostMapping(path = "/api/crafts/{craftId}/images", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    public ImageResponse upload(@PathVariable Long craftId,
                                @RequestParam("file") MultipartFile file,
                                @RequestParam(required = false) String caption,
                                @RequestParam(required = false) String credit,
                                @AuthenticationPrincipal Jwt jwt) {
        ImageResponse image = imageService.upload(craftId, file, caption, credit, Long.valueOf(jwt.getSubject()));
        activityLog.log(Long.valueOf(jwt.getSubject()), ActivityLog.Action.PHOTO_ADDED, "CRAFT", craftId);
        return image;
    }

    // Public (SecurityConfig). A photo never changes (new photo = new id), so browsers may cache it for 30 days.
    @GetMapping("/api/images/{id}")
    public ResponseEntity<byte[]> image(@PathVariable Long id) {
        StoredImage image = imageService.load(id);
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(image.contentType()))
                .cacheControl(CacheControl.maxAge(Duration.ofDays(30)).cachePublic())
                .body(image.bytes());
    }

    @DeleteMapping("/api/images/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Long id, @AuthenticationPrincipal Jwt jwt) {
        imageService.delete(id, Long.valueOf(jwt.getSubject()));
    }
}
