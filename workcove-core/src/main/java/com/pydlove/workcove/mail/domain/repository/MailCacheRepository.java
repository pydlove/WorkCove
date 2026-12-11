package com.pydlove.workcove.mail.domain.repository;

import com.pydlove.workcove.mail.domain.model.MailFolder;
import com.pydlove.workcove.mail.domain.model.MailExportedMessage;
import com.pydlove.workcove.mail.domain.model.MailMessageDetail;
import com.pydlove.workcove.mail.domain.model.MailMessagePage;
import com.pydlove.workcove.mail.domain.model.MailMessageSummary;
import com.pydlove.workcove.mail.domain.model.MailOutgoingMessage;
import com.pydlove.workcove.mail.domain.model.MailRemoteOperation;
import com.pydlove.workcove.mail.domain.model.MailRemoteOperationStatus;
import com.pydlove.workcove.mail.domain.model.MailSyncMessage;
import com.pydlove.workcove.mail.domain.model.MailSearchResult;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

public interface MailCacheRepository {

    List<MailFolder> findFolders(
            long ownerId,
            String workspaceId,
            long accountId);

    void replaceFolders(
            long ownerId,
            String workspaceId,
            long accountId,
            List<MailFolder> folders,
            Instant syncedAt);

    MailMessagePage findMessages(
            long ownerId,
            String workspaceId,
            long accountId,
            String folderPath,
            boolean flagged,
            int limit,
            int offset);

    List<MailSearchResult> searchMessages(
            long ownerId,
            String workspaceId,
            String query,
            int limit);

    Optional<MailMessageDetail> findMessage(
            long ownerId,
            String workspaceId,
            long accountId,
            String folderPath,
            String uid);

    void updateMessageDetail(
            long ownerId,
            String workspaceId,
            long accountId,
            String folderPath,
            MailMessageDetail detail,
            Instant syncedAt);

    void updateMessagePreview(
            long ownerId,
            String workspaceId,
            long accountId,
            MailMessageSummary summary,
            Instant syncedAt);

    void replaceMessages(
            long ownerId,
            String workspaceId,
            long accountId,
            String folderPath,
            List<MailSyncMessage> messages,
            Instant syncedAt);

    void setStarred(
            long ownerId,
            String workspaceId,
            long accountId,
            String folderPath,
            String uid,
            boolean starred);

    void setSeen(
            long ownerId,
            String workspaceId,
            long accountId,
            String folderPath,
            String uid,
            boolean seen);

    void markAllSeen(
            long ownerId,
            String workspaceId,
            long accountId,
            String folderPath);

    void deleteMessage(
            long ownerId,
            String workspaceId,
            long accountId,
            String folderPath,
            String uid);

    void setStarredAndScheduleRemoteOperation(
            long ownerId,
            String workspaceId,
            long accountId,
            String folderPath,
            String uid,
            boolean starred,
            Instant now);

    void setSeenAndScheduleRemoteOperation(
            long ownerId,
            String workspaceId,
            long accountId,
            String folderPath,
            String uid,
            boolean seen,
            Instant now);

    void markAllSeenAndScheduleRemoteOperation(
            long ownerId,
            String workspaceId,
            long accountId,
            String folderPath,
            Instant now);

    void moveMessageAndScheduleRemoteOperation(
            long ownerId,
            String workspaceId,
            long accountId,
            String folderPath,
            String uid,
            String messageId,
            String targetFolderPath,
            Instant now);

    MailFolder createFolderAndScheduleRemoteOperation(
            long ownerId,
            String workspaceId,
            long accountId,
            String name,
            Instant now);

    void scheduleSendOperation(
            long ownerId,
            String workspaceId,
            long accountId,
            MailOutgoingMessage message,
            Instant now);

    void scheduleReplyOperation(
            long ownerId,
            String workspaceId,
            long accountId,
            String folderPath,
            String uid,
            String messageId,
            String body,
            Instant now);

    void scheduleFetchDetailOperation(
            long ownerId,
            String workspaceId,
            long accountId,
            String folderPath,
            String uid,
            String messageId,
            Instant now);

    long scheduleFolderSyncOperation(
            long ownerId,
            String workspaceId,
            long accountId,
            String folderPath,
            boolean flagged,
            Instant now);

    long scheduleExportOperation(
            long ownerId,
            String workspaceId,
            long accountId,
            String folderPath,
            String uid,
            String messageId,
            Instant now);

    Optional<MailRemoteOperationStatus> findRemoteOperationStatus(
            long ownerId,
            String workspaceId,
            long accountId,
            long operationId);

    List<MailRemoteOperationStatus> findRemoteOperations(
            long ownerId,
            String workspaceId,
            long accountId,
            int limit);

    boolean retryRemoteOperation(
            long ownerId,
            String workspaceId,
            long accountId,
            long operationId,
            Instant now);

    void storeExportResult(
            long operationId,
            MailExportedMessage exported,
            Instant now);

    Optional<MailExportedMessage> findExportResult(
            long ownerId,
            String workspaceId,
            long accountId,
            long operationId);

    List<MailRemoteOperation> findDueRemoteOperations(
            Instant now,
            int limit);

    boolean claimRemoteOperation(
            long operationId,
            Instant now);

    void markRemoteOperationSucceeded(
            long operationId,
            Instant now);

    void markRemoteOperationFailed(
            long operationId,
            String error,
            Instant nextAttemptAt,
            boolean terminal,
            Instant now);
}
