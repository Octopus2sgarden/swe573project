package org.indigenouscrafts.platform.admin;

import java.time.Instant;

import org.indigenouscrafts.platform.user.Role;
import org.indigenouscrafts.platform.user.UserStatus;

/** What the admin page shows and sends. Admins may see e-mails; other users never do. */
public final class AdminDtos {

    private AdminDtos() {
    }

    public record Stats(long users, long crafts, long removedCrafts, long comments, long favorites) {
    }

    public record UserRow(Long id, String username, String email, Role role, UserStatus status, Instant joinedAt) {
    }

    public record CraftRow(Long id, String name, String author, Instant changedAt) {
    }

    public record CommentRow(Long id, String body, String author, Long craftId, String craftName, Instant createdAt) {
    }

    public record RoleChange(Role role) {
    }

    public record StatusChange(UserStatus status) {
    }
}
