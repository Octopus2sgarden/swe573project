package org.indigenouscrafts.platform.story;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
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
class StoryServiceTest {

    @Mock private StoryRepository storyRepository;
    @Mock private CraftRepository craftRepository;
    @Mock private UserRepository userRepository;
    @InjectMocks private StoryService storyService;

    private final AppUser seda = user(42L, "seda");     // added the craft
    private final AppUser ayse = user(43L, "ayse");     // another user
    private final Craft ebru = new Craft(seda, "Ebru", "Marbling.");

    @Test
    void add_trimsText_emptyTitleBecomesNull_andMarksCreator() {
        when(craftRepository.findByIdAndStatus(7L, Craft.Status.PUBLISHED)).thenReturn(Optional.of(ebru));
        when(userRepository.getReferenceById(42L)).thenReturn(seda);
        when(storyRepository.save(any(Story.class))).thenAnswer(call -> call.getArgument(0));

        StoryResponse saved = storyService.add(7L, 42L, "   ", "  I learned ebru from my teacher.  ");

        assertNull(saved.title());
        assertEquals("I learned ebru from my teacher.", saved.body());
        assertTrue(saved.byCreator());
    }

    @Test
    void add_emptyOrTooLong_isRejected_beforeAnyLookup() {
        assertEquals(HttpStatus.BAD_REQUEST, assertThrows(ResponseStatusException.class,
                () -> storyService.add(7L, 42L, null, "  ")).getStatusCode());
        assertThrows(ResponseStatusException.class, () -> storyService.add(7L, 42L, null, "x".repeat(10001)));
        assertThrows(ResponseStatusException.class, () -> storyService.add(7L, 42L, "t".repeat(121), "ok"));
        verify(storyRepository, never()).save(any());
    }

    @Test
    void list_putsCreatorStoriesFirst_restOldestFirst() {
        Story byAyse = new Story(ebru, ayse, null, "My grandmother made these.");
        Story bySeda = new Story(ebru, seda, "How I found it", "…");
        when(craftRepository.findByIdAndStatus(7L, Craft.Status.PUBLISHED)).thenReturn(Optional.of(ebru));
        when(storyRepository.findByCraftIdAndDeletedAtIsNullOrderByCreatedAtAsc(7L)).thenReturn(List.of(byAyse, bySeda));

        List<StoryResponse> stories = storyService.list(7L);

        assertEquals(List.of("seda", "ayse"), stories.stream().map(StoryResponse::author).toList());
        assertTrue(stories.get(0).byCreator());
        assertFalse(stories.get(1).byCreator());
    }

    @Test
    void edit_byOtherUser_isForbidden_evenForAdmins() {
        Story story = new Story(ebru, ayse, null, "Original");
        when(storyRepository.findById(5L)).thenReturn(Optional.of(story));

        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                () -> storyService.edit(5L, 42L, null, "Changed"));

        assertEquals(HttpStatus.FORBIDDEN, ex.getStatusCode());
        assertEquals("Original", story.getBody());
    }

    @Test
    void remove_byAdmin_isSoftDelete() {
        Story story = new Story(ebru, ayse, null, "Text");
        when(storyRepository.findById(5L)).thenReturn(Optional.of(story));

        storyService.remove(5L, 99L, true);

        assertNotNull(story.getDeletedAt());
    }

    @Test
    void storyOfRemovedCraft_isNotFound() {
        ebru.setStatus(Craft.Status.REMOVED);
        when(storyRepository.findById(5L)).thenReturn(Optional.of(new Story(ebru, seda, null, "Text")));

        assertEquals(HttpStatus.NOT_FOUND, assertThrows(ResponseStatusException.class,
                () -> storyService.remove(5L, 42L, false)).getStatusCode());
    }

    private static AppUser user(Long id, String name) {
        AppUser u = AppUser.local(name, name + "@example.com", "hash");
        ReflectionTestUtils.setField(u, "id", id);
        return u;
    }
}
