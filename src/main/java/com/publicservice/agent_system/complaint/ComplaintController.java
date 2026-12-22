package com.publicservice.agent_system.complaint;

import com.publicservice.agent_system.auth.LoginEmployee;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.net.URI;
import java.util.List;

@RestController
@RequestMapping("/api/complaints")
@RequiredArgsConstructor
public class ComplaintController {

    private final ComplaintService complaintService;

    /** 민원 목록 (페이지 단위): GET /api/complaints?status=IN_PROGRESS&page=0&size=20 */
    @GetMapping
    public ComplaintPageResponse getComplaints(
            @RequestParam(required = false) ComplaintStatus status,     // 선택
            @RequestParam(defaultValue = "0") int page,                 // 0부터 시작
            @RequestParam(defaultValue = "20") int size) {
        return complaintService.findPage(status, page, size);
    }

    @GetMapping("/{id}")
    public ComplaintResponse getComplaint(@PathVariable Long id) {
        return complaintService.findById(id);
    }

    /** 상태 변경 이력 */
    @GetMapping("/{id}/histories")
    public List<ComplaintHistoryResponse> getHistories(@PathVariable Long id) {
        return complaintService.findHistories(id);
    }

    /** 민원 접수 → 201 Created */
    @PostMapping
    public ResponseEntity<ComplaintResponse> createComplaint(
            @Valid @RequestBody ComplaintCreateRequest request) {
        ComplaintResponse response = complaintService.create(request);
        return ResponseEntity
                .created(URI.create("/api/complaints/" + response.id()))
                .body(response);
    }

    /** 민원 상태 변경 (배정, 처리중, 완료, 반려) */
    @PatchMapping("/{id}/status")
    public ComplaintResponse changeStatus(@PathVariable Long id,
                                          @Valid @RequestBody ComplaintStatusChangeRequest request,
                                          @AuthenticationPrincipal LoginEmployee loginEmployee) {   // 세션의 로그인 사용자
        return complaintService.changeStatus(id, request, loginEmployee);
    }
}
