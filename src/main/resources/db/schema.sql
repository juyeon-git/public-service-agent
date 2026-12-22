-- =========================================
-- 공공서비스 민원 처리 시스템 - 초기 스키마
-- =========================================

-- 1. 부서
CREATE TABLE department (
                            department_id   BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
                            name            VARCHAR(50)  NOT NULL UNIQUE,
                            created_at      TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP
);

-- 2. 직원 (= 시스템 사용자)
CREATE TABLE employee (
                          employee_id     BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
                          department_id   BIGINT       NOT NULL REFERENCES department (department_id),
                          login_id        VARCHAR(50)  NOT NULL UNIQUE,
                          password_hash   VARCHAR(100) NOT NULL,
                          name            VARCHAR(50)  NOT NULL,
                          role            VARCHAR(20)  NOT NULL CHECK (role IN ('STAFF', 'ADMIN')),
                          created_at      TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP
);

-- 3. 신청인
CREATE TABLE applicant (
                           applicant_id    BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
                           name            VARCHAR(50)  NOT NULL,
                           phone           VARCHAR(20),
                           email           VARCHAR(100),
                           created_at      TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP
);

-- 4. 업무 유형
CREATE TABLE service_type (
                              service_type_id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
                              department_id   BIGINT       NOT NULL REFERENCES department (department_id),
                              name            VARCHAR(100) NOT NULL UNIQUE,
                              description     TEXT,
                              sla_days        INTEGER      NOT NULL CHECK (sla_days > 0),
                              is_active       BOOLEAN      NOT NULL DEFAULT TRUE
);

-- 5. 민원
CREATE TABLE complaint (
                           complaint_id    BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
                           applicant_id    BIGINT       NOT NULL REFERENCES applicant (applicant_id),
                           service_type_id BIGINT       NOT NULL REFERENCES service_type (service_type_id),
                           department_id   BIGINT       REFERENCES department (department_id),
                           assignee_id     BIGINT       REFERENCES employee (employee_id),
                           title           VARCHAR(200) NOT NULL,
                           content         TEXT         NOT NULL,
                           status          VARCHAR(20)  NOT NULL DEFAULT 'RECEIVED'
                               CHECK (status IN ('RECEIVED', 'ASSIGNED', 'IN_PROGRESS', 'COMPLETED', 'REJECTED')),
                           received_at     TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
                           due_at          TIMESTAMP    NOT NULL,
                           completed_at    TIMESTAMP,
                           created_at      TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
                           updated_at      TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
                           CHECK (due_at >= received_at),
                           CHECK (completed_at IS NULL OR completed_at >= received_at)
);

-- 6. 민원 상태 변경 이력
CREATE TABLE complaint_status_history (
                                          history_id      BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
                                          complaint_id    BIGINT       NOT NULL REFERENCES complaint (complaint_id),
                                          from_status     VARCHAR(20),
                                          to_status       VARCHAR(20)  NOT NULL
                                              CHECK (to_status IN ('RECEIVED', 'ASSIGNED', 'IN_PROGRESS', 'COMPLETED', 'REJECTED')),
                                          changed_by      BIGINT       REFERENCES employee (employee_id),
                                          changed_at      TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
                                          memo            VARCHAR(500)
);

-- 테이블 설명 (DBeaver, ERD에 표시됨)
COMMENT ON TABLE department               IS '부서';
COMMENT ON TABLE employee                 IS '직원(시스템 사용자)';
COMMENT ON TABLE applicant                IS '민원 신청인';
COMMENT ON TABLE service_type             IS '업무 유형';
COMMENT ON TABLE complaint                IS '민원';
COMMENT ON TABLE complaint_status_history IS '민원 상태 변경 이력';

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
    sources         TEXT,                    -- AI 답변의 출처 문서 (JSON 문자열)
    created_at      TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP
);
CREATE INDEX idx_agent_message_conversation ON agent_message (conversation_id, message_id);

COMMENT ON TABLE agent_conversation IS 'AI 업무지원 대화방';
COMMENT ON TABLE agent_message      IS 'AI 업무지원 대화 메시지';

-- 벡터(숫자 배열) 저장·검색 기능 켜기 (pgvector)
CREATE EXTENSION IF NOT EXISTS vector;

-- 9. 업무 문서 (src/main/resources/docs/*.md 파일 1개 = 1행)
CREATE TABLE document (
    document_id     BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    file_name       VARCHAR(200) NOT NULL UNIQUE,
    title           VARCHAR(200) NOT NULL,
    content_hash    CHAR(64)     NOT NULL,          -- 파일 내용이 바뀌었는지 확인용 (SHA-256)
    created_at      TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at      TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP
);

-- 10. 문서 조각 + 임베딩 벡터 (bge-m3 모델 = 1024차원)
CREATE TABLE document_chunk (
    chunk_id        BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    document_id     BIGINT       NOT NULL REFERENCES document (document_id) ON DELETE CASCADE,
    chunk_index     INTEGER      NOT NULL,
    section         VARCHAR(200) NOT NULL,           -- 문서 안의 소제목 (출처 표시용)
    content         TEXT         NOT NULL,
    embedding       vector(1024) NOT NULL,
    UNIQUE (document_id, chunk_index)
);
-- 코사인 거리 기준 근사 검색 인덱스 (HNSW)
CREATE INDEX idx_document_chunk_embedding ON document_chunk USING hnsw (embedding vector_cosine_ops);

COMMENT ON TABLE document       IS '업무 문서(지침)';
COMMENT ON TABLE document_chunk IS '업무 문서 조각 + 임베딩 벡터 (RAG 검색용)';

-- 성능 개선 인덱스 (민원 10만 건 기준 EXPLAIN ANALYZE로 확인 후 추가)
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
