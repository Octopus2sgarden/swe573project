package org.indigenouscrafts.platform.report;

import java.util.List;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

public interface UserReportRepository extends JpaRepository<UserReport, Long> {

    // The admin list with everything a row shows, in one query (no N+1).
    @EntityGraph(attributePaths = {"reportedUser", "comment", "comment.craft", "reporter", "reviewedBy"})
    Page<UserReport> findByStatus(Report.Status status, Pageable pageable);

    // Does this reporter already have an open report about this person / this comment?
    // (the partial unique indexes in V15 also guard it)
    boolean existsByTargetTypeAndReportedUserIdAndReporterIdAndStatus(UserReport.TargetType targetType, Long reportedUserId,
                                                                    Long reporterId, Report.Status status);

    boolean existsByCommentIdAndReporterIdAndStatus(Long commentId, Long reporterId, Report.Status status);

    // Closed together with the admin's decision: all open reports on one comment / about one person.
    List<UserReport> findByCommentIdAndStatus(Long commentId, Report.Status status);

    List<UserReport> findByReportedUserIdAndStatus(Long reportedUserId, Report.Status status);

    long countByStatus(Report.Status status);
}
