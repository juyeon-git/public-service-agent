package com.publicservice.agent_system.document;

/** 색인 결과: 새로 색인한 문서 수, 바뀌지 않아 건너뛴 문서 수, 파일이 없어져 지운 문서 수, 새로 만든 조각 수 */
public record ReindexResult(int indexed, int skipped, int removed, int chunks) {
}
