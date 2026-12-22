package com.publicservice.agent_system.complaint;

import com.publicservice.agent_system.applicant.Applicant;
import com.publicservice.agent_system.applicant.ApplicantRepository;
import com.publicservice.agent_system.auth.LoginEmployee;
import com.publicservice.agent_system.department.Department;
import com.publicservice.agent_system.employee.Employee;
import com.publicservice.agent_system.employee.EmployeeRepository;
import com.publicservice.agent_system.employee.EmployeeRole;
import com.publicservice.agent_system.global.exception.BadRequestException;
import com.publicservice.agent_system.global.exception.ForbiddenException;
import com.publicservice.agent_system.global.exception.NotFoundException;
import com.publicservice.agent_system.servicetype.ServiceType;
import com.publicservice.agent_system.servicetype.ServiceTypeRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/**
 * 민원 상태 변경 서비스의 권한 규칙 테스트.
 * Repository(DB)는 Mockito 가짜 객체로 바꿔서 DB 없이 Service 로직만 검사한다.
 */
@DisplayName("민원 상태 변경 권한")
class ComplaintServiceTest {

    private ComplaintRepository complaintRepository;
    private ComplaintStatusHistoryRepository historyRepository;
    private EmployeeRepository employeeRepository;
    private ComplaintService service;

    private Employee admin;      // 윤관리 (관리자)
    private Employee jungde;     // 정다은 (직원, 담당자)
    private Employee kimcs;      // 김철수 (직원, 담당자 아님)
    private Complaint complaint; // 정다은에게 배정된 민원

    @BeforeEach
    void setUp() {
        complaintRepository = mock(ComplaintRepository.class);
        historyRepository = mock(ComplaintStatusHistoryRepository.class);
        employeeRepository = mock(EmployeeRepository.class);
        service = new ComplaintService(complaintRepository, historyRepository,
                mock(ApplicantRepository.class), mock(ServiceTypeRepository.class), employeeRepository);

        admin = employee(6L, "admin", "윤관리", EmployeeRole.ADMIN);
        jungde = employee(4L, "jungde", "정다은", EmployeeRole.STAFF);
        kimcs = employee(1L, "kimcs", "김철수", EmployeeRole.STAFF);

        ServiceType roadDamage = mock(ServiceType.class);
        when(roadDamage.getSlaDays()).thenReturn(3);
        complaint = Complaint.receive(mock(Applicant.class), roadDamage, "도로 파손", "내용", LocalDateTime.now());
        complaint.assign(jungde, LocalDateTime.now());

        when(complaintRepository.findWithDetailsById(12L)).thenReturn(Optional.of(complaint));
    }

    private Employee employee(Long id, String loginId, String name, EmployeeRole role) {
        Department dept = mock(Department.class);
        when(dept.getName()).thenReturn("도로관리부");
        Employee e = mock(Employee.class);
        when(e.getId()).thenReturn(id);
        when(e.getLoginId()).thenReturn(loginId);
        when(e.getName()).thenReturn(name);
        when(e.getRole()).thenReturn(role);
        when(e.getDepartment()).thenReturn(dept);
        when(e.getPasswordHash()).thenReturn("hash");
        when(employeeRepository.findById(id)).thenReturn(Optional.of(e));
        return e;
    }

    private ComplaintStatusChangeRequest request(ComplaintStatus to, Long assigneeId, String memo) {
        return new ComplaintStatusChangeRequest(to, assigneeId, memo);
    }

    @Test
    @DisplayName("직원은 배정할 수 없다 → ADMIN_ONLY(403)")
    void staffCannotAssign() {
        ForbiddenException e = assertThrows(ForbiddenException.class, () ->
                service.changeStatus(12L, request(ComplaintStatus.ASSIGNED, 1L, null), new LoginEmployee(jungde)));

        assertEquals("ADMIN_ONLY", e.getCode());
        verify(historyRepository, never()).save(any());          // 이력도 남지 않아야 함
    }

    @Test
    @DisplayName("담당자가 아닌 직원은 처리할 수 없다 → NOT_ASSIGNEE(403)")
    void otherStaffCannotProcess() {
        ForbiddenException e = assertThrows(ForbiddenException.class, () ->
                service.changeStatus(12L, request(ComplaintStatus.IN_PROGRESS, null, null), new LoginEmployee(kimcs)));

        assertEquals("NOT_ASSIGNEE", e.getCode());
        assertEquals(ComplaintStatus.ASSIGNED, complaint.getStatus());   // 상태도 그대로
    }

    @Test
    @DisplayName("담당자 본인은 처리 시작할 수 있고, 이력에 본인이 처리자로 기록된다")
    void assigneeCanProcess() {
        ComplaintResponse response = service.changeStatus(12L,
                request(ComplaintStatus.IN_PROGRESS, null, "현장 확인"), new LoginEmployee(jungde));

        assertEquals(ComplaintStatus.IN_PROGRESS, response.status());
        verify(historyRepository).save(argThat((ComplaintStatusHistory h) ->
                h.getChangedBy() == jungde && h.getToStatus() == ComplaintStatus.IN_PROGRESS));
    }

    @Test
    @DisplayName("관리자는 다른 직원에게 재배정할 수 있다")
    void adminCanReassign() {
        ComplaintResponse response = service.changeStatus(12L,
                request(ComplaintStatus.ASSIGNED, 1L, null), new LoginEmployee(admin));

        assertEquals("김철수", response.assigneeName());
    }

    @Test
    @DisplayName("배정할 때 담당자를 안 고르면 ASSIGNEE_REQUIRED(400)")
    void assignWithoutAssignee() {
        BadRequestException e = assertThrows(BadRequestException.class, () ->
                service.changeStatus(12L, request(ComplaintStatus.ASSIGNED, null, null), new LoginEmployee(admin)));

        assertEquals("ASSIGNEE_REQUIRED", e.getCode());
    }

    @Test
    @DisplayName("반려할 때 사유(메모)가 없으면 REJECT_REASON_REQUIRED(400)")
    void rejectWithoutReason() {
        BadRequestException e = assertThrows(BadRequestException.class, () ->
                service.changeStatus(12L, request(ComplaintStatus.REJECTED, null, "  "), new LoginEmployee(jungde)));

        assertEquals("REJECT_REASON_REQUIRED", e.getCode());
    }

    @Test
    @DisplayName("없는 민원 번호면 COMPLAINT_NOT_FOUND(404)")
    void notFound() {
        when(complaintRepository.findWithDetailsById(999L)).thenReturn(Optional.empty());

        NotFoundException e = assertThrows(NotFoundException.class, () ->
                service.changeStatus(999L, request(ComplaintStatus.IN_PROGRESS, null, null), new LoginEmployee(admin)));

        assertEquals("COMPLAINT_NOT_FOUND", e.getCode());
    }
}
