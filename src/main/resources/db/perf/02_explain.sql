-- =========================================
-- 느린 쿼리 확인: 실행 계획(EXPLAIN ANALYZE)
--  - 한 문장씩 커서를 두고 Ctrl + Enter
--  - 결과 맨 아래 "Execution Time: ○○ ms"가 실제 걸린 시간
--  - "Seq Scan" = 테이블 전체를 처음부터 끝까지 읽음 (데이터가 많으면 느림)
--  - "Index Scan" / "Bitmap Index Scan" = 인덱스로 필요한 행만 찾음
-- =========================================

-- ① 월별 부서 지연 통계 (통계 화면, 월간 보고서, AI 통계 도구)
EXPLAIN (ANALYZE, BUFFERS)
SELECT d.name,
       COUNT(*),
       SUM(CASE WHEN (c.completed_at IS NOT NULL AND c.completed_at > c.due_at)
                  OR (c.completed_at IS NULL AND c.due_at < now()) THEN 1 ELSE 0 END)
FROM complaint c
JOIN department d ON d.department_id = c.department_id
WHERE c.received_at >= '2026-11-01' AND c.received_at < '2026-12-01'
GROUP BY d.name;

-- ② 기한 초과 미완료 민원 (통계 화면, 보고서, AI 도구)
EXPLAIN (ANALYZE, BUFFERS)
SELECT c.complaint_id, c.title, c.due_at
FROM complaint c
WHERE c.completed_at IS NULL AND c.due_at < now()
ORDER BY c.due_at;

-- ③ 상태별 민원 목록, 최신 20건 (민원 목록 화면의 상태 필터)
EXPLAIN (ANALYZE, BUFFERS)
SELECT c.complaint_id, c.title, c.received_at
FROM complaint c
WHERE c.status = 'IN_PROGRESS'
ORDER BY c.received_at DESC
LIMIT 20;

-- ④ 민원 1건의 처리 이력 (민원 상세 화면)
EXPLAIN (ANALYZE, BUFFERS)
SELECT *
FROM complaint_status_history h
WHERE h.complaint_id = (SELECT MAX(complaint_id) FROM complaint)
ORDER BY h.changed_at, h.history_id;
