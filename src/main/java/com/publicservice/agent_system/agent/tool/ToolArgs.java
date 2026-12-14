package com.publicservice.agent_system.agent.tool;

import com.publicservice.agent_system.global.exception.BadRequestException;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.Map;

/** AI가 보낸 입력값을 검증하며 꺼내는 도우미. AI 입력도 사용자 입력처럼 믿지 않는다 */
final class ToolArgs {

    private ToolArgs() {
    }

    static String optionalString(Map<String, Object> args, String key) {
        Object value = args.get(key);
        if (value == null || value.toString().isBlank()) {
            return null;
        }
        return value.toString().trim();
    }

    static LocalDate optionalDate(Map<String, Object> args, String key) {
        String value = optionalString(args, key);
        if (value == null) {
            return null;
        }
        try {
            return LocalDate.parse(value);
        } catch (DateTimeParseException e) {
            throw new BadRequestException("INVALID_TOOL_ARGUMENT", key + "는 YYYY-MM-DD 형식이어야 합니다: " + value);
        }
    }

    static Long requiredLong(Map<String, Object> args, String key) {
        Object value = args.get(key);
        if (value == null) {
            throw new BadRequestException("INVALID_TOOL_ARGUMENT", key + " 값이 필요합니다.");
        }
        try {
            return Long.valueOf(value.toString().replaceAll("\\.0+$", ""));
        } catch (NumberFormatException e) {
            throw new BadRequestException("INVALID_TOOL_ARGUMENT", key + "는 숫자여야 합니다: " + value);
        }
    }

    static int optionalInt(Map<String, Object> args, String key, int defaultValue, int min, int max) {
        Object value = args.get(key);
        if (value == null) {
            return defaultValue;
        }
        try {
            int n = Integer.parseInt(value.toString().replaceAll("\\.0+$", ""));
            return Math.max(min, Math.min(max, n));          // 허용 범위로 자른다
        } catch (NumberFormatException e) {
            return defaultValue;
        }
    }
}
