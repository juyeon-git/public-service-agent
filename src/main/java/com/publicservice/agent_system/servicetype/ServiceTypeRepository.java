package com.publicservice.agent_system.servicetype;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface ServiceTypeRepository extends JpaRepository<ServiceType, Long> {

    // 사용 중인 업무 유형만 (접수 화면 선택지)
    List<ServiceType> findByActiveTrueOrderByIdAsc();
}
