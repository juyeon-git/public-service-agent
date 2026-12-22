package com.publicservice.agent_system.agent.openai;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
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
import java.util.Comparator;
import java.util.List;

/**
 * 임베딩 API 호출: 글 → 숫자 배열(벡터).
 * 뜻이 비슷한 글일수록 벡터끼리의 거리가 가깝다 → 단어가 달라도 의미로 검색할 수 있다.
 */
@Slf4j
@Component
public class EmbeddingClient {

    public record EmbeddingRequest(String model, List<String> input) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record EmbeddingResponse(List<EmbeddingData> data) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record EmbeddingData(int index, List<Double> embedding) {
    }

    private final RestClient restClient;
    private final String apiKey;
    private final String model;

    public EmbeddingClient(@Value("${llm.api-key:}") String apiKey,
                           @Value("${llm.embedding-model}") String model,
                           @Value("${llm.base-url}") String baseUrl) {
        SimpleClientHttpRequestFactory requestFactory = new SimpleClientHttpRequestFactory();
        requestFactory.setConnectTimeout(Duration.ofSeconds(5));
        requestFactory.setReadTimeout(Duration.ofSeconds(120));
        this.restClient = RestClient.builder().baseUrl(baseUrl).requestFactory(requestFactory).build();
        this.apiKey = apiKey;
        this.model = model;
    }

    /** 여러 글을 한 번에 벡터로 바꾼다 (입력 순서대로 반환) */
    public List<float[]> embed(List<String> texts) {
        try {
            EmbeddingResponse response = restClient.post()
                    .uri("/embeddings")
                    .headers(h -> {
                        if (apiKey != null && !apiKey.isBlank()) {
                            h.set(HttpHeaders.AUTHORIZATION, "Bearer " + apiKey);
                        }
                    })
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(new EmbeddingRequest(model, texts))
                    .retrieve()
                    .body(EmbeddingResponse.class);

            if (response == null || response.data() == null || response.data().size() != texts.size()) {
                throw new ExternalApiException("EMBEDDING_EMPTY_RESPONSE", "임베딩 응답이 올바르지 않습니다.");
            }
            return response.data().stream()
                    .sorted(Comparator.comparingInt(EmbeddingData::index))
                    .map(d -> toFloatArray(d.embedding()))
                    .toList();

        } catch (RestClientResponseException e) {
            log.error("임베딩 API 오류: status={}, body={}", e.getStatusCode().value(), e.getResponseBodyAsString());
            throw new ExternalApiException("EMBEDDING_API_ERROR",
                    e.getStatusCode().value() == 404
                            ? "임베딩 모델을 찾을 수 없습니다. 'ollama pull " + model + "'로 설치했는지 확인하세요."
                            : "임베딩 API 호출에 실패했습니다. status=" + e.getStatusCode().value());
        } catch (ResourceAccessException e) {
            log.error("임베딩 API 연결 실패: {}", e.getMessage());
            throw new ExternalApiException("EMBEDDING_TIMEOUT", "임베딩 서비스에 연결할 수 없습니다. (Ollama 실행 여부 확인)");
        }
    }

    private static float[] toFloatArray(List<Double> values) {
        float[] result = new float[values.size()];
        for (int i = 0; i < result.length; i++) {
            result[i] = values.get(i).floatValue();
        }
        return result;
    }
}
