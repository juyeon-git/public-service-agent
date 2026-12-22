package com.publicservice.agent_system.document;

import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.jdbc.core.namedparam.SqlParameterSource;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

/**
 * 문서·벡터 저장소.
 * vector 타입 컬럼은 JPA가 기본으로 다루지 못해서, SQL을 직접 쓰는 JdbcTemplate을 사용한다.
 */
@Repository
public class DocumentStore {

    private final NamedParameterJdbcTemplate jdbc;

    public DocumentStore(NamedParameterJdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public long count() {
        Long n = jdbc.getJdbcTemplate().queryForObject("SELECT COUNT(*) FROM document", Long.class);
        return n == null ? 0 : n;
    }

    public Optional<String> findHash(String fileName) {
        List<String> hashes = jdbc.queryForList(
                "SELECT content_hash FROM document WHERE file_name = :fileName",
                new MapSqlParameterSource("fileName", fileName), String.class);
        return hashes.stream().findFirst();
    }

    /** 문서 1개 저장: 문서 행을 만들거나 갱신하고, 조각은 모두 지운 뒤 새로 넣는다 (하나의 트랜잭션) */
    @Transactional
    public void save(String fileName, String title, String hash,
                     List<DocumentChunker.Chunk> chunks, List<float[]> embeddings) {
        Long documentId = jdbc.queryForObject("""
                        INSERT INTO document (file_name, title, content_hash)
                        VALUES (:fileName, :title, :hash)
                        ON CONFLICT (file_name) DO UPDATE
                            SET title = EXCLUDED.title, content_hash = EXCLUDED.content_hash, updated_at = CURRENT_TIMESTAMP
                        RETURNING document_id
                        """,
                new MapSqlParameterSource().addValue("fileName", fileName).addValue("title", title).addValue("hash", hash),
                Long.class);

        jdbc.update("DELETE FROM document_chunk WHERE document_id = :id", new MapSqlParameterSource("id", documentId));

        SqlParameterSource[] rows = new SqlParameterSource[chunks.size()];
        for (int i = 0; i < chunks.size(); i++) {
            DocumentChunker.Chunk c = chunks.get(i);
            rows[i] = new MapSqlParameterSource()
                    .addValue("documentId", documentId)
                    .addValue("index", c.index())
                    .addValue("section", c.section())
                    .addValue("content", c.content())
                    .addValue("embedding", toVectorLiteral(embeddings.get(i)));
        }
        jdbc.batchUpdate("""
                INSERT INTO document_chunk (document_id, chunk_index, section, content, embedding)
                VALUES (:documentId, :index, :section, :content, CAST(:embedding AS vector))
                """, rows);
    }

    /** 폴더에서 사라진 파일의 문서는 지운다 (조각은 ON DELETE CASCADE로 함께 삭제) */
    @Transactional
    public int deleteExcept(Collection<String> fileNames) {
        if (fileNames.isEmpty()) {
            return jdbc.getJdbcTemplate().update("DELETE FROM document");
        }
        return jdbc.update("DELETE FROM document WHERE file_name NOT IN (:names)",
                new MapSqlParameterSource("names", fileNames));
    }

    public List<DocumentResponse> findAll() {
        return jdbc.query("""
                        SELECT d.document_id, d.file_name, d.title, d.updated_at, COUNT(c.chunk_id) AS chunk_count
                        FROM document d
                        LEFT JOIN document_chunk c ON c.document_id = d.document_id
                        GROUP BY d.document_id
                        ORDER BY d.file_name
                        """,
                (rs, i) -> new DocumentResponse(rs.getLong("document_id"), rs.getString("file_name"),
                        rs.getString("title"), rs.getInt("chunk_count"),
                        rs.getTimestamp("updated_at").toLocalDateTime()));
    }

    /** 질문 벡터와 가장 가까운 조각 찾기. <=> 는 pgvector의 코사인 거리 연산자 (0에 가까울수록 비슷) */
    public List<DocumentSearchResult> search(float[] queryVector, int limit) {
        return jdbc.query("""
                        SELECT c.chunk_id, d.title, c.section, c.content,
                               1 - (c.embedding <=> CAST(:query AS vector)) AS similarity
                        FROM document_chunk c
                        JOIN document d ON d.document_id = c.document_id
                        ORDER BY c.embedding <=> CAST(:query AS vector)
                        LIMIT :limit
                        """,
                new MapSqlParameterSource().addValue("query", toVectorLiteral(queryVector)).addValue("limit", limit),
                (rs, i) -> new DocumentSearchResult(rs.getLong("chunk_id"), rs.getString("title"),
                        rs.getString("section"), rs.getString("content"),
                        rs.getDouble("similarity"), rs.getDouble("similarity")));
    }

    /** [0.12,-0.03,...] 형식 (pgvector가 읽는 글자 형식) */
    static String toVectorLiteral(float[] vector) {
        StringBuilder sb = new StringBuilder("[");
        for (int i = 0; i < vector.length; i++) {
            if (i > 0) {
                sb.append(',');
            }
            sb.append(vector[i]);
        }
        return sb.append(']').toString();
    }
}
