package com.publicservice.agent_system.document;

import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;

/**
 * 마크다운 문서를 검색하기 좋은 크기의 조각(chunk)으로 나눈다.
 *  - "## 소제목" 단위로 먼저 나누고 (출처를 "문서 > 소제목"으로 보여주기 위해)
 *  - 한 소제목이 너무 길면 문단 단위로 다시 나눈다
 *  - 문단 하나가 너무 길면 앞뒤를 조금 겹쳐서(overlap) 자른다 → 문장이 잘려 뜻이 끊기는 것을 줄임
 */
@Component
public class DocumentChunker {

    static final int MAX_CHUNK_LENGTH = 600;     // 조각 최대 글자 수
    static final int OVERLAP = 100;              // 긴 문단을 자를 때 겹치는 글자 수
    private static final String INTRO_SECTION = "개요";

    public record Chunk(int index, String section, String content) {
    }

    public record ParsedDocument(String title, List<Chunk> chunks) {
    }

    public ParsedDocument parse(String fileName, String markdown) {
        String title = fileName;
        String section = INTRO_SECTION;
        StringBuilder body = new StringBuilder();
        List<String[]> sections = new ArrayList<>();          // [소제목, 본문]

        for (String rawLine : markdown.split("\\R")) {
            String line = rawLine.stripTrailing();
            if (line.startsWith("# ")) {
                title = line.substring(2).trim();
            } else if (line.startsWith("## ")) {
                sections.add(new String[]{section, body.toString()});
                section = line.substring(3).trim();
                body = new StringBuilder();
            } else if (!line.startsWith("※")) {             // "가상 문서" 안내 문구는 검색 대상에서 제외
                body.append(line).append('\n');
            }
        }
        sections.add(new String[]{section, body.toString()});

        List<Chunk> chunks = new ArrayList<>();
        for (String[] s : sections) {
            for (String piece : split(s[1])) {
                chunks.add(new Chunk(chunks.size(), s[0], piece));
            }
        }
        return new ParsedDocument(title, chunks);
    }

    List<String> split(String text) {
        String trimmed = text.trim();
        if (trimmed.isEmpty()) {
            return List.of();
        }
        if (trimmed.length() <= MAX_CHUNK_LENGTH) {
            return List.of(trimmed);
        }

        List<String> result = new ArrayList<>();
        StringBuilder current = new StringBuilder();
        for (String paragraph : trimmed.split("\\n\\s*\\n")) {
            String p = paragraph.trim();
            if (p.isEmpty()) {
                continue;
            }
            if (!current.isEmpty() && current.length() + p.length() + 2 > MAX_CHUNK_LENGTH) {
                result.add(current.toString());
                current = new StringBuilder();
            }
            if (p.length() > MAX_CHUNK_LENGTH) {                 // 문단 하나가 너무 김 → 겹쳐서 자르기
                if (!current.isEmpty()) {
                    result.add(current.toString());
                    current = new StringBuilder();
                }
                for (int start = 0; start < p.length(); start += MAX_CHUNK_LENGTH - OVERLAP) {
                    result.add(p.substring(start, Math.min(p.length(), start + MAX_CHUNK_LENGTH)));
                    if (start + MAX_CHUNK_LENGTH >= p.length()) {
                        break;
                    }
                }
                continue;
            }
            if (!current.isEmpty()) {
                current.append("\n\n");
            }
            current.append(p);
        }
        if (!current.isEmpty()) {
            result.add(current.toString());
        }
        return result;
    }
}
