package org.indigenouscrafts.platform.profile;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.Map;
import java.util.UUID;

import org.indigenouscrafts.platform.craft.CraftImageService;
import org.indigenouscrafts.platform.craft.CraftImageService.StoredImage;
import org.indigenouscrafts.platform.storage.FileStorage;
import org.springframework.web.multipart.MultipartFile;
import org.indigenouscrafts.platform.craft.Craft;
import org.indigenouscrafts.platform.craft.CraftRepository;
import org.indigenouscrafts.platform.craft.CraftService;
import org.indigenouscrafts.platform.craft.dto.CraftSummary;
import org.indigenouscrafts.platform.craft.dto.PageResponse;
import org.indigenouscrafts.platform.user.AppUser;
import org.indigenouscrafts.platform.user.UserRepository;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

/** Profile pages (#47): who a contributor is and what they documented. */
@Service
public class ProfileService {

    private final UserRepository userRepository;
    private final CraftRepository craftRepository;
    private final CraftService craftService;
    private final FileStorage storage;

    public ProfileService(UserRepository userRepository, CraftRepository craftRepository, CraftService craftService,
                          FileStorage storage) {
        this.storage = storage;
        this.userRepository = userRepository;
        this.craftRepository = craftRepository;
        this.craftService = craftService;
    }

    @Transactional(readOnly = true)
    public ProfileResponse get(String username) {
        return toResponse(find(username));
    }

    @Transactional(readOnly = true)
    public PageResponse<CraftSummary> crafts(String username, int page, int size) {
        AppUser user = find(username);
        return craftService.summaries(craftRepository.findByCreatedByIdAndStatus(user.getId(), Craft.Status.PUBLISHED,
                PageRequest.of(Math.max(page, 0), Math.clamp(size, 1, 50), Sort.by(Sort.Direction.DESC, "createdAt"))));
    }

    /** Only your own profile: the user id comes from the login token, not from the URL. */
    @Transactional
    public ProfileResponse update(Long userId, UpdateProfileRequest request) {
        AppUser user = userRepository.findById(userId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found."));
        user.setDisplayName(blankToNull(request.displayName()));
        user.setBio(blankToNull(request.bio()));
        user.setLocationText(blankToNull(request.location()));
        return toResponse(user);
    }

    // ---- profile photo (#63) ----------------------------------------------------

    static final long MAX_AVATAR_BYTES = 2L * 1024 * 1024;   // 2 MB: shown small, no need for more

    /** Replaces your photo. Same file checks as craft photos (the first bytes, not the file name). */
    @Transactional
    public ProfileResponse uploadAvatar(Long userId, MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Choose a photo.");
        }
        if (file.getSize() > MAX_AVATAR_BYTES) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "The photo is larger than 2 MB.");
        }
        byte[] bytes;
        try {
            bytes = file.getBytes();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        String type = CraftImageService.detectType(bytes);
        if (type == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Only JPEG, PNG and WebP photos are allowed.");
        }
        AppUser user = findById(userId);
        String old = user.getProfilePictureKey();
        // A new random name each time: the URL changes, so no browser shows the old photo.
        String key = "avatars/" + userId + "/" + UUID.randomUUID() + EXTENSIONS.get(type);
        storage.save(key, bytes);
        user.setProfilePictureKey(key);
        if (old != null) {
            storage.delete(old);   // one photo per user, no files left behind
        }
        return toResponse(user);
    }

    @Transactional
    public ProfileResponse removeAvatar(Long userId) {
        AppUser user = findById(userId);
        if (user.getProfilePictureKey() != null) {
            storage.delete(user.getProfilePictureKey());
            user.setProfilePictureKey(null);
        }
        return toResponse(user);
    }

    /** The photo file. The type comes from the extension we chose when saving it. */
    @Transactional(readOnly = true)
    public StoredImage loadAvatar(String username) {
        String key = find(username).getProfilePictureKey();
        if (key == null) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "No profile photo.");
        }
        String type = EXTENSIONS.entrySet().stream()
                .filter(e -> key.endsWith(e.getValue())).map(Map.Entry::getKey)
                .findFirst().orElse("image/jpeg");
        return new StoredImage(storage.read(key), type);
    }

    private static final Map<String, String> EXTENSIONS =
            Map.of("image/jpeg", ".jpg", "image/png", ".png", "image/webp", ".webp");

    private AppUser findById(Long userId) {
        return userRepository.findById(userId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found."));
    }

    private AppUser find(String username) {
        return userRepository.findByUsernameIgnoreCase(username)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found."));
    }

    private ProfileResponse toResponse(AppUser u) {
        return new ProfileResponse(u.getId(), u.getUsername(), u.getDisplayName(), u.getBio(), u.getLocationText(),
                u.getCreatedAt(), craftRepository.countByCreatedByIdAndStatus(u.getId(), Craft.Status.PUBLISHED),
                AppUser.avatarUrl(u));
    }

    private static String blankToNull(String s) {
        return s == null || s.isBlank() ? null : s.strip();
    }
}
