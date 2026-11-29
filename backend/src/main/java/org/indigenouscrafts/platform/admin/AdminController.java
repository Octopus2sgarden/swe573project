package org.indigenouscrafts.platform.admin;

import org.indigenouscrafts.platform.admin.AdminDtos.CommentRow;
import org.indigenouscrafts.platform.admin.AdminDtos.CraftRow;
import org.indigenouscrafts.platform.admin.AdminDtos.RoleChange;
import org.indigenouscrafts.platform.admin.AdminDtos.Stats;
import org.indigenouscrafts.platform.admin.AdminDtos.StatusChange;
import org.indigenouscrafts.platform.admin.AdminDtos.UserRow;
import org.indigenouscrafts.platform.craft.dto.PageResponse;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** Admin API. Every path is under /api/admin, which SecurityConfig opens only to ROLE_ADMIN. */
@RestController
@RequestMapping("/api/admin")
public class AdminController {

    private final AdminService adminService;

    public AdminController(AdminService adminService) {
        this.adminService = adminService;
    }

    @GetMapping("/stats")
    public Stats stats() {
        return adminService.stats();
    }

    @GetMapping("/users")
    public PageResponse<UserRow> users(@RequestParam(required = false) String q, @RequestParam(defaultValue = "0") int page) {
        return adminService.users(q, page);
    }

    @PutMapping("/users/{id}/role")
    public UserRow setRole(@PathVariable Long id, @RequestBody RoleChange change, @AuthenticationPrincipal Jwt jwt) {
        return adminService.setRole(Long.valueOf(jwt.getSubject()), id, change.role());
    }

    @PutMapping("/users/{id}/status")
    public UserRow setStatus(@PathVariable Long id, @RequestBody StatusChange change, @AuthenticationPrincipal Jwt jwt) {
        return adminService.setStatus(Long.valueOf(jwt.getSubject()), id, change.status());
    }

    @GetMapping("/crafts/removed")
    public PageResponse<CraftRow> removedCrafts(@RequestParam(defaultValue = "0") int page) {
        return adminService.removedCrafts(page);
    }

    @PostMapping("/crafts/{id}/restore")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void restore(@PathVariable Long id) {
        adminService.restore(id);
    }

    // Comments are deleted with DELETE /api/comments/{id}, which already allows admins (#45).
    @GetMapping("/comments")
    public PageResponse<CommentRow> comments(@RequestParam(defaultValue = "0") int page) {
        return adminService.comments(page);
    }
}
