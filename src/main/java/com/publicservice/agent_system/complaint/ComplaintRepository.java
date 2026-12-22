package com.publicservice.agent_system.complaint;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface ComplaintRepository extends JpaRepository<Complaint, Long> {

    /**
     * 민원 목록 한 페이지 (최신 접수순). Pageable이 LIMIT/OFFSET을 붙여 필요한 줄만 가져온다.
     * fetch join이 있는 쿼리는 전체 건수를 세는 countQuery를 따로 적어 준다 (count에는 join이 필요 없음).
     */
    @Query(value = """
            select c from Complaint c
            join fetch c.applicant
            join fetch c.serviceType
            left join fetch c.department
            left join fetch c.assignee
            order by c.receivedAt desc, c.id desc
            """,
            countQuery = "select count(c) from Complaint c")
    Page<Complaint> findPageWithDetails(Pageable pageable);

    @Query(value = """
            select c from Complaint c
            join fetch c.applicant
            join fetch c.serviceType
            left join fetch c.department
            left join fetch c.assignee
            where c.status = :status
            order by c.receivedAt desc, c.id desc
            """,
            countQuery = "select count(c) from Complaint c where c.status = :status")
    Page<Complaint> findPageWithDetailsByStatus(@Param("status") ComplaintStatus status, Pageable pageable);

    /** 지연 건수 (목록 화면 상단 "지연 ○건") */
    @Query("""
            select count(c) from Complaint c
            where (c.completedAt is not null and c.completedAt > c.dueAt)
               or (c.completedAt is null and c.dueAt < :now)
            """)
    long countDelayed(@Param("now") LocalDateTime now);

    @Query("""
            select count(c) from Complaint c
            where c.status = :status
              and ((c.completedAt is not null and c.completedAt > c.dueAt)
                or (c.completedAt is null and c.dueAt < :now))
            """)
    long countDelayedByStatus(@Param("status") ComplaintStatus status, @Param("now") LocalDateTime now);

    @Query("""
            select c from Complaint c
            join fetch c.applicant
            join fetch c.serviceType
            left join fetch c.department
            left join fetch c.assignee
            where c.id = :id
            """)
    Optional<Complaint> findWithDetailsById(@Param("id") Long id);

    /** 기한이 지났는데 아직 완료되지 않은 민원 (기한이 오래된 순) */
    @Query("""
            select c from Complaint c
            join fetch c.applicant
            join fetch c.serviceType
            left join fetch c.department
            left join fetch c.assignee
            where c.completedAt is null
              and c.dueAt < :now
            order by c.dueAt asc
            """)
    List<Complaint> findOverdue(@Param("now") LocalDateTime now);
}
