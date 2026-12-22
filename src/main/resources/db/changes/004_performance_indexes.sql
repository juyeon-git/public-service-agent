-- =========================================
-- 004. 성능 개선 인덱스 (2026-12)
-- 민원 10만 건 기준 실행 계획(EXPLAIN ANALYZE)으로 느린 쿼리를 확인하고 추가함.
-- 여러 번 실행해도 안전 (IF NOT EXISTS)
-- =========================================

-- ① 기간별 통계·월간 보고서: WHERE received_at >= :from AND received_at < :to
CREATE INDEX IF NOT EXISTS idx_complaint_received_at
    ON complaint (received_at);

-- ② 기한 초과 미완료 민원: WHERE completed_at IS NULL AND due_at < now() ORDER BY due_at
--    부분 인덱스: 미완료 민원(전체의 일부)만 인덱스에 담아 크기가 작고 빠름
CREATE INDEX IF NOT EXISTS idx_complaint_open_due_at
    ON complaint (due_at)
    WHERE completed_at IS NULL;

-- ③ 상태별 민원 목록 최신순: WHERE status = ? ORDER BY received_at DESC
--    복합 인덱스: 조건 컬럼(status) 먼저, 정렬 컬럼(received_at) 다음
CREATE INDEX IF NOT EXISTS idx_complaint_status_received_at
    ON complaint (status, received_at DESC);

-- ④ 민원 상세의 처리 이력: WHERE complaint_id = ? ORDER BY changed_at
--    PostgreSQL은 외래 키(FK)에 인덱스를 자동으로 만들지 않음
CREATE INDEX IF NOT EXISTS idx_history_complaint
    ON complaint_status_history (complaint_id, changed_at);
