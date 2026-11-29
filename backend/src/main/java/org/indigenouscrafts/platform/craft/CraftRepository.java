package org.indigenouscrafts.platform.craft;

import java.util.List;
import java.util.Optional;

import org.indigenouscrafts.platform.craft.dto.MapRow;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/** Database access for crafts. Search queries come in #43. */
public interface CraftRepository extends JpaRepository<Craft, Long> {

    // List page: only published crafts; sort and page size come from the Pageable.
    Page<Craft> findByStatus(Craft.Status status, Pageable pageable);

    // Detail page: a removed craft must not be visible, so the status is part of the query.
    Optional<Craft> findByIdAndStatus(Long id, Craft.Status status);

    // Map page (#39): every (craft, place) pair of published crafts, in ONE query.
    // "select new" builds the records directly, without loading whole Craft objects.
    @Query("""
            select new org.indigenouscrafts.platform.craft.dto.MapRow(
                c.id, c.name, l.id, l.name, l.country, l.latitude, l.longitude, cl.role)
            from Craft c join c.locations cl join cl.location l
            where c.status = :status
            order by l.id, c.name""")
    List<MapRow> findMapRows(@Param("status") Craft.Status status);
}
