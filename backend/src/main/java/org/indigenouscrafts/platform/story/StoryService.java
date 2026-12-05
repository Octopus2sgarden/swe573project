package org.indigenouscrafts.platform.story;

import java.util.Comparator;
import java.util.List;

import org.indigenouscrafts.platform.craft.Craft;
import org.indigenouscrafts.platform.craft.CraftRepository;
import org.indigenouscrafts.platform.user.UserRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

/**
 * Stories about crafts: anyone reads, logged-in users write, the author edits,
 * the author or an admin removes. The creator's own story is written in the add form;
 * the form sends it here after the craft is saved (the same way photos are uploaded).
 */
@Service
public class StoryService {

    static final int MAX_TITLE = 120;
    static final int MAX_BODY = 10000;

    // Creator's stories first (false sorts before true, so the key is "not by creator"),
    // then oldest first, as the repository returns them. sort is stable, so that order stays.
    private static final Comparator<Story> CREATOR_FIRST = Comparator.comparing(s -> !s.isByCraftCreator());

    private final StoryRepository storyRepository;
    private final CraftRepository craftRepository;
    private final UserRepository userRepository;

    public StoryService(StoryRepository storyRepository, CraftRepository craftRepository,
                        UserRepository userRepository) {
        this.storyRepository = storyRepository;
        this.craftRepository = craftRepository;
        this.userRepository = userRepository;
    }

    @Transactional(readOnly = true)
    public List<StoryResponse> list(Long craftId) {
        findPublished(craftId);
        return storyRepository.findByCraftIdAndDeletedAtIsNullOrderByCreatedAtAsc(craftId).stream()
                .sorted(CREATOR_FIRST)
                .map(StoryResponse::from)
                .toList();
    }

    @Transactional
    public StoryResponse add(Long craftId, Long userId, String title, String body) {
        // Check the text first: a bad request is a 400 whether or not the craft exists.
        String checkedTitle = checkedTitle(title);
        String checkedBody = checkedBody(body);
        Craft craft = findPublished(craftId);
        Story saved = storyRepository.save(
                new Story(craft, userRepository.getReferenceById(userId), checkedTitle, checkedBody));
        return StoryResponse.from(saved);
    }

    /** Only the author edits a story: an admin removes, but never rewrites someone's words. */
    @Transactional
    public StoryResponse edit(Long storyId, Long userId, String title, String body) {
        Story story = findActive(storyId);
        if (!story.isWrittenBy(userId)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "You can only edit your own stories.");
        }
        story.edit(checkedTitle(title), checkedBody(body));
        return StoryResponse.from(story);
    }

    @Transactional
    public void remove(Long storyId, Long userId, boolean admin) {
        Story story = findActive(storyId);
        if (!admin && !story.isWrittenBy(userId)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "You can only remove your own stories.");
        }
        story.markDeleted();
    }

    private static String checkedTitle(String title) {
        String text = title == null ? "" : title.strip();
        if (text.length() > MAX_TITLE) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "A title can be at most " + MAX_TITLE + " characters.");
        }
        return text.isEmpty() ? null : text;   // the title is optional
    }

    private static String checkedBody(String body) {
        String text = body == null ? "" : body.strip();
        if (text.isEmpty() || text.length() > MAX_BODY) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "A story must be 1 to " + MAX_BODY + " characters long.");
        }
        return text;
    }

    // A story of a removed craft is not found either: the craft is gone for users.
    private Story findActive(Long storyId) {
        return storyRepository.findById(storyId)
                .filter(s -> s.getDeletedAt() == null && s.getCraft().getStatus() == Craft.Status.PUBLISHED)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Story not found."));
    }

    private Craft findPublished(Long craftId) {
        return craftRepository.findByIdAndStatus(craftId, Craft.Status.PUBLISHED)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Craft not found."));
    }
}
