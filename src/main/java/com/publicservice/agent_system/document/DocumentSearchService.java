package com.publicservice.agent_system.document;

import com.publicservice.agent_system.agent.openai.EmbeddingClient;
import com.publicservice.agent_system.global.exception.BadRequestException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Set;

/**
 * 하이브리드 검색
 *  ① 의미 검색: 질문을 벡터로 바꿔 가까운 문서 조각 후보를 넉넉히 뽑는다
 *  ② 재정렬(re-ranking): 질문의 핵심 단어가 소제목·본문에 실제로 있으면 점수를 더해 순위를 다시 매긴다
 *  → 의미가 비슷한 글도 찾고, "반려"처럼 정확한 단어가 들어간 조각도 위로 올린다
 */
@Service
@RequiredArgsConstructor
public class DocumentSearchService {

    static final double MIN_SIMILARITY = 0.35;   // 의미 유사도가 이보다 낮으면 관련 없는 것으로 보고 버림
    static final int MAX_TOP_K = 10;
    static final int CANDIDATE_MULTIPLIER = 3;    // 재정렬할 후보를 결과 수의 3배만큼 뽑음
    static final double SECTION_BONUS = 0.10;     // 핵심 단어가 소제목에 있을 때
    static final double CONTENT_BONUS = 0.03;     // 핵심 단어가 본문에 있을 때 (단어마다)

    // 질문에 흔히 들어가지만 검색에 도움이 안 되는 말
    private static final Set<String> STOP_WORDS = Set.of(
            "어떤", "어떻게", "무엇", "뭐야", "뭐", "알려줘", "알려", "주세요", "언제", "언제까지", "어디",
            "있는", "있어", "있나요", "수", "경우", "기준", "때", "하는", "하나요", "해야", "되나요", "돼", "해");

    private final EmbeddingClient embeddingClient;
    private final DocumentStore store;

    public List<DocumentSearchResult> search(String query, int topK) {
        if (query == null || query.isBlank()) {
            throw new BadRequestException("QUERY_REQUIRED", "검색어를 입력하세요.");
        }
        int limit = Math.max(1, Math.min(MAX_TOP_K, topK));
        float[] queryVector = embeddingClient.embed(List.of(query.trim())).get(0);
        List<String> keywords = keywords(query);

        return store.search(queryVector, limit * CANDIDATE_MULTIPLIER).stream()
                .filter(r -> r.similarity() >= MIN_SIMILARITY)
                .map(r -> r.withScore(r.similarity() + keywordBonus(r, keywords)))
                .sorted(Comparator.comparingDouble(DocumentSearchResult::score).reversed())
                .limit(limit)
                .toList();
    }

    private double keywordBonus(DocumentSearchResult r, List<String> keywords) {
        double bonus = 0;
        for (String k : keywords) {
            if (r.section().contains(k)) {
                bonus += SECTION_BONUS;
            }
            if (r.content().contains(k)) {
                bonus += CONTENT_BONUS;
            }
        }
        return bonus;
    }

    /**
     * 질문에서 핵심 단어 뽑기 (형태소 분석기 없이 간단하게)
     *  "반려할 수 있는 경우" → [반려]
     *  "도로 파손 신고는 긴급도를" → [도로, 파손, 신고, 긴급도]
     * 3글자 이상이면 끝 글자(조사·어미일 가능성)를 떼어 낸다.
     */
    static List<String> keywords(String query) {
        return Arrays.stream(query.replaceAll("[^가-힣A-Za-z0-9 ]", " ").split("\\s+"))
                .filter(w -> w.length() >= 2 && !STOP_WORDS.contains(w))
                .map(w -> w.length() >= 3 ? w.substring(0, w.length() - 1) : w)
                .filter(w -> !STOP_WORDS.contains(w))
                .distinct()
                .toList();
    }
}
