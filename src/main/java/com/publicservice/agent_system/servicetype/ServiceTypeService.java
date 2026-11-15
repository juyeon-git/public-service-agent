package com.publicservice.agent_system.servicetype;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ServiceTypeService {

    private final ServiceTypeRepository serviceTypeRepository;

    public List<ServiceTypeResponse> findActive() {
        return serviceTypeRepository.findByActiveTrueOrderByIdAsc().stream()
                .map(ServiceTypeResponse::from)
                .toList();
    }
}
