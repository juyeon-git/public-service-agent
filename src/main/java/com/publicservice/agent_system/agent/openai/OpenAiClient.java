package com.publicservice.agent_system.agent.openai;

import com.publicservice.agent_system.agent.openai.OpenAiDto.ChatRequest;
import com.publicservice.agent_system.agent.openai.OpenAiDto.ChatResponse;
import com.publicservice.agent_system.agent.openai.OpenAiDto.Message;
import com.publicservice.agent_system.agent.openai.OpenAiDto.Tool;
import com.publicservice.agent_system.global.exception.ExternalApiException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;

import java.time.Duration;
import java.util.List;

/**
 * LLM API를 HTTP로 직접 호출하는 클래스 (외부 라이브러리 없이 Spring RestClient 사용).
 * OpenAI의 Chat Completions 형식을 쓰며, 같은 형식을 지원하는 Ollama(로컬 LLM)도 주소만 바꿔 사용한다.
 */
@Slf4j
@Component
public class OpenAiClient {

    private final RestClient restClient;
    private final String apiKey;
    private final String model;

    public OpenAiClient(@Value("${llm.api-key:}") String apiKey,
                        @Value("${llm.model}") String model,
                        @Value("${llm.base-url}") String baseUrl) {
        SimpleClientHttpRequestFactory requestFactory = new SimpleClientHttpRequestFactory();
        requestFactory.setConnectTimeout(Duration.ofSeconds(5));     // 연결 대기 최대 5초
        requestFactory.setReadTimeout(Duration.ofSeconds(120));      // 응답 대기 최대 120초 (로컬 LLM은 느릴 수 있음)

        this.restClient = RestClient.builder()
                .baseUrl(baseUrl)
                .requestFactory(requestFactory)
                .build();
        this.apiKey = apiKey;
        this.model = model;
    }

    /** 대화 + 사용할 수 있는 도구 목록을 보내고, AI의 다음 메시지(답변 또는 도구 실행 요청)를 받는다 */
    public Message chat(List<Message> messages, List<Tool> tools) {
        try {
            ChatResponse response = restClient.post()
                    .uri("/chat/completions")
                    .headers(h -> {
                        if (apiKey != null && !apiKey.isBlank()) {
                            h.set(HttpHeaders.AUTHORIZATION, "Bearer " + apiKey);   // OpenAI만 키 필요, Ollama는 불필요
                        }
                    })
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(new ChatRequest(model, messages, tools))
                    .retrieve()
                    .body(ChatResponse.class);

            if (response == null || response.choices() == null || response.choices().isEmpty()) {
                throw new ExternalApiException("AI_EMPTY_RESPONSE", "AI 응답이 비어 있습니다.");
            }
            return response.choices().get(0).message();

        } catch (RestClientResponseException e) {
            int status = e.getStatusCode().value();
            log.error("LLM API 오류: status={}, body={}", status, e.getResponseBodyAsString());
            String message = switch (status) {
                case 401 -> "LLM API 키가 올바르지 않습니다. (LLM_API_KEY)";
                case 404 -> "모델을 찾을 수 없습니다. LLM_MODEL 값이나 모델 설치 여부를 확인하세요. (현재: " + model + ")";
                case 429 -> "LLM 사용 한도(크레딧)를 초과했거나 요청이 너무 많습니다.";
                default -> "AI 서비스 호출에 실패했습니다. status=" + status;
            };
            throw new ExternalApiException("AI_API_ERROR", message);

        } catch (ResourceAccessException e) {
            log.error("LLM API 연결 실패: {}", e.getMessage());
            throw new ExternalApiException("AI_TIMEOUT", "AI 서비스에 연결할 수 없거나 응답이 너무 늦습니다. (Ollama 실행 여부 확인)");
        }
    }
}
