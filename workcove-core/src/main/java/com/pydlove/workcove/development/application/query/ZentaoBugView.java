package com.pydlove.workcove.development.application.query;

import com.pydlove.workcove.development.domain.model.ZentaoBug;

import java.time.Instant;

public record ZentaoBugView(
        long id,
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
        Instant lastSyncedAt
) {
    public static ZentaoBugView from(ZentaoBug bug) {
        return new ZentaoBugView(
                bug.id(),
                bug.remoteId(),
                bug.projectId(),
                bug.projectName(),
                bug.productId(),
                bug.productName(),
                bug.title(),
                bug.severity(),
                bug.priority(),
                bug.status(),
                bug.confirmed(),
                bug.steps(),
                bug.openedBy(),
                bug.openedDate(),
                bug.assignedTo(),
                bug.resolvedBy(),
                bug.active(),
                bug.localDeleted(),
                bug.platformStatus(),
                bug.verificationStatus(),
                bug.verificationVerdict(),
                bug.verificationCompletedAt(),
                bug.resolution(),
                bug.solutionText(),
                bug.reasonText(),
                bug.solutionCommentAt(),
                bug.verificationCommentAt(),
                bug.resolutionAt(),
                bug.lastSyncedAt());
    }
}
