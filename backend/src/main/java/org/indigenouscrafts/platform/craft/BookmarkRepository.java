package org.indigenouscrafts.platform.craft;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface BookmarkRepository extends JpaRepository<Bookmark, Bookmark.Key> {

    @Query("select count(b) from Bookmark b where b.id.craftId = :craftId")
    long countByCraft(@Param("craftId") Long craftId);

    /** A user's favorite crafts that are still published, the newest favorite first. */
    @Query(value = """
            select c from Bookmark b join Craft c on c.id = b.id.craftId
            where b.id.userId = :userId and c.status = :status
            order by b.createdAt desc""",
           countQuery = """
            select count(b) from Bookmark b join Craft c on c.id = b.id.craftId
            where b.id.userId = :userId and c.status = :status""")
    Page<Craft> findFavoriteCrafts(@Param("userId") Long userId, @Param("status") Craft.Status status, Pageable pageable);
}
