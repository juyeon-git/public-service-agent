package com.publicservice.agent_system.agent.openai;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;

import java.util.List;
import java.util.Map;

/** OpenAI Chat Completions API 요청/응답 형식 (필요한 필드만) */
public final class OpenAiDto {

    private OpenAiDto() {
    }

    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record ChatRequest(String model, List<Message> messages, List<Tool> tools) {
    }

    /** 대화 메시지. role: system(지침) / user(사용자) / assistant(AI) / tool(도구 실행 결과) */
    @JsonInclude(JsonInclude.Include.NON_NULL)
    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Message(
            String role,
            String content,
            @JsonProperty("tool_calls") List<ToolCall> toolCalls,     // AI가 "이 도구를 실행해 줘"라고 요청할 때
            @JsonProperty("tool_call_id") String toolCallId           // 도구 결과가 어느 요청에 대한 것인지
    ) {
        public static Message system(String content) {
            return new Message("system", content, null, null);
        }

        public static Message user(String content) {
            return new Message("user", content, null, null);
        }

        public static Message assistant(String content) {
            return new Message("assistant", content, null, null);
        }

        public static Message tool(String toolCallId, String content) {
            return new Message("tool", content, null, toolCallId);
        }

        public boolean hasToolCalls() {
            return toolCalls != null && !toolCalls.isEmpty();
        }
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record ToolCall(String id, String type, FunctionCall function) {
    }

    /** arguments: AI가 만든 JSON 문자열 (예: {"group_by":"department"}) */
    @JsonIgnoreProperties(ignoreUnknown = true)
    public record FunctionCall(String name, String arguments) {
    }

    /** AI에게 알려주는 도구 설명서 */
    public record Tool(String type, FunctionDefinition function) {
    }

    public record FunctionDefinition(String name, String description, Map<String, Object> parameters) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record ChatResponse(List<Choice> choices) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Choice(Message message, @JsonProperty("finish_reason") String finishReason) {
    }
}
