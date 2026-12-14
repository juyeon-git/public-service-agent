package com.publicservice.agent_system.global.exception;

import lombok.Getter;

/** 외부 API(OpenAI 등) 호출 실패 → 502 Bad Gateway */
@Getter
public class ExternalApiException extends RuntimeException {

    private final String code;

    public ExternalApiException(String code, String message) {
        super(message);
        this.code = code;
    }
}
