package org.indigenouscrafts.platform.comment;

import java.util.List;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CommentRepository extends JpaRepository<Comment, Long> {

    // The comments of a craft, oldest first (a conversation reads top to bottom).
    // EntityGraph loads the authors in the same query, instead of one query per comment.
    @EntityGraph(attributePaths = "author")
    List<Comment> findByCraftIdAndDeletedAtIsNullOrderByCreatedAtAsc(Long craftId);

    // Admin page: the newest comments on the whole site, with author and craft.
    @EntityGraph(attributePaths = {"author", "craft"})
    Page<Comment> findByDeletedAtIsNull(Pageable pageable);

    long countByDeletedAtIsNull();
}
