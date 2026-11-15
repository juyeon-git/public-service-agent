package com.publicservice.agent_system.applicant;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface ApplicantRepository extends JpaRepository<Applicant, Long> {

    // 이름 일부로 검색, 최대 20명 (메서드 이름으로 쿼리 생성: name LIKE %?% ORDER BY name, id LIMIT 20)
    List<Applicant> findTop20ByNameContainingOrderByNameAscIdAsc(String name);
}
