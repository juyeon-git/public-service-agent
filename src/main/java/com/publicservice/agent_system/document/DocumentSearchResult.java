package com.publicservice.agent_system.document;

/**
 * 문서 검색 결과 한 건.
 *  - similarity: 의미(벡터) 유사도 (1에 가까울수록 비슷)
 *  - score: 의미 유사도 + 핵심 단어 일치 점수 (이 값으로 순위를 정함)
 */
public record DocumentSearchResult(Long chunkId, String title, String section, String content,
                                   double similarity, double score) {

    public DocumentSearchResult withScore(double newScore) {
        return new DocumentSearchResult(chunkId, title, section, content, similarity, newScore);
    }
}
