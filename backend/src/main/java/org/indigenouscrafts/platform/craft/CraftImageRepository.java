package org.indigenouscrafts.platform.craft;

import java.util.Collection;
import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/** Database access for craft photos (#35). */
public interface CraftImageRepository extends JpaRepository<CraftImage, Long> {

    // Detail page: all photos of one craft, in order.
    List<CraftImage> findByCraftIdOrderBySortOrderAscIdAsc(Long craftId);

    long countByCraftId(Long craftId);

    // List page: the cover photos of all crafts on the page with ONE query.
    @Query("select i from CraftImage i where i.cover = true and i.craft.id in :craftIds")
    List<CraftImage> findCoversByCraftIds(@Param("craftIds") Collection<Long> craftIds);
}
