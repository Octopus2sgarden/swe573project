package org.indigenouscrafts.platform.craft;

import java.util.Optional;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

/** Database access for crafts. Search queries come in #43. */
public interface CraftRepository extends JpaRepository<Craft, Long> {

    // List page: only published crafts; sort and page size come from the Pageable.
    Page<Craft> findByStatus(Craft.Status status, Pageable pageable);

    // Detail page: a removed craft must not be visible, so the status is part of the query.
    Optional<Craft> findByIdAndStatus(Long id, Craft.Status status);
}
