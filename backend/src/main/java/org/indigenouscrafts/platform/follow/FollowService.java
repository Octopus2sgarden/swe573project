package org.indigenouscrafts.platform.follow;

import org.indigenouscrafts.platform.craft.Craft;
import org.indigenouscrafts.platform.craft.CraftRepository;
import org.indigenouscrafts.platform.craft.CraftService;
import org.indigenouscrafts.platform.craft.dto.CraftSummary;
import org.indigenouscrafts.platform.craft.dto.PageResponse;
import org.indigenouscrafts.platform.notification.Notification;
import org.indigenouscrafts.platform.notification.NotificationService;
import org.indigenouscrafts.platform.user.AppUser;
import org.indigenouscrafts.platform.user.UserRepository;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

/**
 * Following users (#59). Follow / unfollow work like favorites (PUT / DELETE, idempotent).
 * Users are found by username, because that is what the profile URL has (/profile.html?user=mert).
 */
@Service
public class FollowService {

    /** What the profile needs: the counts and whether I follow this person. */
    public record Status(long followers, long following, boolean followedByMe) {
    }

    private final UserFollowRepository followRepository;
    private final UserRepository userRepository;
    private final CraftRepository craftRepository;
    private final CraftService craftService;
    private final NotificationService notificationService;

    public FollowService(UserFollowRepository followRepository, UserRepository userRepository,
                         CraftRepository craftRepository, CraftService craftService,
                         NotificationService notificationService) {
        this.followRepository = followRepository;
        this.userRepository = userRepository;
        this.craftRepository = craftRepository;
        this.craftService = craftService;
        this.notificationService = notificationService;
    }

    /** viewerId is null for a guest: they see the counts only. */
    @Transactional(readOnly = true)
    public Status status(String username, Long viewerId) {
        return statusOf(find(username).getId(), viewerId);
    }

    @Transactional
    public Status follow(String username, Long me) {
        Long target = find(username).getId();
        if (target.equals(me)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "You cannot follow yourself.");
        }
        UserFollow.Key key = new UserFollow.Key(me, target);
        if (!followRepository.existsById(key)) {
            followRepository.save(new UserFollow(me, target));
        }
        return statusOf(target, me);
    }

    @Transactional
    public Status unfollow(String username, Long me) {
        Long target = find(username).getId();
        followRepository.deleteById(new UserFollow.Key(me, target));
        return statusOf(target, me);
    }

    /** The home page: newest crafts of the people I follow. */
    @Transactional(readOnly = true)
    public PageResponse<CraftSummary> feed(Long me, int page, int size) {
        return craftService.summaries(followRepository.findFeed(me, Craft.Status.PUBLISHED,
                PageRequest.of(Math.max(page, 0), Math.clamp(size, 1, 50))));
    }

    /**
     * Tells the author's followers about a new craft. Called by the controller after the craft
     * is saved (not by CraftService: this service already uses CraftService, and two services
     * that need each other would be a circular dependency).
     */
    @Transactional
    public void tellFollowersAboutNewCraft(Long craftId) {
        Craft craft = craftRepository.findById(craftId).orElse(null);
        if (craft == null) {
            return;
        }
        AppUser author = craft.getCreatedBy();
        String message = author.getUsername() + " added a new craft: \"" + craft.getName() + "\".";
        for (Long followerId : followRepository.findFollowerIds(author.getId())) {
            notificationService.send(userRepository.getReferenceById(followerId), Notification.Type.NEW_CRAFT,
                    message, craftId);
        }
    }

    private Status statusOf(Long userId, Long viewerId) {
        boolean mine = viewerId != null && followRepository.existsById(new UserFollow.Key(viewerId, userId));
        return new Status(followRepository.countFollowers(userId), followRepository.countFollowing(userId), mine);
    }

    private AppUser find(String username) {
        return userRepository.findByUsernameIgnoreCase(username)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found."));
    }
}
