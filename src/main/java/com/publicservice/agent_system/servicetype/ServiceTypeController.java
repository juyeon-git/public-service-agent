package com.publicservice.agent_system.servicetype;

import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/service-types")
@RequiredArgsConstructor
public class ServiceTypeController {

    private final ServiceTypeService serviceTypeService;

    @GetMapping                       // GET /api/service-types (사용 중인 업무 유형만)
    public List<ServiceTypeResponse> getActiveServiceTypes() {
        return serviceTypeService.findActive();
    }
}
