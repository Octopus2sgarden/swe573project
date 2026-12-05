package org.indigenouscrafts.platform.follow;

import java.util.List;

import org.indigenouscrafts.platform.craft.Craft;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface UserFollowRepository extends JpaRepository<UserFollow, UserFollow.Key> {

    @Query("select count(f) from UserFollow f where f.id.followedId = :userId")
    long countFollowers(@Param("userId") Long userId);

    @Query("select count(f) from UserFollow f where f.id.followerId = :userId")
    long countFollowing(@Param("userId") Long userId);

    /** Only the ids: enough to address the notifications, no user rows are loaded. */
    @Query("select f.id.followerId from UserFollow f where f.id.followedId = :userId")
    List<Long> findFollowerIds(@Param("userId") Long userId);

    /** The home page feed: published crafts of the people I follow, newest first. */
    @Query(value = """
            select c from Craft c
            where c.status = :status
              and c.createdBy.id in (select f.id.followedId from UserFollow f where f.id.followerId = :userId)
            order by c.createdAt desc""",
           countQuery = """
            select count(c) from Craft c
            where c.status = :status
              and c.createdBy.id in (select f.id.followedId from UserFollow f where f.id.followerId = :userId)""")
    Page<Craft> findFeed(@Param("userId") Long userId, @Param("status") Craft.Status status, Pageable pageable);
}
