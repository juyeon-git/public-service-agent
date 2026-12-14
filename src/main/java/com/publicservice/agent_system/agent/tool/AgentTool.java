package com.publicservice.agent_system.agent.tool;

import com.publicservice.agent_system.agent.openai.OpenAiDto;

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

    default OpenAiDto.Tool toDefinition() {
        return new OpenAiDto.Tool("function",
                new OpenAiDto.FunctionDefinition(name(), description(), parameters()));
    }
}
