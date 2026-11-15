package com.publicservice.agent_system.applicant;

import com.publicservice.agent_system.global.exception.BadRequestException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ApplicantService {

    private final ApplicantRepository applicantRepository;

    /** 신청인 전체 목록은 주지 않고, 이름으로 검색한 결과만 준다 (개인정보 최소 노출) */
    public List<ApplicantResponse> search(String name) {
        if (name == null || name.isBlank()) {
            throw new BadRequestException("NAME_REQUIRED", "검색할 신청인 이름을 입력하세요.");
        }
        return applicantRepository.findTop20ByNameContainingOrderByNameAscIdAsc(name.trim()).stream()
                .map(ApplicantResponse::from)
                .toList();
    }
}
