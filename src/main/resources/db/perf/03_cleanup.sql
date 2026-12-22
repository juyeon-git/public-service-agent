-- 성능 테스트 데이터 삭제 (원래 가상 데이터 12건만 남김). Alt + X
DELETE FROM complaint_status_history
WHERE complaint_id IN (SELECT complaint_id FROM complaint WHERE title LIKE '[대량]%');
DELETE FROM complaint WHERE title LIKE '[대량]%';
DELETE FROM applicant WHERE name LIKE '테스트신청인%';
ANALYZE applicant;
ANALYZE complaint;
ANALYZE complaint_status_history;
