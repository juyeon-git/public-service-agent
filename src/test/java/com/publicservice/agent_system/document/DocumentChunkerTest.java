package com.publicservice.agent_system.document;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("문서 조각 나누기 (RAG 색인)")
class DocumentChunkerTest {

    private final DocumentChunker chunker = new DocumentChunker();

    @Test
    @DisplayName("# 제목은 문서 제목, ## 소제목마다 조각이 나뉘고, ※ 안내 문구는 제외된다")
    void splitBySection() {
        String md = """
                # 민원 처리 공통 기준

                ※ 이 문서는 가상의 업무 지침입니다.

                ## 반려 기준

                중복 민원은 반려한다.

                ## 개인정보 보호

                연락처는 마스킹한다.
                """;

        DocumentChunker.ParsedDocument doc = chunker.parse("01-common.md", md);

        assertEquals("민원 처리 공통 기준", doc.title());
        assertEquals(2, doc.chunks().size());                        // 안내 문구만 있는 "개요"는 빈 조각이라 제외
        assertEquals("반려 기준", doc.chunks().get(0).section());
        assertEquals("중복 민원은 반려한다.", doc.chunks().get(0).content());
        assertEquals("개인정보 보호", doc.chunks().get(1).section());
        assertEquals(1, doc.chunks().get(1).index());
    }

    @Test
    @DisplayName("소제목 하나가 너무 길면 문단 단위로 나누고, 각 조각은 최대 길이를 넘지 않는다")
    void splitLongSectionByParagraph() {
        String paragraph = "가".repeat(400);
        String body = paragraph + "\n\n" + paragraph + "\n\n" + paragraph;

        List<String> pieces = chunker.split(body);

        assertEquals(3, pieces.size());
        pieces.forEach(p -> assertTrue(p.length() <= DocumentChunker.MAX_CHUNK_LENGTH));
    }

    @Test
    @DisplayName("문단 하나가 너무 길면 앞뒤를 겹쳐서 자른다 (뜻이 끊기는 것을 줄이기 위해)")
    void splitLongParagraphWithOverlap() {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < 1000; i++) {
            sb.append((char) ('가' + i));                            // 위치마다 다른 글자
        }
        String longParagraph = sb.toString();

        List<String> pieces = chunker.split(longParagraph);

        assertTrue(pieces.size() >= 2);
        String first = pieces.get(0);
        String second = pieces.get(1);
        String overlap = first.substring(first.length() - DocumentChunker.OVERLAP);
        assertTrue(second.startsWith(overlap), "두 번째 조각은 첫 조각의 끝부분과 겹쳐야 한다");
        assertTrue(pieces.get(pieces.size() - 1).endsWith(longParagraph.substring(longParagraph.length() - 10)),
                "마지막 조각에 문단의 끝이 포함되어야 한다");
    }

    @Test
    @DisplayName("내용이 없는 소제목은 조각을 만들지 않는다")
    void skipEmptySection() {
        DocumentChunker.ParsedDocument doc = chunker.parse("x.md", "# 제목\n\n## 빈 소제목\n\n## 내용 있음\n\n본문");

        assertEquals(1, doc.chunks().size());
        assertEquals("내용 있음", doc.chunks().get(0).section());
    }
}
