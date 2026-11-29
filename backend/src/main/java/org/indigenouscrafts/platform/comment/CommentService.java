package org.indigenouscrafts.platform.comment;

import java.util.List;

import org.indigenouscrafts.platform.craft.Craft;
import org.indigenouscrafts.platform.craft.CraftRepository;
import org.indigenouscrafts.platform.user.UserRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

/** Comments on crafts (#45): anyone reads, logged-in users write, the author or an admin removes. */
@Service
public class CommentService {

    static final int MAX_LENGTH = 2000;

    private final CommentRepository commentRepository;
    private final CraftRepository craftRepository;
    private final UserRepository userRepository;

    public CommentService(CommentRepository commentRepository, CraftRepository craftRepository,
                          UserRepository userRepository) {
        this.commentRepository = commentRepository;
        this.craftRepository = craftRepository;
        this.userRepository = userRepository;
    }

    @Transactional(readOnly = true)
    public List<CommentResponse> list(Long craftId) {
        findPublished(craftId);
        return commentRepository.findByCraftIdAndDeletedAtIsNullOrderByCreatedAtAsc(craftId).stream()
                .map(CommentResponse::from)
                .toList();
    }

    @Transactional
    public CommentResponse add(Long craftId, Long userId, String body) {
        String text = body == null ? "" : body.strip();
        if (text.isEmpty() || text.length() > MAX_LENGTH) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "A comment must be 1 to " + MAX_LENGTH + " characters long.");
        }
        Craft craft = findPublished(craftId);
        Comment saved = commentRepository.save(new Comment(craft, userRepository.getReferenceById(userId), text));
        return CommentResponse.from(saved);
    }

    /** Soft delete (wiki): the row stays, so a report about it still points somewhere. */
    @Transactional
    public void remove(Long commentId, Long userId, boolean admin) {
        Comment comment = commentRepository.findById(commentId)
                .filter(c -> c.getDeletedAt() == null)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Comment not found."));
        if (!admin && !comment.isWrittenBy(userId)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "You can only remove your own comments.");
        }
        comment.markDeleted();
    }

    private Craft findPublished(Long craftId) {
        return craftRepository.findByIdAndStatus(craftId, Craft.Status.PUBLISHED)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Craft not found."));
    }
}
