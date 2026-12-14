-- =========================================
-- 002. AI 업무지원 대화 기록 (2026-12)
-- 이미 만들어진 DB에는 이 파일만 실행한다. (schema.sql에도 같은 내용이 들어 있음)
-- =========================================

-- 7. AI 대화방 (직원별)
CREATE TABLE agent_conversation (
    conversation_id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    employee_id     BIGINT       NOT NULL REFERENCES employee (employee_id),
    title           VARCHAR(100) NOT NULL,
    created_at      TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at      TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP
);
-- "내 대화 목록을 최근 순으로" 조회용
CREATE INDEX idx_agent_conversation_employee ON agent_conversation (employee_id, updated_at DESC);

-- 8. AI 대화 메시지 (대화방을 지우면 메시지도 함께 삭제)
CREATE TABLE agent_message (
    message_id      BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    conversation_id BIGINT       NOT NULL REFERENCES agent_conversation (conversation_id) ON DELETE CASCADE,
    role            VARCHAR(20)  NOT NULL CHECK (role IN ('USER', 'ASSISTANT')),
    content         TEXT         NOT NULL,
    tool_calls      TEXT,                    -- AI가 사용한 도구 기록 (JSON 문자열)
    created_at      TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP
);
CREATE INDEX idx_agent_message_conversation ON agent_message (conversation_id, message_id);

COMMENT ON TABLE agent_conversation IS 'AI 업무지원 대화방';
COMMENT ON TABLE agent_message      IS 'AI 업무지원 대화 메시지';
