package org.indigenouscrafts.platform.report;

import java.util.List;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ReportRepository extends JpaRepository<Report, Long> {

    // The admin list: craft, its author, the reporter and the reviewer in one query (no N+1).
    @EntityGraph(attributePaths = {"craft", "craft.createdBy", "reporter", "reviewedBy"})
    Page<Report> findByStatus(Report.Status status, Pageable pageable);

    // Does this user already have an open report on this craft? (the partial unique index also guards it)
    boolean existsByCraftIdAndReporterIdAndStatus(Long craftId, Long reporterId, Report.Status status);

    // All open reports on one craft: closed together when the craft is removed.
    List<Report> findByCraftIdAndStatus(Long craftId, Report.Status status);

    long countByStatus(Report.Status status);
}
