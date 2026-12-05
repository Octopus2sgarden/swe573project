package org.indigenouscrafts.platform.activity;

import java.time.Instant;
import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/**
 * Writes activity rows and runs the dashboard queries. The statistics are native SQL (plain
 * PostgreSQL): grouping by day is simplest there. Each row comes back as Object[] (one value per column).
 */
public interface ActivityLogRepository extends JpaRepository<ActivityLog, Long> {

    /** FR-8.2: crafts added per day (Istanbul time), only days that have some. */
    @Query(value = """
            select cast(date(created_at at time zone 'Europe/Istanbul') as text) as day, count(*)
            from craft where created_at >= :since
            group by day order by day""", nativeQuery = true)
    List<Object[]> craftsPerDay(@Param("since") Instant since);

    @Query(value = """
            select action, count(*) from activity_log where created_at >= :since
            group by action order by count(*) desc""", nativeQuery = true)
    List<Object[]> actionCounts(@Param("since") Instant since);

    /** The newest actions with the user's name (null when the user was deleted). */
    @Query(value = """
            select u.username, a.action, a.target_type, a.target_id, a.created_at
            from activity_log a left join app_user u on u.id = a.user_id
            order by a.created_at desc limit 20""", nativeQuery = true)
    List<Object[]> recent();
}
