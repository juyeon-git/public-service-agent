package com.publicservice.agent_system.agent.tool;

import com.publicservice.agent_system.agent.AgentChatResponse;
import com.publicservice.agent_system.document.DocumentSearchResult;
import com.publicservice.agent_system.document.DocumentSearchService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;

/** RAG의 R(Retrieval, 검색): 질문과 의미가 가까운 업무 문서 조각을 찾아 AI에게 넘긴다 */
@Component
@RequiredArgsConstructor
public class SearchDocumentsTool implements AgentTool {

    private static final int TOP_K = 4;

    private final DocumentSearchService searchService;

    /** AI에게 넘기는 결과 형식 */
    public record Result(String query, List<DocumentSearchResult> results) {
    }

    @Override
    public String name() {
        return "search_documents";
    }

    @Override
    public String description() {
        return "업무 처리 기준·절차·규정이 담긴 업무 문서(지침)에서 질문과 관련된 내용을 검색한다. "
                + "처리기한 산정, 담당자 배정, 반려 기준, 업무 유형별 처리 절차, 개인정보 처리 같은 질문에 사용한다. "
                + "각 결과의 title(문서 제목)과 section(소제목)을 출처로 사용한다.";
    }

    @Override
    public Map<String, Object> parameters() {
        return Map.of(
                "type", "object",
                "properties", Map.of(
                        "query", Map.of("type", "string", "description", "검색할 내용 (예: 도로 파손 신고 긴급도 기준)")),
                "required", List.of("query"));
    }

    @Override
    public Object execute(Map<String, Object> args) {
        String query = ToolArgs.optionalString(args, "query");
        return new Result(query, searchService.search(query, TOP_K));
    }

    @Override
    public List<AgentChatResponse.Source> extractSources(Object result) {
        if (!(result instanceof Result r)) {
            return List.of();
        }
        return r.results().stream()
                .map(d -> new AgentChatResponse.Source(d.title(), d.section(), d.content(),
                        Math.round(d.similarity() * 1000) / 1000.0))
                .toList();
    }
}
