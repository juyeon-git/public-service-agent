-- =========================================
-- 성능 테스트용 대량 가상 데이터 (민원 10만 건, 처리 이력 약 18만 건, 신청인 5천 명)
--  - 민원 제목은 "[대량]"으로 시작, 신청인 이름은 "테스트신청인"으로 시작 → 03_cleanup.sql로 한 번에 삭제
--  - 접수일은 2025-01-01 ~ 2026-12-15 사이 무작위
--  - 상태 비율: 완료 80%, 반려 5%, 처리중 7%, 배정 5%, 접수 3% (단, 60일보다 오래된 미완료는 완료로 → 미완료는 최근 민원에 몰림)
--  - 완료·반려 민원의 약 25%는 처리기한보다 늦게 끝남(지연)
-- DBeaver에서 Alt + X 로 전체 실행 (수십 초 걸릴 수 있음)
-- =========================================

-- 1) 신청인 5,000명
INSERT INTO applicant (name, phone, email)
SELECT '테스트신청인' || g,
       '010-' || lpad((g % 10000)::text, 4, '0') || '-' || lpad(((g * 7) % 10000)::text, 4, '0'),
       NULL
FROM generate_series(1, 5000) AS g;

-- 2) 민원 100,000건
WITH first_applicant AS (
    SELECT MIN(applicant_id) AS id FROM applicant WHERE name LIKE '테스트신청인%'
),
base AS (
    SELECT g,
           1 + (g % 5)                                                          AS service_type_id,
           TIMESTAMP '2025-01-01'
               + random() * (TIMESTAMP '2026-12-15' - TIMESTAMP '2025-01-01')   AS received_at,
           random()                                                             AS r_status,
           random()                                                             AS r_late,
           random()                                                             AS r_days
    FROM generate_series(1, 100000) AS g
),
typed AS (
    SELECT b.*, s.name AS service_name, s.sla_days, s.department_id AS type_department_id,
           CASE WHEN r_status < 0.80 THEN 'COMPLETED'
                WHEN r_status < 0.85 THEN 'REJECTED'
                -- 60일보다 오래된 민원은 처리가 끝난 것으로 (현실처럼 미완료는 최근 민원에 몰리게)
                WHEN b.received_at < now() - INTERVAL '60 days' THEN 'COMPLETED'
                WHEN r_status < 0.92 THEN 'IN_PROGRESS'
                WHEN r_status < 0.97 THEN 'ASSIGNED'
                ELSE 'RECEIVED' END AS status
    FROM base b
    JOIN service_type s ON s.service_type_id = b.service_type_id
)
INSERT INTO complaint (applicant_id, service_type_id, department_id, assignee_id,
                       title, content, status, received_at, due_at, completed_at)
SELECT fa.id + (t.g % 5000),
       t.service_type_id,
       CASE WHEN t.status = 'RECEIVED' THEN NULL ELSE t.type_department_id END,
       CASE WHEN t.status = 'RECEIVED' THEN NULL
            WHEN t.type_department_id = 1 THEN 1 + (t.g % 2)      -- 장학지원부: 김철수, 이영희
            WHEN t.type_department_id = 2 THEN 3                  -- 보증심사부: 박민수
            WHEN t.type_department_id = 3 THEN 4                  -- 도로관리부: 정다은
            ELSE 5 END,                                           -- 고객지원부: 최현우
       '[대량] ' || t.service_name || ' 민원 ' || t.g,
       '성능 테스트용 가상 민원입니다.',
       t.status,
       t.received_at,
       t.received_at + make_interval(days => t.sla_days),
       CASE WHEN t.status IN ('COMPLETED', 'REJECTED') THEN
                LEAST(now(),
                      t.received_at + CASE WHEN t.r_late < 0.25
                                           THEN make_interval(days => t.sla_days) + t.r_days * INTERVAL '5 days'   -- 지연
                                           ELSE t.r_days * make_interval(days => t.sla_days) END)               -- 기한 내
            END
FROM typed t
CROSS JOIN first_applicant fa;

-- 3) 처리 이력: 모든 대량 민원에 "접수" 1건 + 완료·반려 민원에 최종 처리 1건
INSERT INTO complaint_status_history (complaint_id, from_status, to_status, changed_by, changed_at, memo)
SELECT complaint_id, NULL, 'RECEIVED', NULL, received_at, '접수'
FROM complaint
WHERE title LIKE '[대량]%';

INSERT INTO complaint_status_history (complaint_id, from_status, to_status, changed_by, changed_at, memo)
SELECT complaint_id, 'IN_PROGRESS', status, assignee_id, completed_at,
       CASE WHEN status = 'REJECTED' THEN '중복 민원으로 반려' ELSE '처리 완료' END
FROM complaint
WHERE title LIKE '[대량]%'
  AND status IN ('COMPLETED', 'REJECTED');

-- 4) 통계 정보 갱신 (DB가 실행 계획을 잘 세우도록)
ANALYZE applicant;
ANALYZE complaint;
ANALYZE complaint_status_history;

-- 확인
SELECT (SELECT COUNT(*) FROM complaint)                AS 민원수,
       (SELECT COUNT(*) FROM complaint_status_history) AS 이력수,
       (SELECT COUNT(*) FROM applicant)                AS 신청인수;
