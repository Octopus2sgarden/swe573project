package org.indigenouscrafts.platform.profile;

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

    public ProfileService(UserRepository userRepository, CraftRepository craftRepository, CraftService craftService) {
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

    private AppUser find(String username) {
        return userRepository.findByUsernameIgnoreCase(username)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found."));
    }

    private ProfileResponse toResponse(AppUser u) {
        return new ProfileResponse(u.getId(), u.getUsername(), u.getDisplayName(), u.getBio(), u.getLocationText(),
                u.getCreatedAt(), craftRepository.countByCreatedByIdAndStatus(u.getId(), Craft.Status.PUBLISHED));
    }

    private static String blankToNull(String s) {
        return s == null || s.isBlank() ? null : s.strip();
    }
}
