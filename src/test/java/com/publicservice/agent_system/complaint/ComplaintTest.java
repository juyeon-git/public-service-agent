package com.publicservice.agent_system.complaint;

import com.publicservice.agent_system.applicant.Applicant;
import com.publicservice.agent_system.department.Department;
import com.publicservice.agent_system.employee.Employee;
import com.publicservice.agent_system.global.exception.ConflictException;
import com.publicservice.agent_system.servicetype.ServiceType;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * 민원 Entity의 상태 변경 규칙 테스트 (DB 없이 실행되는 단위 테스트).
 * Entity 객체는 생성자가 막혀 있어서, 필요한 연관 객체(부서·직원 등)는 Mockito로 가짜 객체를 만든다.
 */
@DisplayName("민원 상태 변경 규칙")
class ComplaintTest {

    private static final LocalDateTime RECEIVED_AT = LocalDateTime.of(2026, 10, 2, 18, 0);

    private ServiceType roadDamage;     // 처리기한 3일
    private Employee jungde;
    private Department roadDept;

    @BeforeEach
    void setUp() {
        roadDamage = mock(ServiceType.class);
        when(roadDamage.getSlaDays()).thenReturn(3);

        roadDept = mock(Department.class);
        jungde = mock(Employee.class);
        when(jungde.getDepartment()).thenReturn(roadDept);
    }

    private Complaint newComplaint() {
        return Complaint.receive(mock(Applicant.class), roadDamage, "도로 표지판 파손 신고", "내용", RECEIVED_AT);
    }

    @Test
    @DisplayName("접수하면 상태는 '접수'이고, 처리기한은 접수 시각 + 업무 유형의 처리기한 일수다")
    void receive() {
        Complaint c = newComplaint();

        assertEquals(ComplaintStatus.RECEIVED, c.getStatus());
        assertEquals(LocalDateTime.of(2026, 10, 5, 18, 0), c.getDueAt());
        assertNull(c.getCompletedAt());
    }

    @Test
    @DisplayName("배정하면 담당 부서가 담당자의 부서로 자동 지정된다")
    void assignSetsDepartment() {
        Complaint c = newComplaint();

        c.assign(jungde, RECEIVED_AT.plusHours(1));

        assertEquals(ComplaintStatus.ASSIGNED, c.getStatus());
        assertSame(jungde, c.getAssignee());
        assertSame(roadDept, c.getDepartment());
    }

    @Test
    @DisplayName("정상 흐름: 접수 → 배정 → 처리중 → 완료, 완료하면 완료 일시가 기록된다")
    void normalFlow() {
        Complaint c = newComplaint();
        LocalDateTime doneAt = RECEIVED_AT.plusDays(1);

        c.assign(jungde, RECEIVED_AT.plusHours(1));
        c.startProgress(RECEIVED_AT.plusHours(2));
        c.complete(doneAt);

        assertEquals(ComplaintStatus.COMPLETED, c.getStatus());
        assertEquals(doneAt, c.getCompletedAt());
    }

    @Nested
    @DisplayName("정해진 순서를 어기면 INVALID_STATUS_TRANSITION(409)")
    class InvalidTransition {

        @Test
        @DisplayName("배정 없이 바로 처리 시작할 수 없다")
        void startWithoutAssign() {
            Complaint c = newComplaint();

            ConflictException e = assertThrows(ConflictException.class, () -> c.startProgress(RECEIVED_AT));
            assertEquals("INVALID_STATUS_TRANSITION", e.getCode());
        }

        @Test
        @DisplayName("처리 시작 없이 바로 완료할 수 없다")
        void completeWithoutProgress() {
            Complaint c = newComplaint();
            c.assign(jungde, RECEIVED_AT);

            assertThrows(ConflictException.class, () -> c.complete(RECEIVED_AT));
        }

        @Test
        @DisplayName("완료된 민원은 반려할 수 없다")
        void rejectAfterComplete() {
            Complaint c = newComplaint();
            c.assign(jungde, RECEIVED_AT);
            c.startProgress(RECEIVED_AT);
            c.complete(RECEIVED_AT);

            assertThrows(ConflictException.class, () -> c.reject(RECEIVED_AT));
        }

        @Test
        @DisplayName("반려된 민원은 다시 배정할 수 없다")
        void assignAfterReject() {
            Complaint c = newComplaint();
            c.reject(RECEIVED_AT);

            assertThrows(ConflictException.class, () -> c.assign(jungde, RECEIVED_AT));
        }
    }

    @Test
    @DisplayName("배정 상태에서는 다른 담당자로 재배정할 수 있다")
    void reassign() {
        Complaint c = newComplaint();
        Employee other = mock(Employee.class);
        when(other.getDepartment()).thenReturn(mock(Department.class));

        c.assign(jungde, RECEIVED_AT);
        c.assign(other, RECEIVED_AT.plusHours(1));

        assertSame(other, c.getAssignee());
    }

    @Nested
    @DisplayName("지연 판단")
    class Delay {

        @Test
        @DisplayName("미완료 민원: 지금이 처리기한을 지났으면 지연")
        void openAndOverdue() {
            Complaint c = newComplaint();   // 기한 10-05 18:00

            assertFalse(c.isDelayed(LocalDateTime.of(2026, 10, 5, 17, 59)));
            assertTrue(c.isDelayed(LocalDateTime.of(2026, 10, 5, 18, 1)));
        }

        @Test
        @DisplayName("완료 민원: 지금 시각과 관계없이 완료 일시가 기한보다 늦었는지로 판단")
        void completedLate() {
            Complaint c = newComplaint();
            c.assign(jungde, RECEIVED_AT);
            c.startProgress(RECEIVED_AT);
            c.complete(LocalDateTime.of(2026, 10, 6, 9, 0));     // 기한보다 늦게 완료

            assertTrue(c.isDelayed(LocalDateTime.of(2026, 12, 1, 0, 0)));
        }

        @Test
        @DisplayName("기한 안에 완료한 민원은 시간이 지나도 지연이 아니다")
        void completedOnTime() {
            Complaint c = newComplaint();
            c.assign(jungde, RECEIVED_AT);
            c.startProgress(RECEIVED_AT);
            c.complete(LocalDateTime.of(2026, 10, 4, 9, 0));

            assertFalse(c.isDelayed(LocalDateTime.of(2026, 12, 1, 0, 0)));
        }
    }
}
