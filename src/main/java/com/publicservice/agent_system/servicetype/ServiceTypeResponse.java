package com.publicservice.agent_system.servicetype;

public record ServiceTypeResponse(Long id, String name, Integer slaDays) {

    public static ServiceTypeResponse from(ServiceType t) {
        return new ServiceTypeResponse(t.getId(), t.getName(), t.getSlaDays());
    }
}
