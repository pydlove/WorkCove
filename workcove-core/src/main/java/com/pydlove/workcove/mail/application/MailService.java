package com.pydlove.workcove.mail.application;

import com.pydlove.workcove.development.domain.port.CredentialCipher;
import com.pydlove.workcove.mail.application.command.MailAccountCommand;
import com.pydlove.workcove.mail.application.command.MailRuleCommand;
import com.pydlove.workcove.mail.application.query.MailAccountView;
import com.pydlove.workcove.mail.domain.model.MailAccount;
import com.pydlove.workcove.mail.domain.model.MailAttachmentContent;
import com.pydlove.workcove.mail.domain.model.MailConnectionSettings;
import com.pydlove.workcove.mail.domain.model.MailExportRequestResult;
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
import com.pydlove.workcove.mail.domain.model.MailRule;
import com.pydlove.workcove.mail.domain.model.MailRuleMatchMode;
import com.pydlove.workcove.mail.domain.model.MailSearchResult;
import com.pydlove.workcove.mail.domain.model.MailSyncMessage;
import com.pydlove.workcove.mail.domain.model.MailSyncResult;
import com.pydlove.workcove.mail.domain.port.MailGateway;
import com.pydlove.workcove.mail.domain.repository.MailAccountRepository;
import com.pydlove.workcove.mail.domain.repository.MailCacheRepository;
import com.pydlove.workcove.mail.domain.repository.MailRuleRepository;
import com.pydlove.workcove.shared.domain.DomainException;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.regex.Pattern;

public class MailService {

    private static final int MAX_REMOTE_OPERATION_ATTEMPTS = 10;
    private static final int DEFAULT_REMOTE_OPERATION_BATCH_SIZE = 20;
    private static final Pattern EMAIL_PATTERN = Pattern.compile(
            "^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$");
    private static final Pattern WORKSPACE_PATTERN = Pattern.compile(
            "[A-Za-z0-9_-]{1,64}");

    private final MailAccountRepository repository;
    private final MailCacheRepository cacheRepository;
    private final MailRuleRepository ruleRepository;
    private final MailGateway gateway;
    private final CredentialCipher credentialCipher;
    private final Clock clock;

    public MailService(
            MailAccountRepository repository,
            MailCacheRepository cacheRepository,
            MailRuleRepository ruleRepository,
            MailGateway gateway,
            CredentialCipher credentialCipher,
            Clock clock) {
        this.repository = Objects.requireNonNull(repository);
        this.cacheRepository = Objects.requireNonNull(cacheRepository);
        this.ruleRepository = Objects.requireNonNull(ruleRepository);
        this.gateway = Objects.requireNonNull(gateway);
        this.credentialCipher = Objects.requireNonNull(credentialCipher);
        this.clock = Objects.requireNonNull(clock);
    }

    public List<MailAccountView> accounts(
            long ownerId,
            String rawWorkspaceId) {
        String workspaceId = workspaceId(rawWorkspaceId);
        return repository.findAccounts(ownerId, workspaceId).stream()
                .map(MailAccountView::from)
                .toList();
    }

    public MailAccountView saveAccount(
            long ownerId,
            String rawWorkspaceId,
            MailAccountCommand command) {
        String workspaceId = workspaceId(rawWorkspaceId);
        if (command == null) {
            throw new DomainException("请输入邮箱配置");
        }
        String displayName = required(
                command.displayName(),
                "请输入账号名称",
                120);
        if (containsControlCharacter(displayName)) {
            throw new DomainException("账号名称包含无效字符");
        }
        String emailAddress = email(command.emailAddress());
        String username = required(
                command.username(),
                "请输入邮箱用户名",
                320);
        if (containsControlCharacter(username)) {
            throw new DomainException("邮箱用户名包含无效字符");
        }
        String imapHost = host(command.imapHost(), "请输入收件服务器");
        String smtpHost = host(command.smtpHost(), "请输入发件服务器");
        port(command.imapPort(), "收件端口无效");
        port(command.smtpPort(), "发件端口无效");

        MailAccount byAddress = repository.findAccountByAddress(
                ownerId,
                workspaceId,
                emailAddress).orElse(null);
        MailAccount existing = command.id() == null
                ? byAddress
                : repository.findAccount(
                        ownerId,
                        workspaceId,
                        command.id())
                .orElseThrow(() -> new DomainException(
                        "邮箱账号不存在或无权访问"));
        if (byAddress != null
                && existing != null
                && !byAddress.id().equals(existing.id())) {
            throw new DomainException("当前工作空间已添加这个邮箱");
        }
        String password = command.password() == null
                ? ""
                : command.password();
        if (password.isBlank() && existing != null) {
            password = credentialCipher.decrypt(
                    existing.passwordCiphertext());
        }
        if (password.isBlank()) {
            throw new DomainException("请输入邮箱授权码或密码");
        }
        if (password.length() > 1024) {
            throw new DomainException("邮箱密码过长");
        }

        Instant now = clock.instant();
        MailAccount saved = repository.save(new MailAccount(
                existing == null ? null : existing.id(),
                ownerId,
                workspaceId,
                displayName,
                emailAddress,
                username,
                credentialCipher.encrypt(password),
                imapHost,
                command.imapPort(),
                command.imapSsl(),
                smtpHost,
                command.smtpPort(),
                command.smtpSsl(),
                command.smtpAuth(),
                existing == null ? now : existing.createdAt(),
                now));
        return MailAccountView.from(saved);
    }

    public void deleteAccount(
            long ownerId,
            String rawWorkspaceId,
            long accountId) {
        String workspaceId = workspaceId(rawWorkspaceId);
        requireAccount(ownerId, workspaceId, accountId);
        repository.delete(ownerId, workspaceId, accountId);
    }

    public MailMessagePage messages(
            long ownerId,
            String rawWorkspaceId,
            long accountId,
            String rawFolderPath,
            boolean flagged,
            int limit,
            int offset) {
        if (limit < 1 || limit > 200) {
            throw new DomainException("邮件数量必须在 1 到 200 之间");
        }
        if (offset < 0 || offset > 100_000) {
            throw new DomainException("邮件页码无效");
        }
        String workspaceId = workspaceId(rawWorkspaceId);
        String folder = folderPath(rawFolderPath);
        requireAccount(ownerId, workspaceId, accountId);
        // Listing is a local-cache query. Remote IMAP work belongs to sync.
        return cacheRepository.findMessages(
                ownerId,
                workspaceId,
                accountId,
                folder,
                flagged,
                limit,
                offset);
    }

    public MailMessagePage checkInbox(
            long ownerId,
            String rawWorkspaceId,
            long accountId,
            int limit) {
        if (limit < 1 || limit > 50) {
            throw new DomainException("邮件检查数量必须在 1 到 50 之间");
        }
        String workspaceId = workspaceId(rawWorkspaceId);
        requireAccount(ownerId, workspaceId, accountId);
        cacheRepository.scheduleFolderSyncOperation(
                ownerId,
                workspaceId,
                accountId,
                "INBOX",
                false,
                clock.instant());
        return cacheRepository.findMessages(
                ownerId,
                workspaceId,
                accountId,
                "INBOX",
                false,
                limit,
                0);
    }

    public List<MailSearchResult> searchMessages(
            long ownerId,
            String rawWorkspaceId,
            String rawQuery,
            int limit) {
        String query = required(
                rawQuery,
                "请输入邮件搜索关键词",
                200);
        if (containsControlCharacter(query)) {
            throw new DomainException("邮件搜索关键词包含无效字符");
        }
        if (limit < 1 || limit > 50) {
            throw new DomainException("邮件搜索结果数量必须在 1 到 50 之间");
        }
        String workspaceId = workspaceId(rawWorkspaceId);
        return cacheRepository.searchMessages(
                ownerId,
                workspaceId,
                query,
                limit);
    }

    public List<MailFolder> folders(
            long ownerId,
            String rawWorkspaceId,
            long accountId) {
        String workspaceId = workspaceId(rawWorkspaceId);
        requireAccount(ownerId, workspaceId, accountId);
        List<MailFolder> cached = cacheRepository.findFolders(
                ownerId,
                workspaceId,
                accountId);
        if (!cached.isEmpty()) return cached;
        return List.of(new MailFolder(
                "收件箱",
                "INBOX",
                MailFolderRole.INBOX,
                0,
                0));
    }

    public MailSyncResult sync(
            long ownerId,
            String rawWorkspaceId,
            long accountId,
            String rawFolderPath,
            boolean flagged) {
        String workspaceId = workspaceId(rawWorkspaceId);
        String requestedFolder = folderPath(rawFolderPath);
        requireAccount(ownerId, workspaceId, accountId);
        List<MailFolder> folders = cacheRepository.findFolders(
                ownerId,
                workspaceId,
                accountId);
        if (!flagged
                && !"INBOX".equalsIgnoreCase(requestedFolder)
                && folders.stream().noneMatch(
                (folder) -> folder.path().equals(requestedFolder))) {
            throw new DomainException("邮件目录不存在，请刷新目录");
        }
        Instant queuedAt = clock.instant();
        long operationId =
                cacheRepository.scheduleFolderSyncOperation(
                        ownerId,
                        workspaceId,
                        accountId,
                        requestedFolder,
                        flagged,
                        queuedAt);
        return new MailSyncResult(
                folders.size(),
                0,
                queuedAt,
                operationId,
                true);
    }

    private MailSyncResult syncRemoteOperation(
            MailRemoteOperation operation,
            MailConnection account) {
        long ownerId = operation.ownerId();
        String workspaceId = operation.workspaceId();
        long accountId = operation.accountId();
        String requestedFolder = operation.folderPath();
        boolean flagged = operation.flagValue();
        Instant syncedAt = clock.instant();
        List<MailFolder> folders = gateway.folders(account.settings());
        List<MailFolder> physicalFolders = folders.stream()
                .filter((folder) -> folder.role()
                        != MailFolderRole.FLAGGED)
                .toList();
        List<String> folderPaths;
        if (flagged) {
            folderPaths = physicalFolders.stream()
                    .map(MailFolder::path)
                    .toList();
        } else {
            boolean exists = physicalFolders.stream()
                    .anyMatch((folder) ->
                            folder.path().equals(requestedFolder));
            if (!exists) {
                throw new DomainException("邮件目录不存在，请刷新目录");
            }
            folderPaths = List.of(requestedFolder);
        }

        cacheRepository.replaceFolders(
                ownerId,
                workspaceId,
                accountId,
                folders,
                syncedAt);
        int messageCount = 0;
        for (String path : folderPaths) {
            List<MailSyncMessage> messages = gateway.syncMessages(
                    account.settings(),
                    path);
            cacheRepository.replaceMessages(
                    ownerId,
                    workspaceId,
                    accountId,
                    path,
                    messages,
                    syncedAt);
            messageCount += messages.size();
            if ("INBOX".equalsIgnoreCase(path)) {
                applyInboxRules(
                        ownerId,
                        workspaceId,
                        accountId,
                        syncedAt);
            }
        }
        return new MailSyncResult(
                folders.size(),
                messageCount,
                syncedAt,
                operation.id(),
                false);
    }

    public MailFolder createFolder(
            long ownerId,
            String rawWorkspaceId,
            long accountId,
            String rawName) {
        String name = required(rawName, "请输入文件夹名称", 120);
        if (containsControlCharacter(name)
                || name.contains("/")
                || name.contains("\\")) {
            throw new DomainException("文件夹名称包含无效字符");
        }
        String workspaceId = workspaceId(rawWorkspaceId);
        requireAccount(ownerId, workspaceId, accountId);
        boolean exists = cacheRepository.findFolders(
                        ownerId,
                        workspaceId,
                        accountId).stream()
                .anyMatch((folder) -> folder.path().equals(name)
                        || folder.name().equalsIgnoreCase(name));
        if (exists) {
            throw new DomainException("同名邮件文件夹已经存在");
        }
        return cacheRepository.createFolderAndScheduleRemoteOperation(
                ownerId,
                workspaceId,
                accountId,
                name,
                clock.instant());
    }

    public List<MailRule> rules(
            long ownerId,
            String rawWorkspaceId,
            long accountId) {
        String workspaceId = workspaceId(rawWorkspaceId);
        requireAccount(ownerId, workspaceId, accountId);
        return ruleRepository.findRules(
                ownerId,
                workspaceId,
                accountId);
    }

    public MailRule saveRule(
            long ownerId,
            String rawWorkspaceId,
            long accountId,
            MailRuleCommand command) {
        if (command == null) {
            throw new DomainException("请输入邮件规则");
        }
        String workspaceId = workspaceId(rawWorkspaceId);
        requireAccount(ownerId, workspaceId, accountId);
        String name = required(
                command.name(),
                "请输入规则名称",
                120);
        String senderContains = optionalText(
                command.senderContains(),
                "发件人条件",
                320);
        String subjectContains = optionalText(
                command.subjectContains(),
                "主题条件",
                500);
        if (senderContains.isBlank()
                && subjectContains.isBlank()
                && !command.requiresAttachment()) {
            throw new DomainException("请至少设置一个匹配条件");
        }
        String targetFolder = required(
                command.targetFolder(),
                "请选择目标文件夹",
                1024);
        if ("__FLAGGED__".equals(targetFolder)) {
            throw new DomainException("不能将规则目标设置为星标目录");
        }
        boolean targetExists = cacheRepository.findFolders(
                        ownerId,
                        workspaceId,
                        accountId).stream()
                .anyMatch((folder) -> folder.path().equals(targetFolder));
        if (!targetExists) {
            throw new DomainException("目标邮件文件夹不存在");
        }
        MailRule existing = command.id() == null
                ? null
                : ruleRepository.findRule(
                        ownerId,
                        workspaceId,
                        accountId,
                        command.id())
                .orElseThrow(() -> new DomainException(
                        "邮件规则不存在或无权访问"));
        if (existing == null
                && ruleRepository.findRules(
                        ownerId,
                        workspaceId,
                        accountId).size() >= 50) {
            throw new DomainException("每个邮箱最多设置 50 条规则");
        }
        Instant now = clock.instant();
        return ruleRepository.save(new MailRule(
                existing == null ? null : existing.id(),
                ownerId,
                workspaceId,
                accountId,
                name,
                matchMode(command.matchMode()),
                senderContains,
                subjectContains,
                command.requiresAttachment(),
                targetFolder,
                command.enabled(),
                existing == null ? now : existing.createdAt(),
                now));
    }

    public void deleteRule(
            long ownerId,
            String rawWorkspaceId,
            long accountId,
            long ruleId) {
        String workspaceId = workspaceId(rawWorkspaceId);
        requireAccount(ownerId, workspaceId, accountId);
        if (ruleRepository.findRule(
                ownerId,
                workspaceId,
                accountId,
                ruleId).isEmpty()) {
            throw new DomainException("邮件规则不存在或无权访问");
        }
        ruleRepository.delete(
                ownerId,
                workspaceId,
                accountId,
                ruleId);
    }

    public MailMessageDetail message(
            long ownerId,
            String rawWorkspaceId,
            long accountId,
            String rawFolderPath,
            String uid) {
        String value = uid(uid);
        String workspaceId = workspaceId(rawWorkspaceId);
        requireAccount(ownerId, workspaceId, accountId);
        String valueFolderPath = folderPath(rawFolderPath);
        MailMessageDetail cached = cacheRepository.findMessage(
                ownerId,
                workspaceId,
                accountId,
                valueFolderPath,
                value)
                .orElseThrow(() -> new DomainException(
                        "邮件不存在或尚未同步"));
        if (detailCached(cached)) return cached;
        cacheRepository.scheduleFetchDetailOperation(
                ownerId,
                workspaceId,
                accountId,
                valueFolderPath,
                value,
                cached.messageId(),
                clock.instant());
        return cached;
    }

    public MailAttachmentContent attachment(
            long ownerId,
            String rawWorkspaceId,
            long accountId,
            String rawFolderPath,
            String uid,
            int attachmentIndex) {
        String value = uid(uid);
        String workspaceId = workspaceId(rawWorkspaceId);
        String folderPath = folderPath(rawFolderPath);
        MailConnection connection = connection(
                ownerId,
                workspaceId,
                accountId);
        MailMessageDetail message = cacheRepository.findMessage(
                ownerId,
                workspaceId,
                accountId,
                folderPath,
                value)
                .orElseThrow(() -> new DomainException(
                        "邮件不存在或尚未同步"));
        if (attachmentIndex < 0
                || attachmentIndex >= message.attachments().size()) {
            throw new DomainException("附件不存在或已被删除");
        }
        return gateway.attachment(
                connection.settings(),
                folderPath,
                value,
                message.messageId(),
                attachmentIndex);
    }

    public void reply(
            long ownerId,
            String rawWorkspaceId,
            long accountId,
            String rawFolderPath,
            String uid,
            String rawBody) {
        String value = uid(uid);
        String body = required(rawBody, "请输入回复内容", 10_000);
        String workspaceId = workspaceId(rawWorkspaceId);
        String folderPath = folderPath(rawFolderPath);
        requireAccount(ownerId, workspaceId, accountId);
        MailMessageDetail source = cacheRepository.findMessage(
                ownerId,
                workspaceId,
                accountId,
                folderPath,
                value)
                .orElseThrow(() -> new DomainException(
                        "邮件不存在或尚未同步"));
        cacheRepository.scheduleReplyOperation(
                ownerId,
                workspaceId,
                accountId,
                folderPath,
                value,
                source.messageId(),
                body,
                clock.instant());
    }

    public void setStarred(
            long ownerId,
            String rawWorkspaceId,
            long accountId,
            String rawFolderPath,
            String uid,
            boolean starred) {
        String value = uid(uid);
        String workspaceId = workspaceId(rawWorkspaceId);
        String folderPath = folderPath(rawFolderPath);
        requireAccount(ownerId, workspaceId, accountId);
        cacheRepository.setStarredAndScheduleRemoteOperation(
                ownerId,
                workspaceId,
                accountId,
                folderPath,
                value,
                starred,
                clock.instant());
    }

    public void send(
            long ownerId,
            String rawWorkspaceId,
            long accountId,
            MailOutgoingMessage message) {
        if (message == null) {
            throw new DomainException("请输入邮件内容");
        }
        List<MailRecipient> to = recipients(
                message.to(),
                "请至少填写一个收件人");
        List<MailRecipient> cc = recipients(message.cc(), "");
        String subject = message.subject() == null
                ? ""
                : message.subject().trim();
        if (subject.length() > 500
                || subject.contains("\n")
                || subject.contains("\r")) {
            throw new DomainException("邮件主题无效");
        }
        String plain = message.plainBody() == null
                ? ""
                : message.plainBody();
        String html = message.htmlBody() == null
                ? ""
                : message.htmlBody();
        if (plain.isBlank() && html.isBlank()) {
            throw new DomainException("请输入邮件正文");
        }
        if (plain.length() > 200_000 || html.length() > 1_000_000) {
            throw new DomainException("邮件正文过长");
        }
        String inReplyTo = message.inReplyTo() == null
                ? ""
                : message.inReplyTo().trim();
        if (inReplyTo.length() > 998
                || inReplyTo.contains("\n")
                || inReplyTo.contains("\r")) {
            throw new DomainException("回复邮件头无效");
        }
        String workspaceId = workspaceId(rawWorkspaceId);
        requireAccount(ownerId, workspaceId, accountId);
        cacheRepository.scheduleSendOperation(
                ownerId,
                workspaceId,
                accountId,
                new MailOutgoingMessage(
                        to,
                        cc,
                        subject.isBlank() ? "(无主题)" : subject,
                        plain,
                        html,
                        inReplyTo,
                        message.readReceipt()),
                clock.instant());
    }

    public void setSeen(
            long ownerId,
            String rawWorkspaceId,
            long accountId,
            String rawFolderPath,
            String uid,
            boolean seen) {
        String value = uid(uid);
        String workspaceId = workspaceId(rawWorkspaceId);
        String folderPath = folderPath(rawFolderPath);
        requireAccount(ownerId, workspaceId, accountId);
        cacheRepository.setSeenAndScheduleRemoteOperation(
                ownerId,
                workspaceId,
                accountId,
                folderPath,
                value,
                seen,
                clock.instant());
    }

    public void markAllSeen(
            long ownerId,
            String rawWorkspaceId,
            long accountId,
            String rawFolderPath) {
        String workspaceId = workspaceId(rawWorkspaceId);
        String folderPath = folderPath(rawFolderPath);
        requireAccount(ownerId, workspaceId, accountId);
        cacheRepository.markAllSeenAndScheduleRemoteOperation(
                ownerId,
                workspaceId,
                accountId,
                folderPath,
                clock.instant());
    }

    public void move(
            long ownerId,
            String rawWorkspaceId,
            long accountId,
            String rawFolderPath,
            String uid,
            String messageId,
            String rawTargetFolderPath) {
        String value = uid(uid);
        String targetFolder = folderPath(rawTargetFolderPath);
        if ("__FLAGGED__".equals(targetFolder)) {
            throw new DomainException("不能移动到星标虚拟目录");
        }
        String workspaceId = workspaceId(rawWorkspaceId);
        String sourceFolderPath = folderPath(rawFolderPath);
        String valueMessageId = messageId(messageId);
        requireAccount(ownerId, workspaceId, accountId);
        List<MailFolder> folders = cacheRepository.findFolders(
                ownerId,
                workspaceId,
                accountId);
        MailFolder target = folders.stream()
                .filter((folder) -> folder.path().equals(targetFolder))
                .findFirst()
                .orElseThrow(() -> new DomainException(
                        "目标邮件文件夹不存在"));
        if (target.role() == MailFolderRole.FLAGGED) {
            throw new DomainException("不能移动到星标虚拟目录");
        }
        if (target.path().equals(sourceFolderPath)) {
            throw new DomainException("邮件已经在目标目录中");
        }
        cacheRepository.moveMessageAndScheduleRemoteOperation(
                ownerId,
                workspaceId,
                accountId,
                sourceFolderPath,
                value,
                valueMessageId,
                target.path(),
                clock.instant());
    }

    public void deleteMessage(
            long ownerId,
            String rawWorkspaceId,
            long accountId,
            String rawFolderPath,
            String uid,
            String messageId) {
        String workspaceId = workspaceId(rawWorkspaceId);
        String sourceFolderPath = folderPath(rawFolderPath);
        String value = uid(uid);
        String valueMessageId = messageId(messageId);
        requireAccount(ownerId, workspaceId, accountId);
        MailFolder trash = cacheRepository.findFolders(
                        ownerId,
                        workspaceId,
                        accountId).stream()
                .filter((folder) -> folder.role() == MailFolderRole.TRASH)
                .findFirst()
                .orElseThrow(() -> new DomainException(
                        "当前邮箱没有可用的“已删除”目录"));
        if (trash.path().equals(sourceFolderPath)) {
            throw new DomainException("邮件已经在已删除目录中");
        }
        move(
                ownerId,
                workspaceId,
                accountId,
                sourceFolderPath,
                value,
                valueMessageId,
                trash.path());
    }

    public int processRemoteOperations() {
        return processRemoteOperations(DEFAULT_REMOTE_OPERATION_BATCH_SIZE);
    }

    public int processRemoteOperations(int limit) {
        int batchSize = Math.min(100, Math.max(1, limit));
        Instant startedAt = clock.instant();
        List<MailRemoteOperation> due =
                cacheRepository.findDueRemoteOperations(
                        startedAt,
                        batchSize);
        int completed = 0;
        for (MailRemoteOperation operation : due) {
            if (!cacheRepository.claimRemoteOperation(
                    operation.id(),
                    clock.instant())) {
                continue;
            }
            try {
                MailConnection account = connection(
                        operation.ownerId(),
                        operation.workspaceId(),
                        operation.accountId());
                executeRemoteOperation(operation, account);
                cacheRepository.markRemoteOperationSucceeded(
                        operation.id(),
                        clock.instant());
                completed += 1;
                refreshCacheAfterRemoteOperation(operation, account);
            } catch (RuntimeException exception) {
                int attempts = operation.attempts() + 1;
                boolean terminal =
                        attempts >= MAX_REMOTE_OPERATION_ATTEMPTS;
                Duration retryDelay = Duration.ofSeconds(
                        Math.min(
                                3600,
                                5L << Math.min(attempts - 1, 10)));
                Instant now = clock.instant();
                cacheRepository.markRemoteOperationFailed(
                        operation.id(),
                        remoteError(exception),
                        now.plus(retryDelay),
                        terminal,
                        now);
            }
        }
        return completed;
    }

    private void refreshCacheAfterRemoteOperation(
            MailRemoteOperation operation,
            MailConnection account) {
        String folderPath = switch (operation.type()) {
            case MOVE, CREATE_FOLDER -> operation.targetFolderPath().isBlank()
                    ? operation.folderPath()
                    : operation.targetFolderPath();
            case SEND, REPLY -> "SENT";
            default -> "";
        };
        if (folderPath.isBlank()) return;
        try {
            List<MailFolder> folders = gateway.folders(account.settings());
            Instant now = clock.instant();
            cacheRepository.replaceFolders(
                    operation.ownerId(),
                    operation.workspaceId(),
                    operation.accountId(),
                    folders,
                    now);
            String resolvedPath = "SENT".equals(folderPath)
                    ? folders.stream()
                            .filter((folder) ->
                                    folder.role() == MailFolderRole.SENT)
                            .map(MailFolder::path)
                            .findFirst()
                            .orElse("")
                    : folderPath;
            if (resolvedPath.isBlank()) return;
            cacheRepository.replaceMessages(
                    operation.ownerId(),
                    operation.workspaceId(),
                    operation.accountId(),
                    resolvedPath,
                    gateway.syncMessages(
                            account.settings(),
                            resolvedPath),
                    now);
        } catch (RuntimeException ignored) {
            // The queued operation already succeeded; cache refresh is best effort.
        }
    }

    private void executeRemoteOperation(
            MailRemoteOperation operation,
            MailConnection account) {
        switch (operation.type()) {
            case MOVE -> gateway.move(
                    account.settings(),
                    operation.folderPath(),
                    operation.uid(),
                    operation.messageId(),
                    operation.targetFolderPath());
            case SET_SEEN -> gateway.setSeen(
                    account.settings(),
                    operation.folderPath(),
                    operation.uid(),
                    operation.flagValue());
            case MARK_ALL_SEEN -> gateway.markAllSeen(
                    account.settings(),
                    operation.folderPath());
            case SET_STARRED -> gateway.setStarred(
                    account.settings(),
                    operation.folderPath(),
                    operation.uid(),
                    operation.flagValue());
            case CREATE_FOLDER -> gateway.createFolder(
                    account.settings(),
                    operation.folderPath());
            case FETCH_DETAIL -> {
                MailMessageDetail detail = gateway.message(
                        account.settings(),
                        operation.folderPath(),
                        operation.uid(),
                        operation.messageId());
                if (!detailCached(detail)) {
                    detail = new MailMessageDetail(
                            detail.folderPath(),
                            detail.uid(),
                            detail.messageId(),
                            detail.fromName(),
                            detail.fromAddress(),
                            detail.to(),
                            detail.cc(),
                            detail.subject(),
                            detail.receivedAt(),
                            "这封邮件没有正文内容",
                            false,
                            detail.starred(),
                            detail.attachments());
                }
                cacheRepository.updateMessageDetail(
                        operation.ownerId(),
                        operation.workspaceId(),
                        operation.accountId(),
                        operation.folderPath(),
                        detail,
                        clock.instant());
            }
            case SYNC_FOLDER -> syncRemoteOperation(
                    operation,
                    account);
            case EXPORT -> cacheRepository.storeExportResult(
                    operation.id(),
                    gateway.export(
                            account.settings(),
                            operation.folderPath(),
                            operation.uid(),
                            operation.messageId()),
                    clock.instant());
            case SEND -> {
                if (operation.outgoingMessage() == null) {
                    throw new DomainException("邮件发送队列数据不完整");
                }
                gateway.send(
                        account.settings(),
                        operation.outgoingMessage());
            }
            case REPLY -> {
                MailMessageDetail source = gateway.message(
                        account.settings(),
                        operation.folderPath(),
                        operation.uid(),
                        operation.messageId());
                if (source.fromAddress().isBlank()) {
                    throw new DomainException(
                            "原邮件缺少可回复的发件人地址");
                }
                gateway.reply(
                        account.settings(),
                        source,
                        operation.replyBody());
            }
            default -> throw new DomainException(
                    "不支持的邮件远端操作");
        }
    }

    public MailExportRequestResult requestExport(
            long ownerId,
            String rawWorkspaceId,
            long accountId,
            String rawFolderPath,
            String uid) {
        String value = uid(uid);
        String workspaceId = workspaceId(rawWorkspaceId);
        String folderPath = folderPath(rawFolderPath);
        requireAccount(ownerId, workspaceId, accountId);
        MailMessageDetail message = cacheRepository.findMessage(
                ownerId,
                workspaceId,
                accountId,
                folderPath,
                value)
                .orElseThrow(() -> new DomainException(
                        "邮件不存在或尚未同步"));
        long operationId = cacheRepository.scheduleExportOperation(
                ownerId,
                workspaceId,
                accountId,
                folderPath,
                value,
                message.messageId(),
                clock.instant());
        return new MailExportRequestResult(operationId);
    }

    public MailRemoteOperationStatus remoteOperationStatus(
            long ownerId,
            String rawWorkspaceId,
            long accountId,
            long operationId) {
        String workspaceId = workspaceId(rawWorkspaceId);
        requireAccount(ownerId, workspaceId, accountId);
        return cacheRepository.findRemoteOperationStatus(
                ownerId,
                workspaceId,
                accountId,
                operationId)
                .orElseThrow(() -> new DomainException(
                        "邮件后台任务不存在"));
    }

    public List<MailRemoteOperationStatus> remoteOperations(
            long ownerId,
            String rawWorkspaceId,
            long accountId,
            int limit) {
        String workspaceId = workspaceId(rawWorkspaceId);
        requireAccount(ownerId, workspaceId, accountId);
        return cacheRepository.findRemoteOperations(
                ownerId,
                workspaceId,
                accountId,
                Math.max(1, Math.min(100, limit)));
    }

    public void retryRemoteOperation(
            long ownerId,
            String rawWorkspaceId,
            long accountId,
            long operationId) {
        String workspaceId = workspaceId(rawWorkspaceId);
        requireAccount(ownerId, workspaceId, accountId);
        boolean retried = cacheRepository.retryRemoteOperation(
                ownerId,
                workspaceId,
                accountId,
                operationId,
                clock.instant());
        if (!retried) {
            throw new DomainException("只有失败的邮件后台任务可以重试");
        }
    }

    public MailExportedMessage exportResult(
            long ownerId,
            String rawWorkspaceId,
            long accountId,
            long operationId) {
        String workspaceId = workspaceId(rawWorkspaceId);
        requireAccount(ownerId, workspaceId, accountId);
        return cacheRepository.findExportResult(
                ownerId,
                workspaceId,
                accountId,
                operationId)
                .orElseThrow(() -> new DomainException(
                        "邮件仍在导出或导出失败"));
    }

    private MailConnection connection(
            long ownerId,
            String rawWorkspaceId,
            long accountId) {
        String workspaceId = workspaceId(rawWorkspaceId);
        MailAccount account = requireAccount(
                ownerId,
                workspaceId,
                accountId);
        String password = credentialCipher.decrypt(
                account.passwordCiphertext());
        return new MailConnection(
                new MailConnectionSettings(
                        account.displayName(),
                        account.emailAddress(),
                        account.username(),
                        password,
                        account.imapHost(),
                        account.imapPort(),
                        account.imapSsl(),
                        account.smtpHost(),
                        account.smtpPort(),
                        account.smtpSsl(),
                        account.smtpAuth()));
    }

    private static boolean detailCached(MailMessageDetail detail) {
        return !detail.content().isBlank()
                || detail.html()
                || !detail.attachments().isEmpty();
    }

    private MailAccount requireAccount(
            long ownerId,
            String workspaceId,
            long accountId) {
        if (accountId <= 0) {
            throw new DomainException("请选择邮箱账号");
        }
        return repository.findAccount(ownerId, workspaceId, accountId)
                .orElseThrow(() -> new DomainException(
                        "邮箱账号不存在或无权访问"));
    }

    private void applyInboxRules(
            long ownerId,
            String workspaceId,
            long accountId,
            Instant now) {
        List<MailRule> rules = ruleRepository.findRules(
                        ownerId,
                        workspaceId,
                        accountId).stream()
                .filter(MailRule::enabled)
                .toList();
        if (rules.isEmpty()) {
            return;
        }
        MailMessagePage page = cacheRepository.findMessages(
                ownerId,
                workspaceId,
                accountId,
                "INBOX",
                false,
                200,
                0);
        for (MailMessageSummary message : page.messages()) {
            if (!message.unread()) {
                continue;
            }
            MailRule matching = rules.stream()
                    .filter((rule) -> rule.matches(message))
                    .filter((rule) -> !rule.targetFolder()
                            .equalsIgnoreCase(message.folderPath()))
                    .findFirst()
                    .orElse(null);
            if (matching == null) {
                continue;
            }
            cacheRepository.moveMessageAndScheduleRemoteOperation(
                    ownerId,
                    workspaceId,
                    accountId,
                    message.folderPath(),
                    message.uid(),
                    message.messageId(),
                    matching.targetFolder(),
                    now);
        }
    }

    private String workspaceId(String value) {
        String normalized = value == null ? "" : value.trim();
        if (!WORKSPACE_PATTERN.matcher(normalized).matches()) {
            throw new DomainException("工作空间无效");
        }
        return normalized;
    }

    private String email(String value) {
        String normalized = value == null
                ? ""
                : value.trim().toLowerCase(Locale.ROOT);
        if (normalized.length() > 320
                || !EMAIL_PATTERN.matcher(normalized).matches()) {
            throw new DomainException("邮箱地址无效");
        }
        return normalized;
    }

    private String host(String value, String message) {
        String normalized = value == null
                ? ""
                : value.trim().toLowerCase(Locale.ROOT);
        if (normalized.isEmpty()
                || normalized.length() > 255
                || normalized.contains("://")
                || normalized.contains("/")
                || normalized.chars().anyMatch(Character::isWhitespace)) {
            throw new DomainException(message);
        }
        return normalized;
    }

    private void port(int value, String message) {
        if (value < 1 || value > 65_535) {
            throw new DomainException(message);
        }
    }

    private String uid(String value) {
        String normalized = value == null ? "" : value.trim();
        if (!normalized.matches("[0-9]{1,20}")) {
            throw new DomainException("邮件编号无效");
        }
        return normalized;
    }

    private String messageId(String value) {
        String normalized = value == null ? "" : value.trim();
        if (normalized.length() > 998
                || normalized.contains("\n")
                || normalized.contains("\r")) {
            throw new DomainException("邮件标识无效");
        }
        return normalized;
    }

    private String folderPath(String value) {
        String normalized = value == null ? "" : value.trim();
        if (normalized.isEmpty()) return "INBOX";
        if (normalized.length() > 1024
                || normalized.contains("\n")
                || normalized.contains("\r")) {
            throw new DomainException("邮件目录无效");
        }
        return normalized;
    }

    private String optionalText(
            String value,
            String label,
            int maxLength) {
        String normalized = value == null ? "" : value.trim();
        if (normalized.length() > maxLength
                || containsControlCharacter(normalized)) {
            throw new DomainException(label + "无效");
        }
        return normalized;
    }

    private MailRuleMatchMode matchMode(String value) {
        String normalized = value == null
                ? "ALL"
                : value.trim().toUpperCase(Locale.ROOT);
        try {
            return MailRuleMatchMode.valueOf(normalized);
        } catch (IllegalArgumentException exception) {
            throw new DomainException("邮件规则匹配方式无效");
        }
    }

    private List<MailRecipient> recipients(
            List<MailRecipient> values,
            String emptyMessage) {
        if (values == null || values.isEmpty()) {
            if (!emptyMessage.isBlank()) {
                throw new DomainException(emptyMessage);
            }
            return List.of();
        }
        if (values.size() > 50) {
            throw new DomainException("收件人数量不能超过 50 个");
        }
        return values.stream()
                .map((recipient) -> {
                    if (recipient == null) {
                        throw new DomainException("收件人地址无效");
                    }
                    String name = recipient.name() == null
                            ? ""
                            : recipient.name().trim();
                    if (containsControlCharacter(name)) {
                        throw new DomainException("收件人名称无效");
                    }
                    return new MailRecipient(
                            name,
                            email(recipient.address()));
                })
                .distinct()
                .toList();
    }

    private String required(
            String value,
            String message,
            int maxLength) {
        String normalized = value == null ? "" : value.trim();
        if (normalized.isEmpty()) {
            throw new DomainException(message);
        }
        if (normalized.length() > maxLength) {
            throw new DomainException("输入内容过长");
        }
        return normalized;
    }

    private boolean containsControlCharacter(String value) {
        return value.chars().anyMatch(character ->
                Character.isISOControl(character)
                        && character != '\t');
    }

    private String remoteError(RuntimeException exception) {
        String message = exception.getMessage();
        if (message == null || message.isBlank()) {
            message = exception.getClass().getSimpleName();
        }
        return message.length() > 2000
                ? message.substring(0, 2000)
                : message;
    }

    private record MailConnection(MailConnectionSettings settings) {
    }
}
