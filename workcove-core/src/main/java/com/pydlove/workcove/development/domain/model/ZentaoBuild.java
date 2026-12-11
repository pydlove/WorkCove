package com.pydlove.workcove.development.domain.model;

import java.time.Instant;
import java.util.List;

public record ZentaoBuild(
        Long id,
        long ownerId,
        String workspaceId,
        String remoteId,
        String projectId,
        String projectName,
        String productId,
        String productName,
        String executionId,
        String name,
        String status,
        String builder,
        String buildDate,
        String description,
        String scmRevision,
        List<String> bugIds,
        Instant lastSyncedAt,
        Instant createdAt,
        Instant updatedAt) {
}
