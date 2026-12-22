package com.publicservice.agent_system.applicant;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("신청인 연락처 마스킹 (개인정보 보호)")
class ApplicantResponseTest {

    @Test
    @DisplayName("010-1234-5678 → 010-****-5678")
    void maskMiddle() {
        assertEquals("010-****-5678", ApplicantResponse.maskPhone("010-1234-5678"));
        assertEquals("02-***-4567", ApplicantResponse.maskPhone("02-123-4567"));
    }

    @Test
    @DisplayName("하이픈이 없으면 끝 4자리만 보인다")
    void maskWithoutHyphen() {
        assertEquals("*******5678", ApplicantResponse.maskPhone("01012345678"));
    }

    @Test
    @DisplayName("연락처가 없으면 null")
    void empty() {
        assertNull(ApplicantResponse.maskPhone(null));
        assertNull(ApplicantResponse.maskPhone(" "));
    }
}
