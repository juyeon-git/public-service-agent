-- =========================================
-- 003. 업무 문서 검색(RAG) (2026-12)
-- 이미 만들어진 DB에는 이 파일만 실행한다. 여러 번 실행해도 안전하다(IF NOT EXISTS).
-- =========================================

-- 벡터(숫자 배열) 저장·검색 기능 켜기 (pgvector)
CREATE EXTENSION IF NOT EXISTS vector;

-- 9. 업무 문서 (src/main/resources/docs/*.md 파일 1개 = 1행)
CREATE TABLE IF NOT EXISTS document (
    document_id     BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    file_name       VARCHAR(200) NOT NULL UNIQUE,
    title           VARCHAR(200) NOT NULL,
    content_hash    CHAR(64)     NOT NULL,          -- 파일 내용이 바뀌었는지 확인용 (SHA-256)
    created_at      TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at      TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP
);

-- 10. 문서 조각 + 임베딩 벡터 (bge-m3 모델 = 1024차원)
CREATE TABLE IF NOT EXISTS document_chunk (
    chunk_id        BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    document_id     BIGINT       NOT NULL REFERENCES document (document_id) ON DELETE CASCADE,
    chunk_index     INTEGER      NOT NULL,
    section         VARCHAR(200) NOT NULL,           -- 문서 안의 소제목 (출처 표시용)
    content         TEXT         NOT NULL,
    embedding       vector(1024) NOT NULL,
    UNIQUE (document_id, chunk_index)
);
-- 코사인 거리 기준 근사 검색 인덱스 (HNSW)
CREATE INDEX IF NOT EXISTS idx_document_chunk_embedding ON document_chunk USING hnsw (embedding vector_cosine_ops);

-- AI 답변의 출처(근거 문서) 기록
ALTER TABLE agent_message ADD COLUMN IF NOT EXISTS sources TEXT;

COMMENT ON TABLE document       IS '업무 문서(지침)';
COMMENT ON TABLE document_chunk IS '업무 문서 조각 + 임베딩 벡터 (RAG 검색용)';
