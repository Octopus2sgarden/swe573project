package org.indigenouscrafts.platform.story;

import java.util.List;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

public interface StoryRepository extends JpaRepository<Story, Long> {

    // The stories of a craft, oldest first; the service puts the creator's stories on top.
    // EntityGraph loads authors (and the craft, for the creator check) in the same query.
    @EntityGraph(attributePaths = {"author", "craft"})
    List<Story> findByCraftIdAndDeletedAtIsNullOrderByCreatedAtAsc(Long craftId);
}
