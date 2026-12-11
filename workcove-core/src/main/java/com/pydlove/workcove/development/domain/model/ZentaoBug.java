package com.pydlove.workcove.development.domain.model;

import java.time.Instant;

public record ZentaoBug(
        Long id,
        long ownerId,
        String workspaceId,
        String remoteId,
        String projectId,
        String projectName,
        String productId,
        String productName,
        String title,
        String severity,
        String priority,
        String status,
        boolean confirmed,
        String steps,
        String openedBy,
        String openedDate,
        String assignedTo,
        String resolvedBy,
        boolean active,
        boolean localDeleted,
        String platformStatus,
        String verificationStatus,
        String verificationVerdict,
        Instant verificationCompletedAt,
        String resolution,
        String solutionText,
        String reasonText,
        Instant solutionCommentAt,
        Instant verificationCommentAt,
        Instant resolutionAt,
        Instant lastSyncedAt,
        Instant createdAt,
        Instant updatedAt
) {
}
