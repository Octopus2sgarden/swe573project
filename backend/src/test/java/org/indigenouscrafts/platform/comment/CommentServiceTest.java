package org.indigenouscrafts.platform.comment;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.Optional;

import org.indigenouscrafts.platform.craft.Craft;
import org.indigenouscrafts.platform.craft.CraftRepository;
import org.indigenouscrafts.platform.user.AppUser;
import org.indigenouscrafts.platform.user.UserRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.server.ResponseStatusException;

@ExtendWith(MockitoExtension.class)
class CommentServiceTest {

    @Mock private CommentRepository commentRepository;
    @Mock private CraftRepository craftRepository;
    @Mock private UserRepository userRepository;
    @InjectMocks private CommentService commentService;

    private final AppUser seda = user(42L, "seda");
    private final Craft ebru = new Craft(seda, "Ebru", "Marbling.");

    @Test
    void add_trimsTheText_andSaves() {
        when(craftRepository.findByIdAndStatus(7L, Craft.Status.PUBLISHED)).thenReturn(Optional.of(ebru));
        when(userRepository.getReferenceById(42L)).thenReturn(seda);
        when(commentRepository.save(any(Comment.class))).thenAnswer(call -> call.getArgument(0));

        CommentResponse saved = commentService.add(7L, 42L, "  Beautiful colors!  ");

        assertEquals("Beautiful colors!", saved.body());
        assertEquals("seda", saved.author());
    }

    @Test
    void add_emptyOrTooLong_isRejected() {
        assertEquals(HttpStatus.BAD_REQUEST,
                assertThrows(ResponseStatusException.class, () -> commentService.add(7L, 42L, "   ")).getStatusCode());
        assertThrows(ResponseStatusException.class, () -> commentService.add(7L, 42L, "x".repeat(2001)));
        verify(commentRepository, never()).save(any());
    }

    @Test
    void remove_byAuthor_isSoftDelete() {
        Comment comment = new Comment(ebru, seda, "Hello");
        when(commentRepository.findById(1L)).thenReturn(Optional.of(comment));

        commentService.remove(1L, 42L, false);

        assertNotNull(comment.getDeletedAt());
        verify(commentRepository, never()).delete(any());
    }

    @Test
    void remove_byAnotherUser_isForbidden_butAdminMay() {
        Comment comment = new Comment(ebru, seda, "Hello");
        when(commentRepository.findById(1L)).thenReturn(Optional.of(comment));

        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                () -> commentService.remove(1L, 99L, false));
        assertEquals(HttpStatus.FORBIDDEN, ex.getStatusCode());
        assertNull(comment.getDeletedAt());

        commentService.remove(1L, 99L, true);
        assertNotNull(comment.getDeletedAt());
    }

    private static AppUser user(Long id, String name) {
        AppUser u = AppUser.local(name, name + "@example.com", "hash");
        ReflectionTestUtils.setField(u, "id", id);
        return u;
    }
}
