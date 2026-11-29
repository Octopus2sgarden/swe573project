package org.indigenouscrafts.platform.craft;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.Optional;

import org.indigenouscrafts.platform.user.AppUser;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

@ExtendWith(MockitoExtension.class)
class FavoriteServiceTest {

    @Mock private BookmarkRepository bookmarkRepository;
    @Mock private CraftRepository craftRepository;
    @Mock private CraftService craftService;
    @InjectMocks private FavoriteService favoriteService;

    private final Craft ebru = new Craft(AppUser.local("seda", "seda@example.com", "hash"), "Ebru", "Marbling.");
    private final Bookmark.Key mine = new Bookmark.Key(42L, 7L);

    @Test
    void add_savesOnce_andReturnsTheNewCount() {
        when(craftRepository.findByIdAndStatus(7L, Craft.Status.PUBLISHED)).thenReturn(Optional.of(ebru));
        when(bookmarkRepository.existsById(mine)).thenReturn(false, true);   // before saving, after saving
        when(bookmarkRepository.countByCraft(7L)).thenReturn(3L);

        FavoriteService.Status status = favoriteService.add(7L, 42L);

        verify(bookmarkRepository).save(any(Bookmark.class));
        assertEquals(new FavoriteService.Status(3, true), status);
    }

    @Test
    void add_twice_doesNotSaveAgain() {
        when(craftRepository.findByIdAndStatus(7L, Craft.Status.PUBLISHED)).thenReturn(Optional.of(ebru));
        when(bookmarkRepository.existsById(mine)).thenReturn(true);

        favoriteService.add(7L, 42L);

        verify(bookmarkRepository, never()).save(any());
    }

    @Test
    void status_forAGuest_showsTheCountOnly() {
        when(craftRepository.findByIdAndStatus(7L, Craft.Status.PUBLISHED)).thenReturn(Optional.of(ebru));
        when(bookmarkRepository.countByCraft(7L)).thenReturn(5L);

        FavoriteService.Status status = favoriteService.status(7L, null);

        assertEquals(5, status.count());
        assertFalse(status.favorite());
        verify(bookmarkRepository, never()).existsById(any());
    }

    @Test
    void add_removedCraft_isNotFound() {
        when(craftRepository.findByIdAndStatus(7L, Craft.Status.PUBLISHED)).thenReturn(Optional.empty());

        ResponseStatusException ex = assertThrows(ResponseStatusException.class, () -> favoriteService.add(7L, 42L));
        assertEquals(HttpStatus.NOT_FOUND, ex.getStatusCode());
        verify(bookmarkRepository, never()).save(any());
    }

    @Test
    void remove_deletesMyMark() {
        when(bookmarkRepository.existsById(mine)).thenReturn(false);

        FavoriteService.Status status = favoriteService.remove(7L, 42L);

        verify(bookmarkRepository).deleteById(mine);
        assertFalse(status.favorite());
    }
}
