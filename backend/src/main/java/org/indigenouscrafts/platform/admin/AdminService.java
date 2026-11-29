package org.indigenouscrafts.platform.admin;

import org.indigenouscrafts.platform.admin.AdminDtos.CommentRow;
import org.indigenouscrafts.platform.admin.AdminDtos.CraftRow;
import org.indigenouscrafts.platform.admin.AdminDtos.Stats;
import org.indigenouscrafts.platform.admin.AdminDtos.UserRow;
import org.indigenouscrafts.platform.comment.CommentRepository;
import org.indigenouscrafts.platform.craft.BookmarkRepository;
import org.indigenouscrafts.platform.craft.Craft;
import org.indigenouscrafts.platform.craft.CraftRepository;
import org.indigenouscrafts.platform.craft.dto.PageResponse;
import org.indigenouscrafts.platform.user.AppUser;
import org.indigenouscrafts.platform.user.Role;
import org.indigenouscrafts.platform.user.UserRepository;
import org.indigenouscrafts.platform.user.UserStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

/**
 * The admin page (FR-6): counts, users (block, make admin), removed crafts (restore), comments (delete).
 * Only reachable with ROLE_ADMIN (SecurityConfig: /api/admin/**).
 */
@Service
public class AdminService {

    private static final int PAGE_SIZE = 20;

    private final UserRepository userRepository;
    private final CraftRepository craftRepository;
    private final CommentRepository commentRepository;
    private final BookmarkRepository bookmarkRepository;

    public AdminService(UserRepository userRepository, CraftRepository craftRepository,
                        CommentRepository commentRepository, BookmarkRepository bookmarkRepository) {
        this.userRepository = userRepository;
        this.craftRepository = craftRepository;
        this.commentRepository = commentRepository;
        this.bookmarkRepository = bookmarkRepository;
    }

    @Transactional(readOnly = true)
    public Stats stats() {
        return new Stats(userRepository.count(),
                craftRepository.countByStatus(Craft.Status.PUBLISHED),
                craftRepository.countByStatus(Craft.Status.REMOVED),
                commentRepository.countByDeletedAtIsNull(),
                bookmarkRepository.count());
    }

    @Transactional(readOnly = true)
    public PageResponse<UserRow> users(String query, int page) {
        Pageable p = page(page, Sort.by("username"));
        Page<AppUser> users = query == null || query.isBlank()
                ? userRepository.findAll(p)
                : userRepository.findByUsernameContainingIgnoreCaseOrEmailContainingIgnoreCase(query.strip(), query.strip(), p);
        return PageResponse.of(users, AdminService::toRow);
    }

    /** Make someone an admin, or a normal user again. Not yourself: the site must never lose its last admin by accident. */
    @Transactional
    public UserRow setRole(Long adminId, Long userId, Role role) {
        AppUser user = otherUser(adminId, userId, "You cannot change your own role.");
        user.setRole(role);
        return toRow(user);
    }

    /** Block (SUSPENDED) or unblock (ACTIVE). A blocked user is logged out at their next request (CurrentUserConverter). */
    @Transactional
    public UserRow setStatus(Long adminId, Long userId, UserStatus status) {
        if (status != UserStatus.ACTIVE && status != UserStatus.SUSPENDED) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Status must be ACTIVE or SUSPENDED.");
        }
        AppUser user = otherUser(adminId, userId, "You cannot block yourself.");
        user.setStatus(status);
        return toRow(user);
    }

    @Transactional(readOnly = true)
    public PageResponse<CraftRow> removedCrafts(int page) {
        return PageResponse.of(craftRepository.findByStatus(Craft.Status.REMOVED,
                        page(page, Sort.by(Sort.Direction.DESC, "updatedAt"))),
                c -> new CraftRow(c.getId(), c.getName(), c.getCreatedBy().getUsername(), c.getUpdatedAt()));
    }

    /** Soft delete makes this possible: the craft, its photos, places and comments come back as they were. */
    @Transactional
    public void restore(Long craftId) {
        Craft craft = craftRepository.findByIdAndStatus(craftId, Craft.Status.REMOVED)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Removed craft not found."));
        craft.setStatus(Craft.Status.PUBLISHED);
    }

    @Transactional(readOnly = true)
    public PageResponse<CommentRow> comments(int page) {
        return PageResponse.of(commentRepository.findByDeletedAtIsNull(page(page, Sort.by(Sort.Direction.DESC, "createdAt"))),
                c -> new CommentRow(c.getId(), c.getBody(), c.getAuthor().getUsername(),
                        c.getCraft().getId(), c.getCraft().getName(), c.getCreatedAt()));
    }

    private AppUser otherUser(Long adminId, Long userId, String selfMessage) {
        if (adminId.equals(userId)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, selfMessage);
        }
        return userRepository.findById(userId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found."));
    }

    private static Pageable page(int page, Sort sort) {
        return PageRequest.of(Math.max(page, 0), PAGE_SIZE, sort);
    }

    private static UserRow toRow(AppUser u) {
        return new UserRow(u.getId(), u.getUsername(), u.getEmail(), u.getRole(), u.getStatus(), u.getCreatedAt());
    }
}
