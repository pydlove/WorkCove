package com.pydlove.workcove.mail.infrastructure.persistence;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.pydlove.workcove.mail.domain.model.MailAttachment;
import com.pydlove.workcove.mail.domain.model.MailExportedMessage;
import com.pydlove.workcove.mail.domain.model.MailFolder;
import com.pydlove.workcove.mail.domain.model.MailFolderRole;
import com.pydlove.workcove.mail.domain.model.MailMessageDetail;
import com.pydlove.workcove.mail.domain.model.MailMessagePage;
import com.pydlove.workcove.mail.domain.model.MailMessageSummary;
import com.pydlove.workcove.mail.domain.model.MailOutgoingMessage;
import com.pydlove.workcove.mail.domain.model.MailRecipient;
import com.pydlove.workcove.mail.domain.model.MailRemoteOperation;
import com.pydlove.workcove.mail.domain.model.MailRemoteOperationStatus;
import com.pydlove.workcove.mail.domain.model.MailRemoteOperationType;
import com.pydlove.workcove.mail.domain.model.MailSearchResult;
import com.pydlove.workcove.mail.domain.model.MailSyncMessage;
import com.pydlove.workcove.mail.domain.repository.MailCacheRepository;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

@Repository
public class JdbcMailCacheRepository implements MailCacheRepository {

    private static final TypeReference<List<MailRecipient>> RECIPIENTS_TYPE =
            new TypeReference<>() {
            };
    private static final TypeReference<List<MailAttachment>> ATTACHMENTS_TYPE =
            new TypeReference<>() {
            };

    private final JdbcTemplate jdbc;
    private final ObjectMapper objectMapper;

    public JdbcMailCacheRepository(
            JdbcTemplate jdbc,
            ObjectMapper objectMapper) {
        this.jdbc = jdbc;
        this.objectMapper = objectMapper;
    }

    @Override
    public List<MailFolder> findFolders(
            long ownerId,
            String workspaceId,
            long accountId) {
        return jdbc.query(
                """
                SELECT name, path, `role`, unread_count, total_count
                FROM mail_folder
                WHERE owner_id = ? AND workspace_id = ? AND account_id = ?
                ORDER BY CASE `role`
                    WHEN 'INBOX' THEN 0
                    WHEN 'FLAGGED' THEN 1
                    WHEN 'SENT' THEN 2
                    WHEN 'DRAFTS' THEN 3
                    WHEN 'TRASH' THEN 4
                    WHEN 'JUNK' THEN 5
                    ELSE 6
                END, name
                """,
                (result, row) -> new MailFolder(
                        result.getString("name"),
                        result.getString("path"),
                        MailFolderRole.valueOf(result.getString("role")),
                        result.getInt("unread_count"),
                        result.getInt("total_count")),
                ownerId,
                workspaceId,
                accountId);
    }

    @Override
    @Transactional
    public void replaceFolders(
            long ownerId,
            String workspaceId,
            long accountId,
            List<MailFolder> folders,
            Instant syncedAt) {
        Map<String, PendingFolderAdjustment> pendingAdjustments =
                findPendingFolderAdjustments(
                        ownerId,
                        workspaceId,
                        accountId);
        Map<String, Integer> localUnreadCounts =
                pendingAdjustments.values().stream()
                        .anyMatch(PendingFolderAdjustment::useLocalUnread)
                        ? findLocalUnreadCounts(
                                ownerId,
                                workspaceId,
                                accountId)
                        : Map.of();
        jdbc.batchUpdate(
                """
                INSERT INTO mail_folder (
                    owner_id, workspace_id, account_id, name, path, `role`,
                    unread_count, total_count, synced_at
                )
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)
                ON DUPLICATE KEY UPDATE
                    name = VALUES(name),
                    `role` = VALUES(`role`),
                    unread_count = VALUES(unread_count),
                    total_count = VALUES(total_count),
                    synced_at = VALUES(synced_at)
                """,
                folders.stream()
                        .map((folder) -> {
                            PendingFolderAdjustment pending =
                                    pendingAdjustments.get(folder.path());
                            int totalCount = Math.max(
                                    0,
                                    folder.totalCount()
                                            + (pending == null
                                            ? 0
                                            : pending.totalDelta()));
                            int unreadCount = pending != null
                                    && pending.useLocalUnread()
                                    ? localUnreadCounts.getOrDefault(
                                            folder.path(),
                                            0)
                                    : Math.max(
                                            0,
                                            folder.unreadCount()
                                                    + (pending == null
                                                    ? 0
                                                    : pending.unreadDelta()));
                            return new Object[] {
                                    ownerId,
                                    workspaceId,
                                    accountId,
                                    folder.name(),
                                    folder.path(),
                                    folder.role().name(),
                                    unreadCount,
                                    totalCount,
                                    timestamp(syncedAt),
                            };
                        })
                        .toList());
        // Keep folders omitted by a partial or transient server response.
        // Deleting a folder also cascades its cached messages.
    }

    @Override
    public MailMessagePage findMessages(
            long ownerId,
            String workspaceId,
            long accountId,
            String folderPath,
            boolean flagged,
            int limit,
            int offset) {
        String scope = flagged
                ? "m.starred = TRUE"
                : "f.path = ?";
        List<Object> args = new ArrayList<>();
        args.add(ownerId);
        args.add(workspaceId);
        args.add(accountId);
        if (!flagged) args.add(folderPath);

        Integer total = jdbc.queryForObject(
                """
                SELECT COUNT(*)
                FROM mail_message m
                JOIN mail_folder f ON f.id = m.folder_id
                WHERE f.owner_id = ? AND f.workspace_id = ?
                      AND f.account_id = ?
                      AND %s
                """.formatted(scope),
                Integer.class,
                args.toArray());
        args.add(limit);
        args.add(offset);
        List<MailMessageSummary> messages = jdbc.query(
                """
                SELECT f.path, m.uid, m.message_id, m.from_name,
                       m.from_address, m.subject, m.received_at, m.preview,
                       m.unread, m.starred, m.attachment_count
                FROM mail_message m
                JOIN mail_folder f ON f.id = m.folder_id
                WHERE f.owner_id = ? AND f.workspace_id = ?
                      AND f.account_id = ?
                      AND %s
                ORDER BY m.received_at DESC, m.uid DESC
                LIMIT ? OFFSET ?
                """.formatted(scope),
                (result, row) -> new MailMessageSummary(
                        result.getString("path"),
                        result.getString("uid"),
                        result.getString("message_id"),
                        result.getString("from_name"),
                        result.getString("from_address"),
                        result.getString("subject"),
                        instant(result, "received_at"),
                        result.getString("preview"),
                        result.getBoolean("unread"),
                        result.getBoolean("starred"),
                        result.getInt("attachment_count")),
                args.toArray());
        return new MailMessagePage(
                messages,
                total == null ? 0 : total,
                offset,
                limit);
    }

    @Override
    public List<MailSearchResult> searchMessages(
            long ownerId,
            String workspaceId,
            String query,
            int limit) {
        String pattern = "%" + query
                .replace("!", "!!")
                .replace("%", "!%")
                .replace("_", "!_")
                + "%";
        return jdbc.query(
                """
                SELECT a.id AS account_id, a.display_name,
                       a.email_address, f.path, m.uid, m.message_id,
                       m.from_name, m.from_address, m.subject,
                       m.received_at, m.preview, m.unread, m.starred,
                       m.attachment_count
                FROM mail_message m
                JOIN mail_folder f ON f.id = m.folder_id
                JOIN mail_account a ON a.id = f.account_id
                WHERE f.owner_id = ? AND f.workspace_id = ?
                      AND (
                          LOWER(m.subject) LIKE ? ESCAPE '!'
                          OR LOWER(m.from_name) LIKE ? ESCAPE '!'
                          OR LOWER(m.from_address) LIKE ? ESCAPE '!'
                          OR LOWER(CAST(m.to_recipients AS CHAR))
                              LIKE ? ESCAPE '!'
                          OR LOWER(CAST(m.cc_recipients AS CHAR))
                              LIKE ? ESCAPE '!'
                          OR LOWER(m.preview) LIKE ? ESCAPE '!'
                          OR LOWER(m.content) LIKE ? ESCAPE '!'
                      )
                ORDER BY m.received_at DESC, m.uid DESC
                LIMIT ?
                """,
                (result, row) -> new MailSearchResult(
                        result.getLong("account_id"),
                        result.getString("display_name"),
                        result.getString("email_address"),
                        new MailMessageSummary(
                                result.getString("path"),
                                result.getString("uid"),
                                result.getString("message_id"),
                                result.getString("from_name"),
                                result.getString("from_address"),
                                result.getString("subject"),
                                instant(result, "received_at"),
                                result.getString("preview"),
                                result.getBoolean("unread"),
                                result.getBoolean("starred"),
                                result.getInt("attachment_count"))),
                ownerId,
                workspaceId,
                pattern,
                pattern,
                pattern,
                pattern,
                pattern,
                pattern,
                pattern,
                limit);
    }

    @Override
    public Optional<MailMessageDetail> findMessage(
            long ownerId,
            String workspaceId,
            long accountId,
            String folderPath,
            String uid) {
        return jdbc.query(
                """
                SELECT f.path, m.uid, m.message_id, m.from_name,
                       m.from_address, m.to_recipients, m.cc_recipients,
                       m.subject, m.received_at, m.content, m.html,
                       m.starred, m.attachments
                FROM mail_message m
                JOIN mail_folder f ON f.id = m.folder_id
                WHERE f.owner_id = ? AND f.workspace_id = ?
                      AND f.account_id = ? AND f.path = ? AND m.uid = ?
                """,
                (result, row) -> new MailMessageDetail(
                        result.getString("path"),
                        result.getString("uid"),
                        result.getString("message_id"),
                        result.getString("from_name"),
                        result.getString("from_address"),
                        readJson(
                                result.getString("to_recipients"),
                                RECIPIENTS_TYPE),
                        readJson(
                                result.getString("cc_recipients"),
                                RECIPIENTS_TYPE),
                        result.getString("subject"),
                        instant(result, "received_at"),
                        result.getString("content"),
                        result.getBoolean("html"),
                        result.getBoolean("starred"),
                        readJson(
                                result.getString("attachments"),
                                ATTACHMENTS_TYPE)),
                ownerId,
                workspaceId,
                accountId,
                folderPath,
                uid).stream().findFirst();
    }

    @Override
    public void updateMessageDetail(
            long ownerId,
            String workspaceId,
            long accountId,
            String folderPath,
            MailMessageDetail detail,
            Instant syncedAt) {
        jdbc.update(
                """
                UPDATE mail_message m
                JOIN mail_folder f ON f.id = m.folder_id
                SET m.to_recipients = ?,
                    m.cc_recipients = ?,
                    m.preview = ?,
                    m.content = ?,
                    m.html = ?,
                    m.attachment_count = ?,
                    m.attachments = ?,
                    m.synced_at = ?
                WHERE f.owner_id = ? AND f.workspace_id = ?
                      AND f.account_id = ? AND f.path = ?
                      AND m.uid = ?
                """,
                writeJson(detail.to()),
                writeJson(detail.cc()),
                preview(detail),
                detail.content(),
                detail.html(),
                detail.attachments().size(),
                writeJson(detail.attachments()),
                timestamp(syncedAt),
                ownerId,
                workspaceId,
                accountId,
                folderPath,
                detail.uid());
    }

    @Override
    public void updateMessagePreview(
            long ownerId,
            String workspaceId,
            long accountId,
            MailMessageSummary summary,
            Instant syncedAt) {
        jdbc.update(
                """
                UPDATE mail_message m
                JOIN mail_folder f ON f.id = m.folder_id
                SET m.preview = ?,
                    m.attachment_count = ?,
                    m.synced_at = ?
                WHERE f.owner_id = ? AND f.workspace_id = ?
                      AND f.account_id = ? AND f.path = ? AND m.uid = ?
                """,
                truncate(summary.preview(), 1000),
                summary.attachmentCount(),
                timestamp(syncedAt),
                ownerId,
                workspaceId,
                accountId,
                summary.folderPath(),
                summary.uid());
    }

    @Override
    @Transactional
    public void replaceMessages(
            long ownerId,
            String workspaceId,
            long accountId,
            String folderPath,
            List<MailSyncMessage> messages,
            Instant syncedAt) {
        if (messages.isEmpty()) return;
        List<RemoteDeleteIdentity> pendingDeletes =
                findPendingRemoteDeletes(
                        ownerId,
                        workspaceId,
                        accountId,
                        folderPath);
        PendingMessageState pendingState =
                findPendingMessageState(
                        ownerId,
                        workspaceId,
                        accountId,
                        folderPath);
        List<MailSyncMessage> retained = messages.stream()
                .filter((message) -> !isPendingRemoteDelete(
                        message,
                        pendingDeletes))
                .map((message) -> applyPendingState(
                        message,
                        pendingState))
                .toList();
        if (retained.isEmpty()) return;
        long folderId = folderId(
                ownerId,
                workspaceId,
                accountId,
                folderPath,
                syncedAt);
        jdbc.batchUpdate(
                """
                INSERT INTO mail_message (
                    folder_id, uid, message_id, from_name, from_address,
                    to_recipients, cc_recipients, subject, received_at,
                    preview, content, html, unread, starred,
                    attachment_count, attachments, synced_at
                )
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                ON DUPLICATE KEY UPDATE
                    message_id = VALUES(message_id),
                    from_name = VALUES(from_name),
                    from_address = VALUES(from_address),
                    to_recipients = IF(
                        VALUES(content) = '',
                        to_recipients,
                        VALUES(to_recipients)
                    ),
                    cc_recipients = IF(
                        VALUES(content) = '',
                        cc_recipients,
                        VALUES(cc_recipients)
                    ),
                    subject = VALUES(subject),
                    received_at = VALUES(received_at),
                    preview = IF(
                        VALUES(preview) = '',
                        preview,
                        VALUES(preview)
                    ),
                    content = IF(
                        VALUES(content) = '',
                        content,
                        VALUES(content)
                    ),
                    html = IF(
                        VALUES(content) = '',
                        html,
                        VALUES(html)
                    ),
                    unread = VALUES(unread),
                    starred = VALUES(starred),
                    attachment_count = IF(
                        VALUES(attachments) = '[]',
                        attachment_count,
                        VALUES(attachment_count)
                    ),
                    attachments = IF(
                        VALUES(attachments) = '[]',
                        attachments,
                        VALUES(attachments)
                    ),
                    synced_at = VALUES(synced_at)
                """,
                retained.stream()
                        .map((message) -> messageRow(
                                folderId,
                                message,
                                syncedAt))
                        .toList());
        // Syncs fetch only the latest window, so older cached messages must
        // remain available when the server is temporarily unreachable.
    }

    @Override
    public void setStarred(
            long ownerId,
            String workspaceId,
            long accountId,
            String folderPath,
            String uid,
            boolean starred) {
        updateMessage(
                "starred = ?",
                starred,
                ownerId,
                workspaceId,
                accountId,
                folderPath,
                uid);
    }

    @Override
    public void setSeen(
            long ownerId,
            String workspaceId,
            long accountId,
            String folderPath,
            String uid,
            boolean seen) {
        updateMessage(
                "unread = ?",
                !seen,
                ownerId,
                workspaceId,
                accountId,
                folderPath,
                uid);
    }

    @Override
    public void markAllSeen(
            long ownerId,
            String workspaceId,
            long accountId,
            String folderPath) {
        jdbc.update(
                """
                UPDATE mail_message m
                JOIN mail_folder f ON f.id = m.folder_id
                SET m.unread = FALSE
                WHERE f.owner_id = ? AND f.workspace_id = ?
                      AND f.account_id = ? AND f.path = ?
                """,
                ownerId,
                workspaceId,
                accountId,
                folderPath);
    }

    @Override
    public void deleteMessage(
            long ownerId,
            String workspaceId,
            long accountId,
            String folderPath,
            String uid) {
        jdbc.update(
                """
                DELETE m
                FROM mail_message m
                JOIN mail_folder f ON f.id = m.folder_id
                WHERE f.owner_id = ? AND f.workspace_id = ?
                      AND f.account_id = ? AND f.path = ? AND m.uid = ?
                """,
                ownerId,
                workspaceId,
                accountId,
                folderPath,
                uid);
    }

    @Override
    @Transactional
    public void setStarredAndScheduleRemoteOperation(
            long ownerId,
            String workspaceId,
            long accountId,
            String folderPath,
            String uid,
            boolean starred,
            Instant now) {
        LockedMessage message = lockMessage(
                ownerId,
                workspaceId,
                accountId,
                folderPath,
                uid);
        if (message == null) return;
        jdbc.update(
                "UPDATE mail_message SET starred = ? WHERE id = ?",
                starred,
                message.id());
        enqueueRemoteOperation(
                ownerId,
                workspaceId,
                accountId,
                MailRemoteOperationType.SET_STARRED,
                folderPath,
                "",
                uid,
                message.messageId(),
                message.unread(),
                starred,
                null,
                now);
    }

    @Override
    @Transactional
    public void setSeenAndScheduleRemoteOperation(
            long ownerId,
            String workspaceId,
            long accountId,
            String folderPath,
            String uid,
            boolean seen,
            Instant now) {
        LockedMessage message = lockMessage(
                ownerId,
                workspaceId,
                accountId,
                folderPath,
                uid);
        if (message == null || message.unread() == !seen) {
            return;
        }
        jdbc.update(
                "UPDATE mail_message SET unread = ? WHERE id = ?",
                !seen,
                message.id());
        jdbc.update(
                """
                UPDATE mail_folder
                SET unread_count = GREATEST(unread_count + ?, 0)
                WHERE owner_id = ? AND workspace_id = ?
                      AND account_id = ? AND path = ?
                """,
                seen ? -1 : 1,
                ownerId,
                workspaceId,
                accountId,
                folderPath);
        enqueueRemoteOperation(
                ownerId,
                workspaceId,
                accountId,
                MailRemoteOperationType.SET_SEEN,
                folderPath,
                "",
                uid,
                message.messageId(),
                message.unread(),
                seen,
                null,
                now);
    }

    @Override
    @Transactional
    public void markAllSeenAndScheduleRemoteOperation(
            long ownerId,
            String workspaceId,
            long accountId,
            String folderPath,
            Instant now) {
        jdbc.update(
                """
                UPDATE mail_message m
                JOIN mail_folder f ON f.id = m.folder_id
                SET m.unread = FALSE
                WHERE f.owner_id = ? AND f.workspace_id = ?
                      AND f.account_id = ? AND f.path = ?
                """,
                ownerId,
                workspaceId,
                accountId,
                folderPath);
        jdbc.update(
                """
                UPDATE mail_folder
                SET unread_count = 0
                WHERE owner_id = ? AND workspace_id = ?
                      AND account_id = ? AND path = ?
                """,
                ownerId,
                workspaceId,
                accountId,
                folderPath);
        enqueueRemoteOperation(
                ownerId,
                workspaceId,
                accountId,
                MailRemoteOperationType.MARK_ALL_SEEN,
                folderPath,
                "",
                "",
                "",
                false,
                true,
                null,
                now);
    }

    @Override
    @Transactional
    public void moveMessageAndScheduleRemoteOperation(
            long ownerId,
            String workspaceId,
            long accountId,
            String folderPath,
            String uid,
            String messageId,
            String targetFolderPath,
            Instant now) {
        LockedMessage message = lockMessage(
                ownerId,
                workspaceId,
                accountId,
                folderPath,
                uid);
        if (message == null) return;
        jdbc.update(
                "DELETE FROM mail_message WHERE id = ?",
                message.id());
        jdbc.update(
                """
                UPDATE mail_folder
                SET total_count = GREATEST(total_count - 1, 0),
                    unread_count = GREATEST(
                        unread_count - ?,
                        0
                    )
                WHERE owner_id = ? AND workspace_id = ?
                      AND account_id = ? AND path = ?
                """,
                message.unread() ? 1 : 0,
                ownerId,
                workspaceId,
                accountId,
                folderPath);
        jdbc.update(
                """
                UPDATE mail_folder
                SET total_count = total_count + 1,
                    unread_count = unread_count + ?
                WHERE owner_id = ? AND workspace_id = ?
                      AND account_id = ? AND path = ?
                """,
                message.unread() ? 1 : 0,
                ownerId,
                workspaceId,
                accountId,
                targetFolderPath);

        String effectiveMessageId = message.messageId().isBlank()
                ? messageId
                : message.messageId();
        enqueueRemoteOperation(
                ownerId,
                workspaceId,
                accountId,
                MailRemoteOperationType.MOVE,
                folderPath,
                targetFolderPath,
                uid,
                effectiveMessageId,
                message.unread(),
                false,
                null,
                now);
    }

    @Override
    @Transactional
    public MailFolder createFolderAndScheduleRemoteOperation(
            long ownerId,
            String workspaceId,
            long accountId,
            String name,
            Instant now) {
        jdbc.update(
                """
                INSERT INTO mail_folder (
                    owner_id, workspace_id, account_id, name, path, `role`,
                    unread_count, total_count, synced_at
                )
                VALUES (?, ?, ?, ?, ?, 'CUSTOM', 0, 0, ?)
                """,
                ownerId,
                workspaceId,
                accountId,
                name,
                name,
                timestamp(now));
        enqueueRemoteOperation(
                ownerId,
                workspaceId,
                accountId,
                MailRemoteOperationType.CREATE_FOLDER,
                name,
                "",
                "",
                "",
                false,
                false,
                null,
                now);
        return new MailFolder(
                name,
                name,
                MailFolderRole.CUSTOM,
                0,
                0);
    }

    @Override
    public void scheduleSendOperation(
            long ownerId,
            String workspaceId,
            long accountId,
            MailOutgoingMessage message,
            Instant now) {
        enqueueRemoteOperation(
                ownerId,
                workspaceId,
                accountId,
                MailRemoteOperationType.SEND,
                "",
                "",
                "",
                "",
                false,
                false,
                writeJson(message),
                now);
    }

    @Override
    public void scheduleReplyOperation(
            long ownerId,
            String workspaceId,
            long accountId,
            String folderPath,
            String uid,
            String messageId,
            String body,
            Instant now) {
        enqueueRemoteOperation(
                ownerId,
                workspaceId,
                accountId,
                MailRemoteOperationType.REPLY,
                folderPath,
                "",
                uid,
                messageId,
                false,
                false,
                body,
                now);
    }

    @Override
    @Transactional
    public void scheduleFetchDetailOperation(
            long ownerId,
            String workspaceId,
            long accountId,
            String folderPath,
            String uid,
            String messageId,
            Instant now) {
        Integer active = jdbc.queryForObject(
                """
                SELECT COUNT(*)
                FROM mail_remote_operation
                WHERE owner_id = ? AND workspace_id = ?
                      AND account_id = ? AND source_folder_path = ?
                      AND uid = ? AND operation = 'FETCH_DETAIL'
                      AND status IN ('PENDING', 'PROCESSING')
                """,
                Integer.class,
                ownerId,
                workspaceId,
                accountId,
                folderPath,
                uid);
        if (active != null && active > 0) return;
        enqueueRemoteOperation(
                ownerId,
                workspaceId,
                accountId,
                MailRemoteOperationType.FETCH_DETAIL,
                folderPath,
                "",
                uid,
                messageId,
                false,
                false,
                null,
                now);
    }

    @Override
    @Transactional
    public long scheduleFolderSyncOperation(
            long ownerId,
            String workspaceId,
            long accountId,
            String folderPath,
            boolean flagged,
            Instant now) {
        List<Long> active = jdbc.query(
                """
                SELECT id
                FROM mail_remote_operation
                WHERE owner_id = ? AND workspace_id = ?
                      AND account_id = ? AND source_folder_path = ?
                      AND operation = 'SYNC_FOLDER'
                      AND flag_value = ?
                      AND status IN ('PENDING', 'PROCESSING')
                ORDER BY id
                LIMIT 1
                """,
                (result, row) -> result.getLong("id"),
                ownerId,
                workspaceId,
                accountId,
                folderPath,
                flagged);
        if (!active.isEmpty()) return active.get(0);
        return enqueueRemoteOperation(
                ownerId,
                workspaceId,
                accountId,
                MailRemoteOperationType.SYNC_FOLDER,
                folderPath,
                "",
                "",
                "",
                false,
                flagged,
                null,
                now);
    }

    @Override
    public long scheduleExportOperation(
            long ownerId,
            String workspaceId,
            long accountId,
            String folderPath,
            String uid,
            String messageId,
            Instant now) {
        return enqueueRemoteOperation(
                ownerId,
                workspaceId,
                accountId,
                MailRemoteOperationType.EXPORT,
                folderPath,
                "",
                uid,
                messageId,
                false,
                false,
                null,
                now);
    }

    @Override
    public Optional<MailRemoteOperationStatus> findRemoteOperationStatus(
            long ownerId,
            String workspaceId,
            long accountId,
            long operationId) {
        return jdbc.query(
                """
                SELECT id, operation, status, attempts, last_error
                FROM mail_remote_operation
                WHERE id = ? AND owner_id = ? AND workspace_id = ?
                      AND account_id = ?
                """,
                (result, row) -> new MailRemoteOperationStatus(
                        result.getLong("id"),
                        result.getString("operation"),
                        result.getString("status"),
                        result.getInt("attempts"),
                        result.getString("last_error")),
                operationId,
                ownerId,
                workspaceId,
                accountId).stream().findFirst();
    }

    @Override
    public List<MailRemoteOperationStatus> findRemoteOperations(
            long ownerId,
            String workspaceId,
            long accountId,
            int limit) {
        return jdbc.query(
                """
                SELECT id, operation, status, attempts, last_error
                FROM mail_remote_operation
                WHERE owner_id = ? AND workspace_id = ?
                      AND account_id = ?
                ORDER BY id DESC
                LIMIT ?
                """,
                (result, row) -> new MailRemoteOperationStatus(
                        result.getLong("id"),
                        result.getString("operation"),
                        result.getString("status"),
                        result.getInt("attempts"),
                        result.getString("last_error")),
                ownerId,
                workspaceId,
                accountId,
                Math.max(1, Math.min(100, limit)));
    }

    @Override
    public boolean retryRemoteOperation(
            long ownerId,
            String workspaceId,
            long accountId,
            long operationId,
            Instant now) {
        return jdbc.update(
                """
                UPDATE mail_remote_operation
                SET status = 'PENDING', attempts = 0,
                    next_attempt_at = ?, last_error = NULL,
                    completed_at = NULL, updated_at = ?
                WHERE id = ? AND owner_id = ? AND workspace_id = ?
                      AND account_id = ? AND status = 'FAILED'
                """,
                timestamp(now),
                timestamp(now),
                operationId,
                ownerId,
                workspaceId,
                accountId) == 1;
    }

    @Override
    public void storeExportResult(
            long operationId,
            MailExportedMessage exported,
            Instant now) {
        jdbc.update(
                """
                INSERT INTO mail_export_result (
                    operation_id, filename, content, created_at
                )
                VALUES (?, ?, ?, ?)
                ON DUPLICATE KEY UPDATE
                    filename = VALUES(filename),
                    content = VALUES(content),
                    created_at = VALUES(created_at)
                """,
                operationId,
                truncate(exported.filename(), 255),
                exported.content(),
                timestamp(now));
    }

    @Override
    public Optional<MailExportedMessage> findExportResult(
            long ownerId,
            String workspaceId,
            long accountId,
            long operationId) {
        return jdbc.query(
                """
                SELECT result.filename, result.content
                FROM mail_export_result result
                JOIN mail_remote_operation operation
                    ON operation.id = result.operation_id
                WHERE result.operation_id = ?
                      AND operation.owner_id = ?
                      AND operation.workspace_id = ?
                      AND operation.account_id = ?
                      AND operation.status = 'SUCCEEDED'
                """,
                (result, row) -> new MailExportedMessage(
                        result.getBytes("content"),
                        result.getString("filename")),
                operationId,
                ownerId,
                workspaceId,
                accountId).stream().findFirst();
    }

    @Override
    @Transactional
    public List<MailRemoteOperation> findDueRemoteOperations(
            Instant now,
            int limit) {
        jdbc.update(
                """
                UPDATE mail_remote_operation
                SET status = 'PENDING', updated_at = ?
                WHERE status = 'PROCESSING' AND updated_at < ?
                """,
                timestamp(now),
                timestamp(now.minusSeconds(300)));
        return jdbc.query(
                """
                SELECT id, owner_id, workspace_id, account_id, operation,
                       source_folder_path, target_folder_path, uid,
                       message_id, flag_value, payload, attempts
                FROM mail_remote_operation
                WHERE status = 'PENDING' AND next_attempt_at <= ?
                ORDER BY next_attempt_at, id
                LIMIT ?
                """,
                (result, row) -> {
                    String payload = result.getString("payload");
                    MailRemoteOperationType type =
                            MailRemoteOperationType.valueOf(
                                    result.getString("operation"));
                    return new MailRemoteOperation(
                            result.getLong("id"),
                            result.getLong("owner_id"),
                            result.getString("workspace_id"),
                            result.getLong("account_id"),
                            type,
                            result.getString("source_folder_path"),
                            result.getString("target_folder_path"),
                            result.getString("uid"),
                            result.getString("message_id"),
                            result.getBoolean("flag_value"),
                            type == MailRemoteOperationType.SEND
                                    ? readOutgoingMessage(payload)
                                    : null,
                            type == MailRemoteOperationType.REPLY
                                    ? payload
                                    : "",
                            result.getInt("attempts"));
                },
                timestamp(now),
                Math.max(1, limit));
    }

    @Override
    public boolean claimRemoteOperation(
            long operationId,
            Instant now) {
        return jdbc.update(
                """
                UPDATE mail_remote_operation
                SET status = 'PROCESSING',
                    attempts = attempts + 1,
                    updated_at = ?
                WHERE id = ? AND status = 'PENDING'
                      AND next_attempt_at <= ?
                """,
                timestamp(now),
                operationId,
                timestamp(now)) == 1;
    }

    @Override
    public void markRemoteOperationSucceeded(
            long operationId,
            Instant now) {
        jdbc.update(
                """
                UPDATE mail_remote_operation
                SET status = 'SUCCEEDED', completed_at = ?,
                    last_error = NULL, updated_at = ?
                WHERE id = ? AND status = 'PROCESSING'
                """,
                timestamp(now),
                timestamp(now),
                operationId);
    }

    @Override
    public void markRemoteOperationFailed(
            long operationId,
            String error,
            Instant nextAttemptAt,
            boolean terminal,
            Instant now) {
        jdbc.update(
                """
                UPDATE mail_remote_operation
                SET status = ?, next_attempt_at = ?, last_error = ?,
                    completed_at = ?, updated_at = ?
                WHERE id = ? AND status = 'PROCESSING'
                """,
                terminal ? "FAILED" : "PENDING",
                timestamp(nextAttemptAt),
                truncate(error, 2000),
                terminal ? timestamp(now) : null,
                timestamp(now),
                operationId);
    }

    private LockedMessage lockMessage(
            long ownerId,
            String workspaceId,
            long accountId,
            String folderPath,
            String uid) {
        List<LockedMessage> locked = jdbc.query(
                """
                SELECT m.id, m.message_id, m.unread
                FROM mail_message m
                JOIN mail_folder f ON f.id = m.folder_id
                WHERE f.owner_id = ? AND f.workspace_id = ?
                      AND f.account_id = ? AND f.path = ? AND m.uid = ?
                FOR UPDATE
                """,
                (result, row) -> new LockedMessage(
                        result.getLong("id"),
                        result.getString("message_id"),
                        result.getBoolean("unread")),
                ownerId,
                workspaceId,
                accountId,
                folderPath,
                uid);
        return locked.isEmpty() ? null : locked.get(0);
    }

    private long enqueueRemoteOperation(
            long ownerId,
            String workspaceId,
            long accountId,
            MailRemoteOperationType type,
            String folderPath,
            String targetFolderPath,
            String uid,
            String messageId,
            boolean sourceUnread,
            boolean flagValue,
            String payload,
            Instant now) {
        String dedupeKey = UUID.randomUUID().toString();
        jdbc.update(
                """
                INSERT INTO mail_remote_operation (
                    owner_id, workspace_id, account_id, operation,
                    source_folder_path, target_folder_path, uid, message_id,
                    source_unread, flag_value, payload, dedupe_key, status,
                    attempts, next_attempt_at, last_error, created_at,
                    updated_at
                )
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, 'PENDING', 0,
                        ?, NULL, ?, ?)
                """,
                ownerId,
                workspaceId,
                accountId,
                type.name(),
                folderPath,
                targetFolderPath,
                uid,
                messageId,
                sourceUnread,
                flagValue,
                payload,
                dedupeKey,
                timestamp(now),
                timestamp(now),
                timestamp(now));
        Long operationId = jdbc.queryForObject(
                """
                SELECT id
                FROM mail_remote_operation
                WHERE dedupe_key = ?
                """,
                Long.class,
                dedupeKey);
        if (operationId == null) {
            throw new IllegalStateException("邮件远端操作入队失败");
        }
        return operationId;
    }

    private Map<String, PendingFolderAdjustment> findPendingFolderAdjustments(
            long ownerId,
            String workspaceId,
            long accountId) {
        Map<String, PendingFolderAdjustment> pending = new HashMap<>();
        jdbc.query(
                """
                SELECT operation, source_folder_path, target_folder_path,
                       source_unread
                FROM mail_remote_operation
                WHERE owner_id = ? AND workspace_id = ?
                      AND account_id = ?
                      AND operation IN (
                          'MOVE', 'MARK_ALL_SEEN', 'SET_SEEN'
                      )
                      AND status <> 'SUCCEEDED'
                ORDER BY id
                """,
                (result, row) -> new PendingFolderOperation(
                        result.getString("operation"),
                        result.getString("source_folder_path"),
                        result.getString("target_folder_path"),
                        result.getBoolean("source_unread")),
                ownerId,
                workspaceId,
                accountId).forEach((operation) -> {
                    if ("MOVE".equals(operation.type())) {
                        pending.put(
                                operation.sourcePath(),
                                adjustment(
                                        pending.get(operation.sourcePath()),
                                        -1,
                                        operation.sourceUnread() ? -1 : 0,
                                        false));
                        if (!operation.targetPath().isBlank()) {
                            pending.put(
                                    operation.targetPath(),
                                    adjustment(
                                            pending.get(
                                                    operation.targetPath()),
                                            1,
                                            operation.sourceUnread() ? 1 : 0,
                                            false));
                        }
                    } else if ("MARK_ALL_SEEN".equals(
                            operation.type())
                            || "SET_SEEN".equals(operation.type())) {
                        PendingFolderAdjustment current =
                                pending.get(operation.sourcePath());
                        pending.put(
                                operation.sourcePath(),
                                new PendingFolderAdjustment(
                                        current == null
                                                ? 0
                                                : current.totalDelta(),
                                        current == null
                                                ? 0
                                                : current.unreadDelta(),
                                        true));
                    }
                });
        return pending;
    }

    private Map<String, Integer> findLocalUnreadCounts(
            long ownerId,
            String workspaceId,
            long accountId) {
        Map<String, Integer> counts = new HashMap<>();
        jdbc.query(
                """
                SELECT f.path, COUNT(m.id) AS unread_count
                FROM mail_folder f
                LEFT JOIN mail_message m
                    ON m.folder_id = f.id AND m.unread = TRUE
                WHERE f.owner_id = ? AND f.workspace_id = ?
                      AND f.account_id = ?
                GROUP BY f.id, f.path
                """,
                (result, row) -> new FolderUnreadCount(
                        result.getString("path"),
                        result.getInt("unread_count")),
                ownerId,
                workspaceId,
                accountId)
                .forEach((value) ->
                        counts.put(value.path(), value.unreadCount()));
        return counts;
    }

    private List<RemoteDeleteIdentity> findPendingRemoteDeletes(
            long ownerId,
            String workspaceId,
            long accountId,
            String folderPath) {
        return jdbc.query(
                """
                SELECT uid, message_id
                FROM mail_remote_operation
                WHERE owner_id = ? AND workspace_id = ?
                      AND account_id = ? AND source_folder_path = ?
                      AND operation = 'MOVE' AND status <> 'SUCCEEDED'
                """,
                (result, row) -> new RemoteDeleteIdentity(
                        result.getString("uid"),
                        result.getString("message_id")),
                ownerId,
                workspaceId,
                accountId,
                folderPath);
    }

    private PendingMessageState findPendingMessageState(
            long ownerId,
            String workspaceId,
            long accountId,
            String folderPath) {
        List<PendingMessageOperation> operations = jdbc.query(
                """
                SELECT operation, uid, message_id, flag_value
                FROM mail_remote_operation
                WHERE owner_id = ? AND workspace_id = ?
                      AND account_id = ? AND source_folder_path = ?
                      AND operation IN (
                          'MARK_ALL_SEEN', 'SET_SEEN', 'SET_STARRED'
                      )
                      AND status <> 'SUCCEEDED'
                ORDER BY id
                """,
                (result, row) -> new PendingMessageOperation(
                        MailRemoteOperationType.valueOf(
                                result.getString("operation")),
                        result.getString("uid"),
                        result.getString("message_id"),
                        result.getBoolean("flag_value")),
                ownerId,
                workspaceId,
                accountId,
                folderPath);
        return new PendingMessageState(List.copyOf(operations));
    }

    private boolean isPendingRemoteDelete(
            MailSyncMessage message,
            List<RemoteDeleteIdentity> pendingDeletes) {
        String uid = message.summary().uid();
        String messageId = message.summary().messageId();
        return pendingDeletes.stream().anyMatch((pending) -> {
            if (!pending.messageId().isBlank()
                    && !messageId.isBlank()) {
                return pending.messageId().equals(messageId);
            }
            return pending.uid().equals(uid);
        });
    }

    private MailSyncMessage applyPendingState(
            MailSyncMessage message,
            PendingMessageState pending) {
        MailMessageSummary summary = message.summary();
        boolean unread = summary.unread();
        boolean starred = summary.starred();
        for (PendingMessageOperation operation : pending.operations()) {
            if (operation.type()
                    == MailRemoteOperationType.MARK_ALL_SEEN) {
                unread = false;
                continue;
            }
            if (!sameMessage(
                    summary.uid(),
                    summary.messageId(),
                    operation.uid(),
                    operation.messageId())) {
                continue;
            }
            if (operation.type()
                    == MailRemoteOperationType.SET_SEEN) {
                unread = !operation.value();
            } else if (operation.type()
                    == MailRemoteOperationType.SET_STARRED) {
                starred = operation.value();
            }
        }
        if (unread == summary.unread() && starred == summary.starred()) {
            return message;
        }
        MailMessageDetail detail = message.detail();
        return new MailSyncMessage(
                new MailMessageSummary(
                        summary.folderPath(),
                        summary.uid(),
                        summary.messageId(),
                        summary.fromName(),
                        summary.fromAddress(),
                        summary.subject(),
                        summary.receivedAt(),
                        summary.preview(),
                        unread,
                        starred,
                        summary.attachmentCount()),
                new MailMessageDetail(
                        detail.folderPath(),
                        detail.uid(),
                        detail.messageId(),
                        detail.fromName(),
                        detail.fromAddress(),
                        detail.to(),
                        detail.cc(),
                        detail.subject(),
                        detail.receivedAt(),
                        detail.content(),
                        detail.html(),
                        starred,
                        detail.attachments()));
    }

    private boolean sameMessage(
            String uid,
            String messageId,
            String candidateUid,
            String candidateMessageId) {
        if (!messageId.isBlank() && !candidateMessageId.isBlank()) {
            return messageId.equals(candidateMessageId);
        }
        return uid.equals(candidateUid);
    }

    private PendingFolderAdjustment adjustment(
            PendingFolderAdjustment current,
            int totalDelta,
            int unreadDelta,
            boolean useLocalUnread) {
        return new PendingFolderAdjustment(
                (current == null ? 0 : current.totalDelta()) + totalDelta,
                (current == null ? 0 : current.unreadDelta()) + unreadDelta,
                useLocalUnread
                        || (current != null
                        && current.useLocalUnread()));
    }

    private MailOutgoingMessage readOutgoingMessage(String value) {
        if (value == null || value.isBlank()) return null;
        try {
            return objectMapper.readValue(value, MailOutgoingMessage.class);
        } catch (JsonProcessingException exception) {
            throw new IllegalStateException("邮件发送数据读取失败", exception);
        }
    }

    private void updateMessage(
            String assignment,
            boolean value,
            long ownerId,
            String workspaceId,
            long accountId,
            String folderPath,
            String uid) {
        jdbc.update(
                """
                UPDATE mail_message m
                JOIN mail_folder f ON f.id = m.folder_id
                SET m.%s
                WHERE f.owner_id = ? AND f.workspace_id = ?
                      AND f.account_id = ? AND f.path = ? AND m.uid = ?
                """.formatted(assignment),
                value,
                ownerId,
                workspaceId,
                accountId,
                folderPath,
                uid);
    }

    private long folderId(
            long ownerId,
            String workspaceId,
            long accountId,
            String folderPath,
            Instant syncedAt) {
        List<Long> values = jdbc.query(
                """
                SELECT id
                FROM mail_folder
                WHERE owner_id = ? AND workspace_id = ?
                      AND account_id = ? AND path = ?
                """,
                (result, row) -> result.getLong("id"),
                ownerId,
                workspaceId,
                accountId,
                folderPath);
        if (!values.isEmpty()) return values.get(0);

        MailFolderRole role = "INBOX".equalsIgnoreCase(folderPath)
                ? MailFolderRole.INBOX
                : MailFolderRole.CUSTOM;
        String leafName = folderPath.substring(
                folderPath.lastIndexOf('/') + 1);
        String name = role == MailFolderRole.INBOX
                ? "收件箱"
                : truncate(
                        leafName.isBlank() ? folderPath : leafName,
                        255);
        jdbc.update(
                """
                INSERT INTO mail_folder (
                    owner_id, workspace_id, account_id, name, path, `role`,
                    unread_count, total_count, synced_at
                )
                VALUES (?, ?, ?, ?, ?, ?, 0, 0, ?)
                ON DUPLICATE KEY UPDATE synced_at = VALUES(synced_at)
                """,
                ownerId,
                workspaceId,
                accountId,
                name,
                folderPath,
                role.name(),
                timestamp(syncedAt));
        return jdbc.queryForObject(
                """
                SELECT id
                FROM mail_folder
                WHERE owner_id = ? AND workspace_id = ?
                      AND account_id = ? AND path = ?
                """,
                Long.class,
                ownerId,
                workspaceId,
                accountId,
                folderPath);
    }

    private Object[] messageRow(
            long folderId,
            MailSyncMessage message,
            Instant syncedAt) {
        MailMessageSummary summary = message.summary();
        MailMessageDetail detail = message.detail();
        return new Object[] {
                folderId,
                summary.uid(),
                truncate(summary.messageId(), 998),
                truncate(summary.fromName(), 320),
                truncate(summary.fromAddress(), 320),
                writeJson(detail.to()),
                writeJson(detail.cc()),
                truncate(summary.subject(), 1000),
                timestamp(summary.receivedAt()),
                truncate(summary.preview(), 1000),
                detail.content(),
                detail.html(),
                summary.unread(),
                summary.starred(),
                summary.attachmentCount(),
                writeJson(detail.attachments()),
                timestamp(syncedAt),
        };
    }

    private String writeJson(Object value) {
        try {
            return objectMapper.writeValueAsString(value);
        } catch (JsonProcessingException exception) {
            throw new IllegalStateException("邮件缓存数据序列化失败", exception);
        }
    }

    private <T> T readJson(String value, TypeReference<T> type) {
        try {
            return objectMapper.readValue(value, type);
        } catch (JsonProcessingException exception) {
            throw new IllegalStateException("邮件缓存数据读取失败", exception);
        }
    }

    private static String truncate(String value, int maxLength) {
        if (value == null) return "";
        return value.length() <= maxLength
                ? value
                : value.substring(0, maxLength);
    }

    private static String preview(MailMessageDetail detail) {
        String value = detail.content();
        if (detail.html()) {
            value = value.replaceAll("<[^>]+>", " ");
        }
        value = value.replaceAll("\\s+", " ").trim();
        if (!value.isBlank()) return truncate(value, 1000);
        return detail.attachments().isEmpty()
                ? "无正文"
                : "包含 " + detail.attachments().size() + " 个附件";
    }

    private static Timestamp timestamp(Instant value) {
        return Timestamp.from(value);
    }

    private static Instant instant(
            java.sql.ResultSet result,
            String column) throws java.sql.SQLException {
        Timestamp value = result.getTimestamp(column);
        return value == null ? null : value.toInstant();
    }

    private record LockedMessage(
            long id,
            String messageId,
            boolean unread
    ) {
    }

    private record PendingFolderAdjustment(
            int totalDelta,
            int unreadDelta,
            boolean useLocalUnread
    ) {
    }

    private record FolderUnreadCount(
            String path,
            int unreadCount
    ) {
    }

    private record PendingFolderOperation(
            String type,
            String sourcePath,
            String targetPath,
            boolean sourceUnread
    ) {
    }

    private record PendingMessageState(
            List<PendingMessageOperation> operations
    ) {
    }

    private record PendingMessageOperation(
            MailRemoteOperationType type,
            String uid,
            String messageId,
            boolean value
    ) {
    }

    private record RemoteDeleteIdentity(
            String uid,
            String messageId
    ) {
    }
}
