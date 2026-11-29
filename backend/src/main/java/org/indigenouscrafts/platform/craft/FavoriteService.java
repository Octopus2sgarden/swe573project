package org.indigenouscrafts.platform.craft;

import org.indigenouscrafts.platform.craft.dto.CraftSummary;
import org.indigenouscrafts.platform.craft.dto.PageResponse;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

/**
 * Favorites (#46). The number of favorites is shown on the craft page, so it also works as
 * the "likes" of the issue: one heart button instead of two that mean almost the same.
 */
@Service
public class FavoriteService {

    /** What the heart button needs: how many people saved the craft, and did I. */
    public record Status(long count, boolean favorite) {
    }

    private final BookmarkRepository bookmarkRepository;
    private final CraftRepository craftRepository;
    private final CraftService craftService;

    public FavoriteService(BookmarkRepository bookmarkRepository, CraftRepository craftRepository,
                           CraftService craftService) {
        this.bookmarkRepository = bookmarkRepository;
        this.craftRepository = craftRepository;
        this.craftService = craftService;
    }

    /** userId is null for a guest: they see the count, but nothing is "theirs". */
    @Transactional(readOnly = true)
    public Status status(Long craftId, Long userId) {
        requirePublished(craftId);
        return statusOf(craftId, userId);
    }

    /** Adding twice is fine (PUT is idempotent): the second time nothing changes. */
    @Transactional
    public Status add(Long craftId, Long userId) {
        requirePublished(craftId);
        Bookmark.Key key = new Bookmark.Key(userId, craftId);
        if (!bookmarkRepository.existsById(key)) {
            bookmarkRepository.save(new Bookmark(userId, craftId));
        }
        return statusOf(craftId, userId);
    }

    @Transactional
    public Status remove(Long craftId, Long userId) {
        bookmarkRepository.deleteById(new Bookmark.Key(userId, craftId));
        return statusOf(craftId, userId);
    }

    /** The logged-in user's favorites, as cards (for the profile page, #47). */
    @Transactional(readOnly = true)
    public PageResponse<CraftSummary> list(Long userId, int page, int size) {
        return craftService.summaries(bookmarkRepository.findFavoriteCrafts(userId, Craft.Status.PUBLISHED,
                PageRequest.of(Math.max(page, 0), Math.clamp(size, 1, 50))));
    }

    private Status statusOf(Long craftId, Long userId) {
        boolean mine = userId != null && bookmarkRepository.existsById(new Bookmark.Key(userId, craftId));
        return new Status(bookmarkRepository.countByCraft(craftId), mine);
    }

    private void requirePublished(Long craftId) {
        if (craftRepository.findByIdAndStatus(craftId, Craft.Status.PUBLISHED).isEmpty()) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Craft not found.");
        }
    }
}
