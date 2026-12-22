package com.publicservice.agent_system.document;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("하이브리드 검색의 핵심 단어 추출")
class DocumentSearchKeywordTest {

    @Test
    @DisplayName("불용어(어떤, 수, 있는, 경우)를 빼고 끝 글자(조사)를 떼어 핵심 단어만 남긴다")
    void extractKeywords() {
        assertEquals(List.of("반려"), DocumentSearchService.keywords("반려할 수 있는 경우"));
        assertEquals(List.of("민원", "반려"), DocumentSearchService.keywords("민원은 어떤 경우에 반려할 수 있어?"));
    }

    @Test
    @DisplayName("문장부호는 무시하고, 같은 단어는 한 번만 남긴다")
    void ignorePunctuationAndDuplicates() {
        List<String> keywords = DocumentSearchService.keywords("긴급도? 긴급도를!! 도로");

        assertTrue(keywords.contains("긴급도"));
        assertTrue(keywords.contains("도로"));
        assertEquals(keywords.stream().distinct().count(), keywords.size());
    }
}
