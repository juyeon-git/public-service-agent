package com.publicservice.agent_system.document;

import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/documents")
@RequiredArgsConstructor
public class DocumentController {

    private final DocumentStore store;
    private final DocumentIndexService indexService;
    private final DocumentSearchService searchService;

    /** 색인된 업무 문서 목록 */
    @GetMapping
    public List<DocumentResponse> getDocuments() {
        return store.findAll();
    }

    /** 문서 다시 색인 (관리자만, SecurityConfig에서 제한) */
    @PostMapping("/reindex")
    public ReindexResult reindex() {
        return indexService.reindex();
    }

    /** 검색 테스트: GET /api/documents/search?q=반려 기준&size=4 */
    @GetMapping("/search")
    public List<DocumentSearchResult> search(@RequestParam(required = false) String q,
                                             @RequestParam(defaultValue = "4") int size) {
        return searchService.search(q, size);
    }
}
