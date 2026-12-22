package com.publicservice.agent_system.document;

import com.publicservice.agent_system.agent.openai.EmbeddingClient;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.core.io.Resource;
import org.springframework.core.io.support.PathMatchingResourcePatternResolver;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;

/**
 * 색인(indexing): 문서 파일 → 조각 나누기 → 임베딩 → DB 저장.
 * 내용이 바뀌지 않은 문서는 해시값으로 알아내서 건너뛴다 (임베딩은 시간이 걸리므로).
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class DocumentIndexService {

    private static final String DOCUMENT_LOCATION = "classpath:docs/*.md";

    private final DocumentChunker chunker;
    private final EmbeddingClient embeddingClient;
    private final DocumentStore store;

    public ReindexResult reindex() {
        Resource[] resources;
        try {
            resources = new PathMatchingResourcePatternResolver().getResources(DOCUMENT_LOCATION);
        } catch (IOException e) {
            throw new UncheckedIOException("업무 문서 폴더를 읽을 수 없습니다.", e);
        }

        int indexed = 0;
        int skipped = 0;
        int chunkCount = 0;
        List<String> fileNames = new ArrayList<>();

        for (Resource resource : resources) {
            String fileName = resource.getFilename();
            String text = read(resource);
            String hash = sha256(text);
            fileNames.add(fileName);

            if (store.findHash(fileName).filter(hash::equals).isPresent()) {
                skipped++;
                continue;
            }

            DocumentChunker.ParsedDocument parsed = chunker.parse(fileName, text);
            // 임베딩할 때는 "문서 제목 > 소제목"을 앞에 붙인다 → 조각만 봐서는 모르는 맥락을 보충
            List<String> embedTexts = parsed.chunks().stream()
                    .map(c -> parsed.title() + " > " + c.section() + "\n" + c.content())
                    .toList();
            List<float[]> vectors = embeddingClient.embed(embedTexts);   // 오래 걸리는 작업은 트랜잭션 밖에서
            store.save(fileName, parsed.title(), hash, parsed.chunks(), vectors);

            indexed++;
            chunkCount += parsed.chunks().size();
            log.info("문서 색인: file={}, title={}, chunks={}", fileName, parsed.title(), parsed.chunks().size());
        }

        int removed = store.deleteExcept(fileNames);
        return new ReindexResult(indexed, skipped, removed, chunkCount);
    }

    /** 서버가 켜졌을 때 색인된 문서가 하나도 없으면 자동으로 색인 (실패해도 서버는 정상 동작) */
    @EventListener(ApplicationReadyEvent.class)
    public void indexOnStartup() {
        try {
            if (store.count() > 0) {
                return;
            }
            ReindexResult result = reindex();
            log.info("시작 시 문서 색인 완료: {}", result);
        } catch (RuntimeException e) {
            log.warn("시작 시 문서 색인 실패 (DB 테이블, Ollama 실행, 임베딩 모델 설치 확인): {}", e.getMessage());
        }
    }

    private static String read(Resource resource) {
        try {
            return resource.getContentAsString(StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new UncheckedIOException("문서를 읽을 수 없습니다: " + resource.getFilename(), e);
        }
    }

    private static String sha256(String text) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(text.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
