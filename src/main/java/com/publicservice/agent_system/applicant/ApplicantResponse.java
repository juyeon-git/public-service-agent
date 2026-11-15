package com.publicservice.agent_system.applicant;

/** 신청인 검색 결과. 연락처는 마스킹해서 내보낸다 (동명이인 구분용으로 끝자리만 보이게) */
public record ApplicantResponse(Long id, String name, String maskedPhone) {

    public static ApplicantResponse from(Applicant a) {
        return new ApplicantResponse(a.getId(), a.getName(), maskPhone(a.getPhone()));
    }

    // 010-1234-5678 → 010-****-5678
    static String maskPhone(String phone) {
        if (phone == null || phone.isBlank()) {
            return null;
        }
        String[] parts = phone.split("-");
        if (parts.length == 3) {
            return parts[0] + "-" + "*".repeat(parts[1].length()) + "-" + parts[2];
        }
        int visible = Math.min(4, phone.length());
        return "*".repeat(phone.length() - visible) + phone.substring(phone.length() - visible);
    }
}
