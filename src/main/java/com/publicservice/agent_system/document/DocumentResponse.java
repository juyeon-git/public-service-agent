package com.publicservice.agent_system.document;

import java.time.LocalDateTime;

public record DocumentResponse(Long id, String fileName, String title, int chunkCount, LocalDateTime updatedAt) {
}
