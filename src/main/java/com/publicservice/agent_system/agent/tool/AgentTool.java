package com.publicservice.agent_system.agent.tool;

import com.publicservice.agent_system.agent.AgentChatResponse;
import com.publicservice.agent_system.agent.openai.OpenAiDto;

import java.util.List;
import java.util.Map;

/**
 * AI가 사용할 수 있는 도구 하나.
 * AI는 SQL을 직접 실행하지 못하고, 여기에 등록된 "읽기 전용" 도구만 고를 수 있다.
 * 새 도구는 이 인터페이스를 구현한 @Component만 만들면 자동으로 등록된다.
 */
public interface AgentTool {

    /** 도구 이름 (AI가 이 이름으로 호출) */
    String name();

    /** 언제 쓰는 도구인지 AI에게 알려주는 설명 */
    String description();

    /** 입력값 형식 (JSON Schema) */
    Map<String, Object> parameters();

    /** 실제 실행. 반환값은 JSON으로 바뀌어 AI에게 전달된다 */
    Object execute(Map<String, Object> args);

    /** 실행 결과 중 화면에 "출처"로 보여줄 문서가 있으면 꺼낸다 (문서 검색 도구만 사용) */
    default List<AgentChatResponse.Source> extractSources(Object result) {
        return List.of();
    }

    default OpenAiDto.Tool toDefinition() {
        return new OpenAiDto.Tool("function",
                new OpenAiDto.FunctionDefinition(name(), description(), parameters()));
    }
}
