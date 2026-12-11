package com.pydlove.workcove.mail.application;

import com.pydlove.workcove.development.domain.port.CredentialCipher;
import com.pydlove.workcove.mail.application.command.MailAccountCommand;
import com.pydlove.workcove.mail.application.command.MailRuleCommand;
import com.pydlove.workcove.mail.domain.model.MailAccount;
import com.pydlove.workcove.mail.domain.model.MailAttachment;
import com.pydlove.workcove.mail.domain.model.MailAttachmentContent;
import com.pydlove.workcove.mail.domain.model.MailConnectionSettings;
import com.pydlove.workcove.mail.domain.model.MailExportedMessage;
import com.pydlove.workcove.mail.domain.model.MailFolder;
import com.pydlove.workcove.mail.domain.model.MailFolderRole;
import com.pydlove.workcove.mail.domain.model.MailMessageDetail;
import com.pydlove.workcove.mail.domain.model.MailMessagePage;
import com.pydlove.workcove.mail.domain.model.MailMessageSummary;
import com.pydlove.workcove.mail.domain.model.MailOutgoingMessage;
import com.pydlove.workcove.mail.domain.model.MailRemoteOperation;
import com.pydlove.workcove.mail.domain.model.MailRemoteOperationStatus;
import com.pydlove.workcove.mail.domain.model.MailRemoteOperationType;
import com.pydlove.workcove.mail.domain.model.MailRule;
import com.pydlove.workcove.mail.domain.model.MailRuleMatchMode;
import com.pydlove.workcove.mail.domain.model.MailSearchResult;
import com.pydlove.workcove.mail.domain.model.MailSyncMessage;
import com.pydlove.workcove.mail.domain.port.MailGateway;
import com.pydlove.workcove.mail.domain.repository.MailAccountRepository;
import com.pydlove.workcove.mail.domain.repository.MailCacheRepository;
import com.pydlove.workcove.mail.domain.repository.MailRuleRepository;
import com.pydlove.workcove.shared.domain.DomainException;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MailServiceTest {

    private static final long OWNER_ID = 10L;
    private static final String WORKSPACE_ID = "default";
    private static final Instant NOW =
            Instant.parse("2026-10-28T00:00:00Z");

    private final InMemoryRepository repository = new InMemoryRepository();
    private final InMemoryCacheRepository cacheRepository =
            new InMemoryCacheRepository();
    private final InMemoryRuleRepository ruleRepository =
            new InMemoryRuleRepository();
    private final FakeGateway gateway = new FakeGateway();
    private final MailService service = new MailService(
            repository,
            cacheRepository,
            ruleRepository,
            gateway,
            new PassThroughCipher(),
            Clock.fixed(NOW, ZoneOffset.UTC));

    @Test
    void savesAnEncryptedAccountWithoutBlockingOnServerVerification() {
        var account = service.saveAccount(
                OWNER_ID,
                WORKSPACE_ID,
                accountCommand(null, "secret"));

        assertEquals("工作邮箱", account.displayName());
        assertTrue(account.hasPassword());
        assertFalse(account.toString().contains("secret"));
        assertEquals(1, repository.accounts.size());
        assertNull(gateway.verified);
        assertEquals(
                "encrypted:secret",
                repository.accounts.get(0).passwordCiphertext());
    }

    @Test
    void retainsTheStoredPasswordWhenEditingWithoutAReplacement() {
        var created = service.saveAccount(
                OWNER_ID,
                WORKSPACE_ID,
                accountCommand(null, "secret"));

        service.saveAccount(
                OWNER_ID,
                WORKSPACE_ID,
                accountCommand(created.id(), ""));

        assertEquals(1, repository.accounts.size());
        assertEquals(
                "encrypted:secret",
                repository.accounts.get(0).passwordCiphertext());
    }

    @Test
    void keepsAccountsInsideTheirWorkspace() {
        var created = service.saveAccount(
                OWNER_ID,
                WORKSPACE_ID,
                accountCommand(null, "secret"));

        assertThrows(
                DomainException.class,
                () -> service.message(
                        OWNER_ID,
                        "another-workspace",
                        created.id(),
                        "INBOX",
                        "1"));
    }

    @Test
    void checksOnlyTheLatestInboxMessagesForNewMailNotifications() {
        var account = service.saveAccount(
                OWNER_ID,
                WORKSPACE_ID,
                accountCommand(null, "secret"));
        gateway.messagesCalls = 0;

        MailMessagePage queuedPage = service.checkInbox(
                OWNER_ID,
                WORKSPACE_ID,
                account.id(),
                20);

        assertEquals(0, queuedPage.total());
        assertEquals(0, gateway.messagesCalls);
        assertEquals(1, remoteOperationCount(
                MailRemoteOperationType.SYNC_FOLDER));
        assertEquals(1, service.processRemoteOperations());
        MailMessagePage page = service.messages(
                OWNER_ID,
                WORKSPACE_ID,
                account.id(),
                "INBOX",
                false,
                20,
                0);
        assertEquals("42", page.messages().get(0).uid());
        assertEquals("INBOX", page.messages().get(0).folderPath());
        assertEquals(1, gateway.syncMessagesCalls);
        assertThrows(
                DomainException.class,
                () -> service.checkInbox(
                        OWNER_ID,
                        "another-workspace",
                        account.id(),
                        20));
    }

    @Test
    void searchesMailAcrossTheWorkspaceWithAValidatedLimit() {
        MailAccount account = savedAccount();
        MailMessageSummary summary = new MailMessageSummary(
                "INBOX",
                "88",
                "<mail-88@example.com>",
                "发布通知",
                "release@example.com",
                "客户端 R100B084 发布完成",
                NOW,
                "发布包和验证结果已更新",
                true,
                false,
                1);
        cacheRepository.searchResults = List.of(new MailSearchResult(
                account.id(),
                account.displayName(),
                account.emailAddress(),
                summary));

        List<MailSearchResult> results = service.searchMessages(
                OWNER_ID,
                WORKSPACE_ID,
                "R100B084",
                10);

        assertEquals(1, results.size());
        assertEquals(account.id(), results.get(0).accountId());
        assertEquals("88", results.get(0).message().uid());
        assertThrows(
                DomainException.class,
                () -> service.searchMessages(
                        OWNER_ID,
                        WORKSPACE_ID,
                        " ",
                        10));
        assertThrows(
                DomainException.class,
                () -> service.searchMessages(
                        OWNER_ID,
                        WORKSPACE_ID,
                        "发布",
                        0));
    }

    @Test
    void queuesFolderSyncAndExposesItsStatus() {
        MailAccount account = savedAccount();

        var queued = service.sync(
                OWNER_ID,
                WORKSPACE_ID,
                account.id(),
                "INBOX",
                false);

        assertTrue(queued.queued());
        assertEquals(0, gateway.syncMessagesCalls);
        assertEquals(
                "PENDING",
                service.remoteOperationStatus(
                        OWNER_ID,
                        WORKSPACE_ID,
                        account.id(),
                        queued.operationId()).status());

        assertEquals(1, service.processRemoteOperations());
        assertEquals(1, gateway.syncMessagesCalls);
        assertEquals(
                "SUCCEEDED",
                service.remoteOperationStatus(
                        OWNER_ID,
                        WORKSPACE_ID,
                        account.id(),
                        queued.operationId()).status());
    }

    @Test
    void exportsMailThroughTheBackgroundQueue() {
        MailAccount account = savedAccount();
        syncNow(account);

        var request = service.requestExport(
                OWNER_ID,
                WORKSPACE_ID,
                account.id(),
                "INBOX",
                "42");

        assertEquals(0, gateway.exportCalls);
        assertEquals(
                "PENDING",
                service.remoteOperationStatus(
                        OWNER_ID,
                        WORKSPACE_ID,
                        account.id(),
                        request.operationId()).status());

        assertEquals(1, service.processRemoteOperations());
        assertEquals(1, gateway.exportCalls);
        assertTrue(service.exportResult(
                OWNER_ID,
                WORKSPACE_ID,
                account.id(),
                request.operationId()).content().length > 0);
    }

    @Test
    void readsAnAttachmentByItsCachedIndex() {
        MailAccount account = savedAccount();
        gateway.syncedAttachments = List.of(new MailAttachment(
                "report.txt",
                "text/plain",
                3));
        syncNow(account);

        MailAttachmentContent attachment = service.attachment(
                OWNER_ID,
                WORKSPACE_ID,
                account.id(),
                "INBOX",
                "42",
                0);

        assertEquals("report.txt", attachment.filename());
        assertEquals("text/plain", attachment.contentType());
        assertEquals(3, attachment.content().length);
        assertEquals(1, gateway.attachmentCalls);
        assertThrows(
                DomainException.class,
                () -> service.attachment(
                        OWNER_ID,
                        WORKSPACE_ID,
                        account.id(),
                        "INBOX",
                        "42",
                        1));
    }

    @Test
    void queuesRepliesWithoutBlockingOnTheMailServer() {
        MailAccount account = repository.save(new MailAccount(
                null,
                OWNER_ID,
                WORKSPACE_ID,
                "工作邮箱",
                "me@example.com",
                "me@example.com",
                "encrypted:secret",
                "imap.example.com",
                993,
                true,
                "smtp.example.com",
                465,
                true,
                true,
                NOW,
                NOW));
        syncNow(account);

        service.reply(
                OWNER_ID,
                WORKSPACE_ID,
                account.id(),
                "INBOX",
                "42",
                "已收到，我们会尽快处理。");

        assertEquals("", gateway.readUid);
        assertEquals(
                MailRemoteOperationType.REPLY,
                latestRemoteOperation(
                        MailRemoteOperationType.REPLY).type());
        service.processRemoteOperations();
        assertEquals("42", gateway.readUid);
        assertEquals("sender@example.com", gateway.replySource.fromAddress());
        assertEquals("已收到，我们会尽快处理。", gateway.replyBody);
    }

    @Test
    void savesRuleThatTargetsACustomFolder() {
        MailAccount account = savedAccount();
        syncNow(account);

        MailRule rule = service.saveRule(
                OWNER_ID,
                WORKSPACE_ID,
                account.id(),
                new MailRuleCommand(
                        null,
                        "项目邮件",
                        "ALL",
                        "sender@example.com",
                        "",
                        false,
                        "待处理",
                        true));

        assertEquals("项目邮件", rule.name());
        assertEquals(MailRuleMatchMode.ALL, rule.matchMode());
        assertEquals("待处理", rule.targetFolder());
        assertTrue(rule.enabled());
    }

    @Test
    void movesMatchingUnreadInboxMailUsingTheFirstRule() {
        MailAccount account = savedAccount();
        ruleRepository.rules.add(new MailRule(
                1L,
                OWNER_ID,
                WORKSPACE_ID,
                account.id(),
                "发件人归档",
                MailRuleMatchMode.ALL,
                "sender@example.com",
                "",
                false,
                "待处理",
                true,
                NOW,
                NOW));

        syncNow(account);
        MailMessagePage messages = service.messages(
                OWNER_ID,
                WORKSPACE_ID,
                account.id(),
                "INBOX",
                false,
                40,
                0);

        assertTrue(messages.messages().isEmpty());
        assertEquals("", gateway.movedUid);
        assertEquals(1, service.processRemoteOperations());
        assertEquals("42", gateway.movedUid);
        assertEquals("<message@example.com>", gateway.movedMessageId);
        assertEquals("待处理", gateway.movedTarget);
    }

    @Test
    void syncStoresMessagesThatCanThenBeReadFromTheCache() {
        MailAccount account = savedAccount();

        syncNow(account);

        MailMessagePage page = service.messages(
                OWNER_ID,
                WORKSPACE_ID,
                account.id(),
                "INBOX",
                false,
                40,
                0);
        MailMessageDetail detail = service.message(
                OWNER_ID,
                WORKSPACE_ID,
                account.id(),
                "INBOX",
                "42");

        assertEquals(1, page.total());
        assertEquals("42", page.messages().get(0).uid());
        assertEquals("邮件正文", detail.content());
    }

    @Test
    void exposesInboxWhenNoFolderCacheExistsYet() {
        MailAccount account = savedAccount();

        List<MailFolder> folders = service.folders(
                OWNER_ID,
                WORKSPACE_ID,
                account.id());

        assertEquals(1, folders.size());
        assertEquals("INBOX", folders.get(0).path());
        assertEquals(MailFolderRole.INBOX, folders.get(0).role());
    }

    @Test
    void returnsCachedMessageWhenTheServerIsTemporarilyUnavailable() {
        MailAccount account = savedAccount();
        gateway.syncedContent = "";
        syncNow(account);

        gateway.failMessage = true;
        MailMessageDetail detail = service.message(
                OWNER_ID,
                WORKSPACE_ID,
                account.id(),
                "INBOX",
                "42");

        assertEquals("测试邮件", detail.subject());
        assertEquals("", detail.content());
    }

    @Test
    void loadsMissingMessageContentThroughTheBackgroundQueue() {
        MailAccount account = savedAccount();
        gateway.syncedContent = "";
        syncNow(account);

        MailMessageDetail placeholder = service.message(
                OWNER_ID,
                WORKSPACE_ID,
                account.id(),
                "INBOX",
                "42");

        assertEquals("", placeholder.content());
        assertEquals("", gateway.readUid);
        assertEquals(
                MailRemoteOperationType.FETCH_DETAIL,
                latestRemoteOperation(
                        MailRemoteOperationType.FETCH_DETAIL)
                        .type());

        assertEquals(1, service.processRemoteOperations());
        assertEquals("42", gateway.readUid);
        assertEquals(
                "邮件正文",
                service.message(
                        OWNER_ID,
                        WORKSPACE_ID,
                        account.id(),
                        "INBOX",
                        "42").content());
    }

    @Test
    void listsCachedMessagesWithoutBlockingOnTheMailServer() {
        MailAccount account = savedAccount();
        gateway.syncedPreview = "";

        syncNow(account);
        gateway.messagesCalls = 0;

        MailMessagePage first = service.messages(
                OWNER_ID,
                WORKSPACE_ID,
                account.id(),
                "INBOX",
                false,
                40,
                0);
        assertEquals("", first.messages().get(0).preview());
        assertEquals(0, gateway.messagesCalls);
    }

    @Test
    void updatesStarAndReadStateBeforeQueuedRemoteWork() {
        MailAccount account = savedAccount();
        syncNow(account);

        service.setSeen(
                OWNER_ID,
                WORKSPACE_ID,
                account.id(),
                "INBOX",
                "42",
                true);
        service.setStarred(
                OWNER_ID,
                WORKSPACE_ID,
                account.id(),
                "INBOX",
                "42",
                true);

        MailMessageSummary local = service.messages(
                OWNER_ID,
                WORKSPACE_ID,
                account.id(),
                "INBOX",
                false,
                40,
                0).messages().get(0);
        assertTrue(local.starred());
        assertFalse(local.unread());
        assertEquals(0, gateway.setStarredCalls);
        assertEquals(0, gateway.setSeenCalls);
        assertEquals(1, remoteOperationCount(
                MailRemoteOperationType.SET_STARRED));
        assertEquals(1, remoteOperationCount(
                MailRemoteOperationType.SET_SEEN));

        syncNow(account);
        MailMessageSummary afterSync = service.messages(
                OWNER_ID,
                WORKSPACE_ID,
                account.id(),
                "INBOX",
                false,
                40,
                0).messages().get(0);
        assertTrue(afterSync.starred());
        assertFalse(afterSync.unread());

        assertEquals(0, service.processRemoteOperations());
        assertEquals(1, gateway.setStarredCalls);
        assertEquals(1, gateway.setSeenCalls);
    }

    @Test
    void marksAllMailReadBeforeQueuedRemoteWork() {
        MailAccount account = savedAccount();
        syncNow(account);

        service.markAllSeen(
                OWNER_ID,
                WORKSPACE_ID,
                account.id(),
                "INBOX");

        assertFalse(service.messages(
                OWNER_ID,
                WORKSPACE_ID,
                account.id(),
                "INBOX",
                false,
                40,
                0).messages().get(0).unread());
        assertEquals(0, gateway.markAllSeenCalls);
        assertEquals(1, service.processRemoteOperations());
        assertEquals(1, gateway.markAllSeenCalls);
    }

    @Test
    void movesMailLocallyBeforeQueuedRemoteWork() {
        MailAccount account = savedAccount();
        syncNow(account);

        service.move(
                OWNER_ID,
                WORKSPACE_ID,
                account.id(),
                "INBOX",
                "42",
                "<message@example.com>",
                "待处理");

        assertEquals(0, service.messages(
                OWNER_ID,
                WORKSPACE_ID,
                account.id(),
                "INBOX",
                false,
                40,
                0).total());
        assertEquals(0, gateway.moveCalls);
        assertEquals(1, service.processRemoteOperations());
        assertEquals(1, gateway.moveCalls);
        assertEquals("待处理", gateway.movedTarget);
        assertEquals(1, service.messages(
                OWNER_ID,
                WORKSPACE_ID,
                account.id(),
                "待处理",
                false,
                40,
                0).total());
    }

    @Test
    void queuesFolderCreationAndOutgoingMail() {
        MailAccount account = savedAccount();
        syncNow(account);

        MailFolder folder = service.createFolder(
                OWNER_ID,
                WORKSPACE_ID,
                account.id(),
                "项目归档");
        service.send(
                OWNER_ID,
                WORKSPACE_ID,
                account.id(),
                new MailOutgoingMessage(
                        List.of(new com.pydlove.workcove.mail.domain.model.MailRecipient(
                                "收件人",
                                "to@example.com")),
                        List.of(),
                        "异步发送",
                        "邮件正文",
                        "",
                        "",
                        false));

        assertEquals("项目归档", folder.path());
        assertEquals(0, gateway.createFolderCalls);
        assertEquals(0, gateway.sendCalls);
        assertEquals(2, service.processRemoteOperations());
        assertEquals(1, gateway.createFolderCalls);
        assertEquals(1, gateway.sendCalls);
    }

    @Test
    void deletesCachedMailImmediatelyAndQueuesTheRemoteMove() {
        MailAccount account = savedAccount();
        syncNow(account);

        gateway.movedUid = "";
        service.deleteMessage(
                OWNER_ID,
                WORKSPACE_ID,
                account.id(),
                "INBOX",
                "42",
                "<message@example.com>");

        MailMessagePage page = service.messages(
                OWNER_ID,
                WORKSPACE_ID,
                account.id(),
                "INBOX",
                false,
                40,
                0);
        assertEquals(0, page.total());
        assertEquals("", gateway.movedUid);
        assertEquals(1, remoteOperationCount(
                MailRemoteOperationType.MOVE));
        assertEquals(
                "PENDING",
                latestRemoteOperationStatus(
                        MailRemoteOperationType.MOVE));
        assertEquals(
                "已删除",
                latestRemoteOperation(MailRemoteOperationType.MOVE)
                        .targetFolderPath());
    }

    @Test
    void queuedDeletionIsProcessedLaterWithoutResurrectingTheMessage() {
        MailAccount account = savedAccount();
        syncNow(account);
        service.deleteMessage(
                OWNER_ID,
                WORKSPACE_ID,
                account.id(),
                "INBOX",
                "42",
                "<message@example.com>");

        service.sync(
                OWNER_ID,
                WORKSPACE_ID,
                account.id(),
                "INBOX",
                false);
        MailMessagePage beforeMove = service.messages(
                OWNER_ID,
                WORKSPACE_ID,
                account.id(),
                "INBOX",
                false,
                40,
                0);
        assertEquals(0, beforeMove.total());

        assertEquals(2, service.processRemoteOperations());
        assertEquals("42", gateway.movedUid);
        assertEquals("已删除", gateway.movedTarget);
        assertEquals(
                "SUCCEEDED",
                latestRemoteOperationStatus(
                        MailRemoteOperationType.MOVE));
    }

    @Test
    void failedRemoteDeletionStaysQueuedWithoutChangingTheLocalResult() {
        MailAccount account = savedAccount();
        syncNow(account);
        service.deleteMessage(
                OWNER_ID,
                WORKSPACE_ID,
                account.id(),
                "INBOX",
                "42",
                "<message@example.com>");
        gateway.failMove = true;

        assertEquals(0, service.processRemoteOperations());

        assertEquals(1, gateway.moveCalls);
        assertEquals(
                "PENDING",
                latestRemoteOperationStatus(
                        MailRemoteOperationType.MOVE));
        assertEquals(
                0,
                service.messages(
                        OWNER_ID,
                        WORKSPACE_ID,
                        account.id(),
                        "INBOX",
                        false,
                        40,
                        0).total());
        assertEquals(0, service.processRemoteOperations());
    }

    @Test
    void supportsAnyAndAllRuleConditions() {
        MailMessageSummary message = new MailMessageSummary(
                "INBOX",
                "42",
                "<message@example.com>",
                "Alice",
                "sender@example.com",
                "发布通知",
                NOW,
                "邮件摘要",
                true,
                false,
                1);
        MailRule any = new MailRule(
                1L,
                OWNER_ID,
                WORKSPACE_ID,
                1L,
                "任一条件",
                MailRuleMatchMode.ANY,
                "other@example.com",
                "发布",
                false,
                "待处理",
                true,
                NOW,
                NOW);
        MailRule allWithAttachment = new MailRule(
                2L,
                OWNER_ID,
                WORKSPACE_ID,
                1L,
                "全部条件",
                MailRuleMatchMode.ALL,
                "sender@example.com",
                "发布",
                true,
                "待处理",
                true,
                NOW,
                NOW);

        assertTrue(any.matches(message));
        assertTrue(allWithAttachment.matches(message));
    }

    private static MailAccountCommand accountCommand(
            Long id,
            String password) {
        return new MailAccountCommand(
                id,
                "工作邮箱",
                "me@example.com",
                "me@example.com",
                password,
                "imap.example.com",
                993,
                true,
                "smtp.example.com",
                465,
                true,
                true);
    }

    private MailAccount savedAccount() {
        return repository.save(new MailAccount(
                null,
                OWNER_ID,
                WORKSPACE_ID,
                "工作邮箱",
                "me@example.com",
                "me@example.com",
                "encrypted:secret",
                "imap.example.com",
                993,
                true,
                "smtp.example.com",
                465,
                true,
                true,
                NOW,
                NOW));
    }

    private void syncNow(MailAccount account) {
        service.sync(
                OWNER_ID,
                WORKSPACE_ID,
                account.id(),
                "INBOX",
                false);
        service.processRemoteOperations();
    }

    private long remoteOperationCount(MailRemoteOperationType type) {
        return cacheRepository.remoteOperations.stream()
                .filter((item) -> item.operation.type() == type)
                .count();
    }

    private MailRemoteOperation latestRemoteOperation(
            MailRemoteOperationType type) {
        return cacheRepository.remoteOperations.stream()
                .filter((item) -> item.operation.type() == type)
                .map((item) -> item.operation)
                .reduce((left, right) -> right)
                .orElseThrow();
    }

    private String latestRemoteOperationStatus(
            MailRemoteOperationType type) {
        MailRemoteOperation operation = latestRemoteOperation(type);
        return cacheRepository.findRemoteOperationStatus(
                operation.ownerId(),
                operation.workspaceId(),
                operation.accountId(),
                operation.id())
                .orElseThrow()
                .status();
    }

    private static final class FakeGateway implements MailGateway {

        private MailConnectionSettings verified;
        private MailMessageDetail replySource;
        private String replyBody = "";
        private String readUid = "";
        private String movedUid = "";
        private String movedMessageId = "";
        private String movedTarget = "";
        private String syncedPreview = "邮件摘要";
        private String syncedContent = "邮件正文";
        private boolean remoteUnread = true;
        private boolean remoteStarred = false;
        private boolean failMessage;
        private boolean failMove;
        private List<MailAttachment> syncedAttachments = List.of();
        private int attachmentCalls;
        private int syncMessagesCalls;
        private int createFolderCalls;
        private int exportCalls;
        private int sendCalls;
        private int setStarredCalls;
        private int setSeenCalls;
        private int markAllSeenCalls;
        private int moveCalls = 0;
        private int messagesCalls = 0;

        @Override
        public void verify(MailConnectionSettings settings) {
            verified = settings;
        }

        @Override
        public List<com.pydlove.workcove.mail.domain.model.MailFolder> folders(
                MailConnectionSettings settings) {
            return List.of(
                    new MailFolder(
                            "收件箱",
                            "INBOX",
                            MailFolderRole.INBOX,
                            1,
                            1),
                    new MailFolder(
                            "待处理",
                            "待处理",
                            MailFolderRole.CUSTOM,
                            0,
                            0),
                    new MailFolder(
                            "已删除",
                            "已删除",
                            MailFolderRole.TRASH,
                            0,
                            0));
        }

        @Override
        public MailFolder createFolder(
                MailConnectionSettings settings,
                String name) {
            createFolderCalls += 1;
            return new MailFolder(
                    name,
                    name,
                    MailFolderRole.CUSTOM,
                    0,
                    0);
        }

        @Override
        public MailMessagePage messages(
                MailConnectionSettings settings,
                String folderPath,
                boolean flagged,
                int limit,
                int offset) {
            messagesCalls += 1;
            if ("42".equals(movedUid)
                    && "INBOX".equals(folderPath)) {
                return new MailMessagePage(List.of(), 0, offset, limit);
            }
            return new MailMessagePage(List.of(new MailMessageSummary(
                    folderPath,
                    "42",
                    "<message@example.com>",
                    "发件人",
                    "sender@example.com",
                    "测试邮件",
                    NOW,
                    "邮件摘要",
                    remoteUnread,
                    remoteStarred,
                    0)), 1, offset, limit);
        }

        @Override
        public List<MailSyncMessage> syncMessages(
                MailConnectionSettings settings,
                String folderPath) {
            syncMessagesCalls += 1;
            if ("42".equals(movedUid)
                    && "INBOX".equals(folderPath)) {
                return List.of();
            }
            return List.of(new MailSyncMessage(
                    new MailMessageSummary(
                            folderPath,
                            "42",
                            "<message@example.com>",
                            "发件人",
                            "sender@example.com",
                            "测试邮件",
                            NOW,
                            syncedPreview,
                            remoteUnread,
                            remoteStarred,
                            0),
                    new MailMessageDetail(
                            folderPath,
                            "42",
                            "<message@example.com>",
                            "发件人",
                            "sender@example.com",
                            List.of(),
                            List.of(),
                            "测试邮件",
                            NOW,
                            syncedContent,
                            false,
                            false,
                            syncedAttachments)));
        }

        @Override
        public MailMessageDetail message(
                MailConnectionSettings settings,
                String folderPath,
                String uid,
                String messageId) {
            if (failMessage) {
                throw new DomainException("邮箱服务暂时不可用");
            }
            readUid = uid;
            return new MailMessageDetail(
                    "INBOX",
                    uid,
                    "<message@example.com>",
                    "发件人",
                    "sender@example.com",
                    List.of(),
                    List.of(),
                    "测试邮件",
                    NOW,
                            "邮件正文",
                    false,
                    false,
                    List.of());
        }

        @Override
        public MailAttachmentContent attachment(
                MailConnectionSettings settings,
                String folderPath,
                String uid,
                String messageId,
                int attachmentIndex) {
            attachmentCalls += 1;
            return new MailAttachmentContent(
                    "report.txt",
                    "text/plain",
                    new byte[] { 1, 2, 3 });
        }

        @Override
        public void reply(
                MailConnectionSettings settings,
                MailMessageDetail source,
                String body) {
            replySource = source;
            replyBody = body;
        }

        @Override
        public void send(
                MailConnectionSettings settings,
                MailOutgoingMessage message) {
            sendCalls += 1;
        }

        @Override
        public void setStarred(
                MailConnectionSettings settings,
                String folderPath,
                String uid,
                boolean starred) {
            setStarredCalls += 1;
            remoteStarred = starred;
        }

        @Override
        public void setSeen(
                MailConnectionSettings settings,
                String folderPath,
                String uid,
                boolean seen) {
            setSeenCalls += 1;
            remoteUnread = !seen;
        }

        @Override
        public void markAllSeen(
                MailConnectionSettings settings,
                String folderPath) {
            markAllSeenCalls += 1;
            remoteUnread = false;
        }

        @Override
        public void move(
                MailConnectionSettings settings,
                String folderPath,
                String uid,
                String messageId,
                String targetFolderPath) {
            moveCalls += 1;
            if (failMove) {
                throw new DomainException("IMAP 暂时不可用");
            }
            movedUid = uid;
            movedMessageId = messageId;
            movedTarget = targetFolderPath;
        }

        @Override
        public MailExportedMessage export(
                MailConnectionSettings settings,
                String folderPath,
                String uid,
                String messageId) {
            exportCalls += 1;
            return new MailExportedMessage(
                    new byte[] {1},
                    "mail.eml");
        }
    }

    private static final class PassThroughCipher
            implements CredentialCipher {

        @Override
        public String encrypt(String rawValue) {
            return "encrypted:" + rawValue;
        }

        @Override
        public String decrypt(String encryptedValue) {
            return encryptedValue.replace("encrypted:", "");
        }
    }

    private static final class InMemoryRepository
            implements MailAccountRepository {

        private final List<MailAccount> accounts = new ArrayList<>();
        private long nextId = 1L;

        @Override
        public List<MailAccount> findAccounts(
                long ownerId,
                String workspaceId) {
            return accounts.stream()
                    .filter((account) ->
                            account.ownerId() == ownerId
                                    && account.workspaceId().equals(workspaceId))
                    .toList();
        }

        @Override
        public Optional<MailAccount> findAccount(
                long ownerId,
                String workspaceId,
                long accountId) {
            return accounts.stream()
                    .filter((account) ->
                            account.id() == accountId
                                    && account.ownerId() == ownerId
                                    && account.workspaceId().equals(workspaceId))
                    .findFirst();
        }

        @Override
        public Optional<MailAccount> findAccountByAddress(
                long ownerId,
                String workspaceId,
                String emailAddress) {
            return accounts.stream()
                    .filter((account) ->
                            account.ownerId() == ownerId
                                    && account.workspaceId().equals(workspaceId)
                                    && account.emailAddress().equals(emailAddress))
                    .findFirst();
        }

        @Override
        public MailAccount save(MailAccount account) {
            MailAccount saved = account.id() == null
                    ? new MailAccount(
                            nextId++,
                            account.ownerId(),
                            account.workspaceId(),
                            account.displayName(),
                            account.emailAddress(),
                            account.username(),
                            account.passwordCiphertext(),
                            account.imapHost(),
                            account.imapPort(),
                            account.imapSsl(),
                            account.smtpHost(),
                            account.smtpPort(),
                            account.smtpSsl(),
                            account.smtpAuth(),
                            account.createdAt(),
                            account.updatedAt())
                    : account;
            accounts.removeIf((item) -> item.id().equals(saved.id()));
            accounts.add(saved);
            return saved;
        }

        @Override
        public void delete(
                long ownerId,
                String workspaceId,
                long accountId) {
            accounts.removeIf((account) ->
                    account.id() == accountId
                            && account.ownerId() == ownerId
                            && account.workspaceId().equals(workspaceId));
        }
    }

    private static final class InMemoryRuleRepository
            implements MailRuleRepository {

        private final List<MailRule> rules = new ArrayList<>();
        private long nextId = 1L;

        @Override
        public List<MailRule> findRules(
                long ownerId,
                String workspaceId,
                long accountId) {
            return rules.stream()
                    .filter((rule) ->
                            rule.ownerId() == ownerId
                                    && rule.workspaceId().equals(workspaceId)
                                    && rule.accountId() == accountId)
                    .toList();
        }

        @Override
        public Optional<MailRule> findRule(
                long ownerId,
                String workspaceId,
                long accountId,
                long ruleId) {
            return rules.stream()
                    .filter((rule) ->
                            rule.id() != null
                                    && rule.id() == ruleId
                                    && rule.ownerId() == ownerId
                                    && rule.workspaceId().equals(workspaceId)
                                    && rule.accountId() == accountId)
                    .findFirst();
        }

        @Override
        public MailRule save(MailRule rule) {
            MailRule saved = rule.id() == null
                    ? new MailRule(
                            nextId++,
                            rule.ownerId(),
                            rule.workspaceId(),
                            rule.accountId(),
                            rule.name(),
                            rule.matchMode(),
                            rule.senderContains(),
                            rule.subjectContains(),
                            rule.requiresAttachment(),
                            rule.targetFolder(),
                            rule.enabled(),
                            rule.createdAt(),
                            rule.updatedAt())
                    : rule;
            rules.removeIf((item) ->
                    item.id() != null && item.id().equals(saved.id()));
            rules.add(saved);
            return saved;
        }

        @Override
        public void delete(
                long ownerId,
                String workspaceId,
                long accountId,
                long ruleId) {
            rules.removeIf((rule) ->
                    rule.id() != null
                            && rule.id() == ruleId
                            && rule.ownerId() == ownerId
                            && rule.workspaceId().equals(workspaceId)
                            && rule.accountId() == accountId);
        }
    }

    private static final class InMemoryCacheRepository
            implements MailCacheRepository {

        private List<MailFolder> folders = List.of();
        private final Map<String, Map<String, MailSyncMessage>> messages =
                new LinkedHashMap<>();
        private List<MailSearchResult> searchResults = List.of();
        private final List<TestRemoteOperation> remoteOperations =
                new ArrayList<>();
        private final Map<Long, MailExportedMessage> exportResults =
                new LinkedHashMap<>();
        private long nextRemoteOperationId = 1L;

        @Override
        public List<MailFolder> findFolders(
                long ownerId,
                String workspaceId,
                long accountId) {
            return folders;
        }

        @Override
        public void replaceFolders(
                long ownerId,
                String workspaceId,
                long accountId,
                List<MailFolder> folders,
                Instant syncedAt) {
            this.folders = List.copyOf(folders);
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
            List<MailMessageSummary> all = messages.values().stream()
                    .flatMap((items) -> items.values().stream())
                    .map(MailSyncMessage::summary)
                    .filter((message) ->
                            flagged
                                    ? message.starred()
                                    : message.folderPath().equals(folderPath))
                    .sorted((left, right) ->
                            right.receivedAt().compareTo(left.receivedAt()))
                    .toList();
            int start = Math.min(offset, all.size());
            int end = Math.min(start + limit, all.size());
            return new MailMessagePage(
                    all.subList(start, end),
                    all.size(),
                    offset,
                    limit);
        }

        @Override
        public List<MailSearchResult> searchMessages(
                long ownerId,
                String workspaceId,
                String query,
                int limit) {
            return searchResults.stream().limit(limit).toList();
        }

        @Override
        public Optional<MailMessageDetail> findMessage(
                long ownerId,
                String workspaceId,
                long accountId,
                String folderPath,
                String uid) {
            return Optional.ofNullable(messages.get(folderPath))
                    .map((items) -> items.get(uid))
                    .map(MailSyncMessage::detail);
        }

        @Override
        public void updateMessageDetail(
                long ownerId,
                String workspaceId,
                long accountId,
                String folderPath,
                MailMessageDetail detail,
                Instant syncedAt) {
            Map<String, MailSyncMessage> items =
                    messages.getOrDefault(folderPath, Map.of());
            MailSyncMessage current = items.get(detail.uid());
            if (current == null) return;
            items.put(
                    detail.uid(),
                    new MailSyncMessage(current.summary(), detail));
        }

        @Override
        public void updateMessagePreview(
                long ownerId,
                String workspaceId,
                long accountId,
                MailMessageSummary summary,
                Instant syncedAt) {
            Map<String, MailSyncMessage> items =
                    messages.getOrDefault(summary.folderPath(), Map.of());
            MailSyncMessage current = items.get(summary.uid());
            if (current == null) return;
            items.put(
                    summary.uid(),
                    new MailSyncMessage(summary, current.detail()));
        }

        @Override
        public void replaceMessages(
                long ownerId,
                String workspaceId,
                long accountId,
                String folderPath,
                List<MailSyncMessage> values,
                Instant syncedAt) {
            Map<String, MailSyncMessage> items = new LinkedHashMap<>();
            for (MailSyncMessage message : values) {
                if (hasPendingRemoteDelete(
                        folderPath,
                        message.summary().uid(),
                        message.summary().messageId())) {
                    continue;
                }
                MailSyncMessage adjusted =
                        applyPendingMessageState(folderPath, message);
                items.put(adjusted.summary().uid(), adjusted);
            }
            messages.put(folderPath, items);
        }

        @Override
        public void setStarred(
                long ownerId,
                String workspaceId,
                long accountId,
                String folderPath,
                String uid,
                boolean starred) {
            replaceFlag(folderPath, uid, starred, null);
        }

        @Override
        public void setSeen(
                long ownerId,
                String workspaceId,
                long accountId,
                String folderPath,
                String uid,
                boolean seen) {
            replaceFlag(folderPath, uid, null, seen);
        }

        @Override
        public void markAllSeen(
                long ownerId,
                String workspaceId,
                long accountId,
                String folderPath) {
            Map<String, MailSyncMessage> items =
                    messages.getOrDefault(folderPath, Map.of());
            items.replaceAll((uid, message) ->
                    replaceSummary(
                            message,
                            message.summary().starred(),
                            true));
        }

        @Override
        public void deleteMessage(
                long ownerId,
                String workspaceId,
                long accountId,
                String folderPath,
                String uid) {
            MailSyncMessage message =
                    messages.getOrDefault(folderPath, Map.of()).get(uid);
            messages.getOrDefault(folderPath, Map.of()).remove(uid);
            if (message != null) {
                decrementFolder(folderPath, message.summary().unread());
            }
        }

        @Override
        public void setStarredAndScheduleRemoteOperation(
                long ownerId,
                String workspaceId,
                long accountId,
                String folderPath,
                String uid,
                boolean starred,
                Instant now) {
            MailSyncMessage message =
                    messages.getOrDefault(folderPath, Map.of()).get(uid);
            if (message == null) return;
            replaceFlag(folderPath, uid, starred, null);
            addRemoteOperation(
                    ownerId,
                    workspaceId,
                    accountId,
                    MailRemoteOperationType.SET_STARRED,
                    folderPath,
                    "",
                    uid,
                    message.summary().messageId(),
                    starred,
                    null,
                    "",
                    now);
        }

        @Override
        public void setSeenAndScheduleRemoteOperation(
                long ownerId,
                String workspaceId,
                long accountId,
                String folderPath,
                String uid,
                boolean seen,
                Instant now) {
            MailSyncMessage message =
                    messages.getOrDefault(folderPath, Map.of()).get(uid);
            if (message == null || message.summary().unread() == !seen) {
                return;
            }
            replaceFlag(folderPath, uid, null, seen);
            folders = folders.stream()
                    .map((folder) -> folder.path().equals(folderPath)
                            ? new MailFolder(
                                    folder.name(),
                                    folder.path(),
                                    folder.role(),
                                    Math.max(
                                            0,
                                            folder.unreadCount()
                                                    + (seen ? -1 : 1)),
                                    folder.totalCount())
                            : folder)
                    .toList();
            addRemoteOperation(
                    ownerId,
                    workspaceId,
                    accountId,
                    MailRemoteOperationType.SET_SEEN,
                    folderPath,
                    "",
                    uid,
                    message.summary().messageId(),
                    seen,
                    null,
                    "",
                    now);
        }

        @Override
        public void markAllSeenAndScheduleRemoteOperation(
                long ownerId,
                String workspaceId,
                long accountId,
                String folderPath,
                Instant now) {
            markAllSeen(ownerId, workspaceId, accountId, folderPath);
            folders = folders.stream()
                    .map((folder) -> folder.path().equals(folderPath)
                            ? new MailFolder(
                                    folder.name(),
                                    folder.path(),
                                    folder.role(),
                                    0,
                                    folder.totalCount())
                            : folder)
                    .toList();
            addRemoteOperation(
                    ownerId,
                    workspaceId,
                    accountId,
                    MailRemoteOperationType.MARK_ALL_SEEN,
                    folderPath,
                    "",
                    "",
                    "",
                    true,
                    null,
                    "",
                    now);
        }

        @Override
        public void moveMessageAndScheduleRemoteOperation(
                long ownerId,
                String workspaceId,
                long accountId,
                String folderPath,
                String uid,
                String messageId,
                String targetFolderPath,
                Instant now) {
            MailSyncMessage message =
                    messages.getOrDefault(folderPath, Map.of()).get(uid);
            if (message == null) return;
            String effectiveMessageId =
                    message.summary().messageId().isBlank()
                            ? messageId
                            : message.summary().messageId();
            boolean unread = message.summary().unread();
            deleteMessage(
                    ownerId,
                    workspaceId,
                    accountId,
                    folderPath,
                    uid);
            folders = folders.stream()
                    .map((folder) -> folder.path().equals(targetFolderPath)
                            ? new MailFolder(
                                    folder.name(),
                                    folder.path(),
                                    folder.role(),
                                    folder.unreadCount() + (unread ? 1 : 0),
                                    folder.totalCount() + 1)
                            : folder)
                    .toList();
            addRemoteOperation(
                    ownerId,
                    workspaceId,
                    accountId,
                    MailRemoteOperationType.MOVE,
                    folderPath,
                    targetFolderPath,
                    uid,
                    effectiveMessageId,
                    false,
                    null,
                    "",
                    now);
        }

        @Override
        public MailFolder createFolderAndScheduleRemoteOperation(
                long ownerId,
                String workspaceId,
                long accountId,
                String name,
                Instant now) {
            MailFolder folder = new MailFolder(
                    name,
                    name,
                    MailFolderRole.CUSTOM,
                    0,
                    0);
            List<MailFolder> updated = new ArrayList<>(folders);
            updated.add(folder);
            folders = List.copyOf(updated);
            addRemoteOperation(
                    ownerId,
                    workspaceId,
                    accountId,
                    MailRemoteOperationType.CREATE_FOLDER,
                    name,
                    "",
                    "",
                    "",
                    false,
                    null,
                    "",
                    now);
            return folder;
        }

        @Override
        public void scheduleSendOperation(
                long ownerId,
                String workspaceId,
                long accountId,
                MailOutgoingMessage message,
                Instant now) {
            addRemoteOperation(
                    ownerId,
                    workspaceId,
                    accountId,
                    MailRemoteOperationType.SEND,
                    "",
                    "",
                    "",
                    "",
                    false,
                    message,
                    "",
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
            addRemoteOperation(
                    ownerId,
                    workspaceId,
                    accountId,
                    MailRemoteOperationType.REPLY,
                    folderPath,
                    "",
                    uid,
                    messageId,
                    false,
                    null,
                    body,
                    now);
        }

        @Override
        public void scheduleFetchDetailOperation(
                long ownerId,
                String workspaceId,
                long accountId,
                String folderPath,
                String uid,
                String messageId,
                Instant now) {
            boolean active = remoteOperations.stream().anyMatch((item) ->
                    item.operation.type()
                            == MailRemoteOperationType.FETCH_DETAIL
                            && item.operation.folderPath().equals(folderPath)
                            && item.operation.uid().equals(uid)
                            && ("PENDING".equals(item.status)
                            || "PROCESSING".equals(item.status)));
            if (active) return;
            addRemoteOperation(
                    ownerId,
                    workspaceId,
                    accountId,
                    MailRemoteOperationType.FETCH_DETAIL,
                    folderPath,
                    "",
                    uid,
                    messageId,
                    false,
                    null,
                    "",
                    now);
        }

        @Override
        public long scheduleFolderSyncOperation(
                long ownerId,
                String workspaceId,
                long accountId,
                String folderPath,
                boolean flagged,
                Instant now) {
            for (TestRemoteOperation item : remoteOperations) {
                if (item.operation.type()
                        == MailRemoteOperationType.SYNC_FOLDER
                        && item.operation.folderPath().equals(folderPath)
                        && item.operation.flagValue() == flagged
                        && ("PENDING".equals(item.status)
                        || "PROCESSING".equals(item.status))) {
                    return item.operation.id();
                }
            }
            return addRemoteOperation(
                    ownerId,
                    workspaceId,
                    accountId,
                    MailRemoteOperationType.SYNC_FOLDER,
                    folderPath,
                    "",
                    "",
                    "",
                    flagged,
                    null,
                    "",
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
            return addRemoteOperation(
                    ownerId,
                    workspaceId,
                    accountId,
                    MailRemoteOperationType.EXPORT,
                    folderPath,
                    "",
                    uid,
                    messageId,
                    false,
                    null,
                    "",
                    now);
        }

        @Override
        public Optional<MailRemoteOperationStatus> findRemoteOperationStatus(
                long ownerId,
                String workspaceId,
                long accountId,
                long operationId) {
            return remoteOperations.stream()
                    .filter((item) ->
                            item.operation.id() == operationId
                                    && item.operation.ownerId() == ownerId
                                    && item.operation.workspaceId()
                                    .equals(workspaceId)
                                    && item.operation.accountId() == accountId)
                    .map((item) -> new MailRemoteOperationStatus(
                            item.operation.id(),
                            item.operation.type().name(),
                            item.status,
                            item.operation.attempts(),
                            "FAILED".equals(item.status)
                                    ? "后台任务失败"
                                    : null))
                    .findFirst();
        }

        @Override
        public List<MailRemoteOperationStatus> findRemoteOperations(
                long ownerId,
                String workspaceId,
                long accountId,
                int limit) {
            return remoteOperations.stream()
                    .filter((item) ->
                            item.operation.ownerId() == ownerId
                                    && item.operation.workspaceId()
                                    .equals(workspaceId)
                                    && item.operation.accountId() == accountId)
                    .sorted((left, right) ->
                            Long.compare(
                                    right.operation.id(),
                                    left.operation.id()))
                    .limit(Math.max(1, limit))
                    .map((item) -> new MailRemoteOperationStatus(
                            item.operation.id(),
                            item.operation.type().name(),
                            item.status,
                            item.operation.attempts(),
                            "FAILED".equals(item.status)
                                    ? "后台任务失败"
                                    : null))
                    .toList();
        }

        @Override
        public boolean retryRemoteOperation(
                long ownerId,
                String workspaceId,
                long accountId,
                long operationId,
                Instant now) {
            for (int index = 0;
                 index < remoteOperations.size();
                 index += 1) {
                TestRemoteOperation item = remoteOperations.get(index);
                if (item.operation.id() == operationId
                        && "FAILED".equals(item.status)) {
                    remoteOperations.set(index, new TestRemoteOperation(
                            item.id,
                            item.operation,
                            "PENDING",
                            now));
                    return true;
                }
            }
            return false;
        }

        @Override
        public void storeExportResult(
                long operationId,
                MailExportedMessage exported,
                Instant now) {
            exportResults.put(operationId, exported);
        }

        @Override
        public Optional<MailExportedMessage> findExportResult(
                long ownerId,
                String workspaceId,
                long accountId,
                long operationId) {
            return Optional.ofNullable(exportResults.get(operationId));
        }

        @Override
        public List<MailRemoteOperation> findDueRemoteOperations(
                Instant now,
                int limit) {
            return remoteOperations.stream()
                    .filter((item) ->
                            "PENDING".equals(item.status)
                                    && !item.nextAttemptAt.isAfter(now))
                    .limit(Math.max(1, limit))
                    .map((item) -> item.operation)
                    .toList();
        }

        @Override
        public boolean claimRemoteOperation(
                long operationId,
                Instant now) {
            for (int index = 0;
                 index < remoteOperations.size();
                 index += 1) {
                TestRemoteOperation item = remoteOperations.get(index);
                if (item.operation.id() != operationId
                        || !"PENDING".equals(item.status)) {
                    continue;
                }
                MailRemoteOperation operation = item.operation;
                remoteOperations.set(index, new TestRemoteOperation(
                        item.id,
                        new MailRemoteOperation(
                                operation.id(),
                                operation.ownerId(),
                                operation.workspaceId(),
                                operation.accountId(),
                                operation.type(),
                                operation.folderPath(),
                                operation.targetFolderPath(),
                                operation.uid(),
                                operation.messageId(),
                                operation.flagValue(),
                                operation.outgoingMessage(),
                                operation.replyBody(),
                                operation.attempts() + 1),
                        "PROCESSING",
                        item.nextAttemptAt));
                return true;
            }
            return false;
        }

        @Override
        public void markRemoteOperationSucceeded(
                long operationId,
                Instant now) {
            updateRemoteOperation(operationId, "SUCCEEDED", now);
        }

        @Override
        public void markRemoteOperationFailed(
                long operationId,
                String error,
                Instant nextAttemptAt,
                boolean terminal,
                Instant now) {
            updateRemoteOperation(
                    operationId,
                    terminal ? "FAILED" : "PENDING",
                    nextAttemptAt);
        }

        private boolean hasPendingRemoteDelete(
                String folderPath,
                String uid,
                String messageId) {
            return remoteOperations.stream()
                    .filter((item) ->
                            !"SUCCEEDED".equals(item.status)
                                    && item.operation.type()
                                    == MailRemoteOperationType.MOVE
                                    && item.operation.folderPath()
                                    .equals(folderPath))
                    .anyMatch((item) ->
                            !item.operation.messageId().isBlank()
                                    && !messageId.isBlank()
                                    ? item.operation.messageId()
                                    .equals(messageId)
                                    : item.operation.uid().equals(uid));
        }

        private MailSyncMessage applyPendingMessageState(
                String folderPath,
                MailSyncMessage message) {
            boolean unread = message.summary().unread();
            boolean starred = message.summary().starred();
            for (TestRemoteOperation item : remoteOperations) {
                MailRemoteOperation operation = item.operation;
                if ("SUCCEEDED".equals(item.status)
                        || !operation.folderPath().equals(folderPath)) {
                    continue;
                }
                if (operation.type()
                        == MailRemoteOperationType.MARK_ALL_SEEN) {
                    unread = false;
                    continue;
                }
                boolean sameMessage =
                        !operation.messageId().isBlank()
                                && !message.summary().messageId().isBlank()
                                ? operation.messageId().equals(
                                message.summary().messageId())
                                : operation.uid().equals(
                                message.summary().uid());
                if (!sameMessage) continue;
                if (operation.type()
                        == MailRemoteOperationType.SET_SEEN) {
                    unread = !operation.flagValue();
                } else if (operation.type()
                        == MailRemoteOperationType.SET_STARRED) {
                    starred = operation.flagValue();
                }
            }
            if (unread == message.summary().unread()
                    && starred == message.summary().starred()) {
                return message;
            }
            MailMessageSummary summary = message.summary();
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
                    message.detail());
        }

        private void decrementFolder(String folderPath, boolean unread) {
            folders = folders.stream()
                    .map((folder) -> folder.path().equals(folderPath)
                            ? new MailFolder(
                                    folder.name(),
                                    folder.path(),
                                    folder.role(),
                                    Math.max(
                                            0,
                                            folder.unreadCount()
                                                    - (unread ? 1 : 0)),
                                    Math.max(0, folder.totalCount() - 1))
                            : folder)
                    .toList();
        }

        private long addRemoteOperation(
                long ownerId,
                String workspaceId,
                long accountId,
                MailRemoteOperationType type,
                String folderPath,
                String targetFolderPath,
                String uid,
                String messageId,
                boolean flagValue,
                MailOutgoingMessage outgoingMessage,
                String replyBody,
                Instant now) {
            long operationId = nextRemoteOperationId++;
            remoteOperations.add(new TestRemoteOperation(
                    operationId,
                    new MailRemoteOperation(
                            operationId,
                            ownerId,
                            workspaceId,
                            accountId,
                            type,
                            folderPath,
                            targetFolderPath,
                            uid,
                            messageId,
                            flagValue,
                            outgoingMessage,
                            replyBody,
                            0),
                    "PENDING",
                    now));
            return operationId;
        }

        private void updateRemoteOperation(
                long operationId,
                String status,
                Instant nextAttemptAt) {
            for (int index = 0;
                 index < remoteOperations.size();
                 index += 1) {
                TestRemoteOperation item = remoteOperations.get(index);
                if (item.operation.id() != operationId) continue;
                remoteOperations.set(index, new TestRemoteOperation(
                        item.id,
                        item.operation,
                        status,
                        nextAttemptAt));
                return;
            }
        }

        private void replaceFlag(
                String folderPath,
                String uid,
                Boolean starred,
                Boolean seen) {
            Map<String, MailSyncMessage> items =
                    messages.getOrDefault(folderPath, Map.of());
            MailSyncMessage current = items.get(uid);
            if (current == null) return;
            items.put(uid, replaceSummary(
                    current,
                    starred == null ? current.summary().starred() : starred,
                    seen == null ? !current.summary().unread() : seen));
        }

        private MailSyncMessage replaceSummary(
                MailSyncMessage current,
                boolean starred,
                boolean seen) {
            MailMessageSummary summary = current.summary();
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
                            !seen,
                            starred,
                            summary.attachmentCount()),
                    current.detail());
        }

        private static final class TestRemoteOperation {
            private final long id;
            private final MailRemoteOperation operation;
            private final String status;
            private final Instant nextAttemptAt;

            private TestRemoteOperation(
                    long id,
                    MailRemoteOperation operation,
                    String status,
                    Instant nextAttemptAt) {
                this.id = id;
                this.operation = operation;
                this.status = status;
                this.nextAttemptAt = nextAttemptAt;
            }
        }
    }
}
