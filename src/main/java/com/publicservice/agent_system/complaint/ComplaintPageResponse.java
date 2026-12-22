package com.publicservice.agent_system.complaint;

import java.util.List;

/**
 * 민원 목록 한 페이지
 *  - content: 이 페이지의 민원 (최대 size건)
 *  - page: 현재 페이지 번호 (0부터), totalElements: 조건에 맞는 전체 건수, totalPages: 전체 페이지 수
 *  - delayedCount: 조건에 맞는 민원 중 지연 건수
 */
public record ComplaintPageResponse(
        List<ComplaintResponse> content,
        int page,
        int size,
        long totalElements,
        int totalPages,
        long delayedCount
) {
}
