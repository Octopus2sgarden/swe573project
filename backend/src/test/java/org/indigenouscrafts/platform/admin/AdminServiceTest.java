package org.indigenouscrafts.platform.admin;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.when;

import java.util.Optional;

import org.indigenouscrafts.platform.comment.CommentRepository;
import org.indigenouscrafts.platform.craft.BookmarkRepository;
import org.indigenouscrafts.platform.craft.Craft;
import org.indigenouscrafts.platform.craft.CraftRepository;
import org.indigenouscrafts.platform.user.AppUser;
import org.indigenouscrafts.platform.user.Role;
import org.indigenouscrafts.platform.user.UserRepository;
import org.indigenouscrafts.platform.user.UserStatus;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.server.ResponseStatusException;

@ExtendWith(MockitoExtension.class)
class AdminServiceTest {

    @Mock private UserRepository userRepository;
    @Mock private CraftRepository craftRepository;
    @Mock private CommentRepository commentRepository;
    @Mock private BookmarkRepository bookmarkRepository;
    @InjectMocks private AdminService adminService;

    @Test
    void setRole_makesSomeoneElseAdmin() {
        AppUser ayse = user(5L);
        when(userRepository.findById(5L)).thenReturn(Optional.of(ayse));

        adminService.setRole(1L, 5L, Role.ADMIN);

        assertEquals(Role.ADMIN, ayse.getRole());
    }

    @Test
    void setRoleOrStatus_onYourself_isRejected() {
        assertEquals(HttpStatus.BAD_REQUEST, assertThrows(ResponseStatusException.class,
                () -> adminService.setRole(1L, 1L, Role.USER)).getStatusCode());
        assertThrows(ResponseStatusException.class, () -> adminService.setStatus(1L, 1L, UserStatus.SUSPENDED));
    }

    @Test
    void setStatus_blocksAndUnblocks_butNotToPending() {
        AppUser ayse = user(5L);
        when(userRepository.findById(5L)).thenReturn(Optional.of(ayse));

        adminService.setStatus(1L, 5L, UserStatus.SUSPENDED);
        assertEquals(UserStatus.SUSPENDED, ayse.getStatus());
        adminService.setStatus(1L, 5L, UserStatus.ACTIVE);
        assertEquals(UserStatus.ACTIVE, ayse.getStatus());

        assertThrows(ResponseStatusException.class, () -> adminService.setStatus(1L, 5L, UserStatus.PENDING));
    }

    @Test
    void restore_bringsARemovedCraftBack() {
        Craft ebru = new Craft(user(5L), "Ebru", "Marbling.");
        ebru.setStatus(Craft.Status.REMOVED);
        when(craftRepository.findByIdAndStatus(7L, Craft.Status.REMOVED)).thenReturn(Optional.of(ebru));

        adminService.restore(7L);

        assertEquals(Craft.Status.PUBLISHED, ebru.getStatus());
    }

    @Test
    void restore_craftThatIsNotRemoved_isNotFound() {
        when(craftRepository.findByIdAndStatus(7L, Craft.Status.REMOVED)).thenReturn(Optional.empty());

        assertEquals(HttpStatus.NOT_FOUND,
                assertThrows(ResponseStatusException.class, () -> adminService.restore(7L)).getStatusCode());
    }

    private static AppUser user(Long id) {
        AppUser u = AppUser.local("user" + id, "user" + id + "@example.com", "hash");
        ReflectionTestUtils.setField(u, "id", id);
        return u;
    }
}
