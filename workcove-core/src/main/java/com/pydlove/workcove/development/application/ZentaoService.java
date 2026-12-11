package com.pydlove.workcove.development.application;

import com.pydlove.workcove.development.application.command.ZentaoConnectionCommand;
import com.pydlove.workcove.development.application.command.ZentaoBuildCreateCommand;
import com.pydlove.workcove.development.application.command.ZentaoResolveCommand;
import com.pydlove.workcove.development.application.command.ZentaoTestAttachment;
import com.pydlove.workcove.development.application.command.ZentaoTestTaskCreateCommand;
import com.pydlove.workcove.development.application.query.ZentaoBugView;
import com.pydlove.workcove.development.application.query.ZentaoBuildBugConflictView;
import com.pydlove.workcove.development.application.query.ZentaoBuildBugManualVerificationView;
import com.pydlove.workcove.development.application.query.ZentaoBuildOptionsView;
import com.pydlove.workcove.development.application.query.ZentaoBuildPushView;
import com.pydlove.workcove.development.application.query.ZentaoBuildView;
import com.pydlove.workcove.development.application.query.ZentaoConnectionView;
import com.pydlove.workcove.development.application.query.ZentaoCreatedBuildView;
import com.pydlove.workcove.development.application.query.ZentaoCreatedTestTaskView;
import com.pydlove.workcove.development.application.query.ZentaoMediaView;
import com.pydlove.workcove.development.application.query.ZentaoProjectView;
import com.pydlove.workcove.development.application.query.ZentaoSyncResult;
import com.pydlove.workcove.development.application.query.ZentaoSystemView;
import com.pydlove.workcove.development.application.query.ZentaoStoryView;
import com.pydlove.workcove.development.application.query.ZentaoTestCommentResult;
import com.pydlove.workcove.development.application.query.ZentaoTestTaskOptionsView;
import com.pydlove.workcove.development.domain.model.ZentaoBug;
import com.pydlove.workcove.development.domain.model.ZentaoBuild;
import com.pydlove.workcove.development.domain.model.ZentaoBuildBugManualVerification;
import com.pydlove.workcove.development.domain.model.ZentaoBaseUrl;
import com.pydlove.workcove.development.domain.model.ZentaoBugPlatformStatus;
import com.pydlove.workcove.development.domain.model.ZentaoConnection;
import com.pydlove.workcove.development.domain.model.ZentaoStory;
import com.pydlove.workcove.development.domain.port.CredentialCipher;
import com.pydlove.workcove.development.domain.port.ZentaoGateway;
import com.pydlove.workcove.development.domain.repository.ZentaoRepository;
import com.pydlove.workcove.shared.domain.DomainException;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.regex.Pattern;

public class ZentaoService {

    private static final Set<String> RESOLUTIONS = Set.of(
            "fixed",
            "notrepro",
            "bydesign",
            "duplicate",
            "external",
            "postponed",
            "willnotfix",
            "tostory");
    private static final Set<String> TEST_TASK_TYPES = Set.of(
            "integrate",
            "system",
            "acceptance",
            "performance",
            "safety");
    private static final Set<String> TEST_TASK_STATUSES = Set.of(
            "wait",
            "doing",
            "done",
            "blocked");
    private static final Set<String> VERIFICATION_STATUSES = Set.of(
            "passed",
            "failed",
            "blocked");
    private static final Set<String> NOT_BUG_RESOLUTIONS = Set.of(
            "bydesign",
            "notrepro",
            "duplicate",
            "external",
            "willnotfix",
            "tostory");
    private static final int MAX_TEST_ATTACHMENTS = 20;
    private static final int MAX_TEST_ATTACHMENT_BYTES = 10 * 1024 * 1024;
    private static final Pattern PRIVATE_LOCAL_DETAIL = Pattern.compile(
            "(?i)(?:/Users/|/home/|/private/|[A-Z]:\\\\Users\\\\|file://)");
    private static final Pattern INTERNAL_TEST_DETAIL = Pattern.compile(
            "(?i)(?:WorkCove|Playwright|Chromium|Chrome|Maven|JDK|BUILD\\s+(?:SUCCESS|FAILURE)|"
                    + "本地分支|当前分支|分支\\s*[:：]|提交\\s*[:：]|commit\\s*[:：]|"
                    + "未提交|未\\s*push|未执行\\s*push|当前状态|"
                    + "截图位于|截图文件|密码库|8小时工作台|自动回写|自动补传|"
                    + "password|token\\s*=|cookie|api[_-]?key)");
    private static final Pattern IMAGE_FILE_DETAIL = Pattern.compile(
            "(?i)\\.(?:png|jpe?g|webp|gif|bmp)(?:\\s|$|`|\"|')");
    private static final Pattern COMMAND_DETAIL = Pattern.compile(
            "(?i)^(?:\\$\\s*)?(?:mvn|npm|pnpm|node|git|java|javac|python|pytest|curl)\\b.*");

    private final ZentaoRepository repository;
    private final CredentialCipher credentialCipher;
    private final ZentaoGateway gateway;
    private final Clock clock;

    public ZentaoService(
            ZentaoRepository repository,
            CredentialCipher credentialCipher,
            ZentaoGateway gateway,
            Clock clock) {
        this.repository = Objects.requireNonNull(repository);
        this.credentialCipher = Objects.requireNonNull(credentialCipher);
        this.gateway = Objects.requireNonNull(gateway);
        this.clock = Objects.requireNonNull(clock);
    }

    public ZentaoConnectionView connection(long ownerId, String workspaceId) {
        return repository.findConnection(ownerId, workspaceId)
                .map(connection -> ZentaoConnectionView.from(
                        connection,
                        credentialCipher.decrypt(
                                connection.passwordCiphertext())))
                .orElseGet(ZentaoConnectionView::empty);
    }

    public ZentaoConnectionView saveConnection(
            long ownerId,
            String workspaceId,
            ZentaoConnectionCommand command) {
        String baseUrl = normalizeBaseUrl(command.baseUrl());
        String username = required(command.username(), "请输入禅道用户名", 128);
        List<String> projectIds = normalizedProjectIds(command.projectIds());
        if (projectIds.isEmpty()) {
            throw new DomainException("请至少选择一个需要同步的禅道项目");
        }
        ZentaoConnection existing = repository
                .findConnection(ownerId, workspaceId)
                .orElse(null);
        String password = resolvePassword(
                existing,
                baseUrl,
                username,
                command.password());

        String token = gateway.authenticate(baseUrl, username, password);
        ensureProjectsExist(baseUrl, token, projectIds);
        if (existing != null && !baseUrl.equals(existing.baseUrl())) {
            repository.deleteBugs(ownerId, workspaceId);
            repository.deleteBuilds(ownerId, workspaceId);
        }
        Instant now = clock.instant();
        ZentaoConnection saved = repository.saveConnection(
                new ZentaoConnection(
                        existing == null ? null : existing.id(),
                        ownerId,
                        workspaceId,
                        baseUrl,
                        username,
                        projectIds,
                        credentialCipher.encrypt(password),
                        existing == null ? null : existing.lastSyncedAt(),
                        existing == null ? now : existing.createdAt(),
                        now));
        return ZentaoConnectionView.from(saved, password);
    }

    public List<ZentaoProjectView> availableProjects(
            long ownerId,
            String workspaceId,
            ZentaoConnectionCommand command) {
        String baseUrl = normalizeBaseUrl(command.baseUrl());
        String username = required(command.username(), "请输入禅道用户名", 128);
        ZentaoConnection existing = repository
                .findConnection(ownerId, workspaceId)
                .orElse(null);
        String password = resolvePassword(
                existing,
                baseUrl,
                username,
                command.password());
        String token = gateway.authenticate(baseUrl, username, password);
        return gateway.listProjects(baseUrl, token).stream()
                .filter(this::isActiveProject)
                .map(ZentaoProjectView::from)
                .toList();
    }

    public List<ZentaoBugView> bugs(long ownerId, String workspaceId) {
        ZentaoConnection connection = repository
                .findConnection(ownerId, workspaceId)
                .orElse(null);
        if (connection == null
                || connection.username().isBlank()
                || connection.projectIds().isEmpty()) {
            return List.of();
        }
        Set<String> projectIds = Set.copyOf(connection.projectIds());
        String username = connection.username();
        return repository.findBugs(ownerId, workspaceId).stream()
                .filter(bug -> projectIds.contains(bug.projectId()))
                .filter(bug -> matchesUser(username, bug.assignedTo())
                        || matchesUser(username, bug.openedBy())
                        || matchesUser(username, bug.resolvedBy()))
                .map(ZentaoBugView::from)
                .toList();
    }

    public List<ZentaoBuildView> builds(long ownerId, String workspaceId) {
        ZentaoConnection connection = repository
                .findConnection(ownerId, workspaceId)
                .orElse(null);
        if (connection == null || connection.projectIds().isEmpty()) {
            return List.of();
        }
        Set<String> projectIds = Set.copyOf(connection.projectIds());
        return repository.findBuilds(ownerId, workspaceId).stream()
                .filter(build -> projectIds.contains(build.projectId()))
                .map(ZentaoBuildView::from)
                .toList();
    }

    public List<ZentaoStoryView> stories(
            long ownerId,
            String workspaceId) {
        ZentaoConnection connection = repository
                .findConnection(ownerId, workspaceId)
                .orElse(null);
        if (connection == null || connection.projectIds().isEmpty()) {
            return List.of();
        }
        Set<String> projectIds = Set.copyOf(connection.projectIds());
        return repository.findStories(ownerId, workspaceId).stream()
                .filter(story -> projectIds.contains(story.projectId()))
                .map(ZentaoStoryView::from)
                .toList();
    }

    public List<ZentaoBugView> buildBugs(
            long ownerId,
            String workspaceId,
            long buildId) {
        ZentaoBuild build = repository.findBuilds(ownerId, workspaceId)
                .stream()
                .filter(item ->
                        item.id() != null && item.id() == buildId)
                .findFirst()
                .orElseThrow(() -> new DomainException(
                        "构建不存在或无权访问"));
        ZentaoConnection connection = requireConnection(
                ownerId,
                workspaceId);
        if (!connection.projectIds().contains(build.projectId())) {
            throw new DomainException("构建所属项目不在当前同步项目中");
        }
        Map<String, ZentaoBug> bugsByRemoteId = new LinkedHashMap<>();
        repository.findBugs(ownerId, workspaceId).stream()
                .filter(bug -> bug.projectId().equals(build.projectId()))
                .forEach(bug -> bugsByRemoteId.put(
                        bug.remoteId(),
                        bug));
        return build.bugIds().stream()
                .map(bugsByRemoteId::get)
                .filter(Objects::nonNull)
                .map(ZentaoBugView::from)
                .toList();
    }

    public ZentaoBuildOptionsView buildOptions(
            long ownerId,
            String workspaceId) {
        ZentaoConnection connection = requireConnection(
                ownerId,
                workspaceId);
        if (connection.projectIds().isEmpty()) {
            throw new DomainException("请先选择需要同步的禅道项目");
        }
        String token = authenticate(connection);
        Map<String, String> projectNames = new LinkedHashMap<>();
        gateway.listProjects(connection.baseUrl(), token)
                .stream()
                .filter(project -> connection.projectIds().contains(
                        project.id()))
                .forEach(project -> projectNames.put(
                        project.id(),
                        project.name()));
        List<ZentaoBuildOptionsView.Execution> executions =
                new ArrayList<>();
        for (String projectId : connection.projectIds()) {
            for (ZentaoGateway.RemoteExecution execution
                    : gateway.listProjectExecutions(
                    connection.baseUrl(),
                    token,
                    projectId)) {
                executions.add(ZentaoBuildOptionsView.execution(
                        execution,
                        projectNames.getOrDefault(
                                execution.projectId(),
                                projectNames.getOrDefault(
                                        projectId,
                                        "项目 " + projectId))));
            }
        }
        Map<String, ZentaoBuildOptionsView.Product> products =
                new LinkedHashMap<>();
        gateway.listProducts(connection.baseUrl(), token)
                .stream()
                .map(ZentaoBuildOptionsView::product)
                .forEach(product -> products.put(product.id(), product));
        for (ZentaoBuildOptionsView.Execution execution : executions) {
            if (execution.productId().isBlank()
                    || products.containsKey(execution.productId())) {
                continue;
            }
            ZentaoGateway.Product product = gateway.getProduct(
                    connection.baseUrl(),
                    token,
                    execution.productId());
            products.put(
                    product.id(),
                    ZentaoBuildOptionsView.product(product));
        }
        List<ZentaoBuildOptionsView.User> users = gateway
                .listUsers(connection.baseUrl(), token)
                .stream()
                .map(ZentaoBuildOptionsView::user)
                .toList();
        return new ZentaoBuildOptionsView(
                executions,
                new ArrayList<>(products.values()),
                users);
    }

    public List<ZentaoSystemView> systems(
            long ownerId,
            String workspaceId,
            String productId) {
        ZentaoConnection connection = requireConnection(
                ownerId,
                workspaceId);
        String normalizedProductId = requiredId(
                productId,
                "禅道产品 ID 无效");
        String token = authenticate(connection);
        return gateway.listProductSystems(
                        connection.baseUrl(),
                        token,
                        normalizedProductId)
                .stream()
                .map(ZentaoSystemView::from)
                .toList();
    }

    public ZentaoTestTaskOptionsView testTaskOptions(
            long ownerId,
            String workspaceId,
            String productId) {
        ZentaoConnection connection = requireConnection(
                ownerId,
                workspaceId);
        String normalizedProductId = requiredId(
                productId,
                "禅道产品 ID 无效");
        String token = authenticate(connection);
        return new ZentaoTestTaskOptionsView(
                gateway.listUsers(connection.baseUrl(), token)
                        .stream()
                        .map(ZentaoBuildOptionsView::user)
                        .toList(),
                gateway.listProductTestReports(
                                connection.baseUrl(),
                                token,
                                normalizedProductId)
                        .stream()
                        .map(ZentaoTestTaskOptionsView::report)
                        .toList());
    }

    public ZentaoCreatedBuildView createBuild(
            long ownerId,
            String workspaceId,
            ZentaoBuildCreateCommand command) {
        ZentaoConnection connection = requireConnection(
                ownerId,
                workspaceId);
        String projectId = requiredId(
                command.projectId(),
                "请选择所属迭代");
        if (!connection.projectIds().contains(projectId)) {
            throw new DomainException("所属迭代不在当前同步项目中");
        }
        String executionId = requiredId(
                command.executionId(),
                "请选择所属迭代");
        String productId = requiredId(
                command.productId(),
                "请选择所属产品");
        String systemId = requiredId(
                command.systemId(),
                "请选择所属应用");
        String name = required(
                command.name(),
                "请输入构建名称",
                500);
        String builder = required(
                command.builder(),
                "请选择构建者",
                128);
        String date = requiredDate(
                command.date(),
                "请输入打包日期");
        String downloadUrl = optional(
                command.downloadUrl(),
                4096);
        String token = authenticate(connection);
        ensureBuildSelection(
                connection,
                token,
                projectId,
                executionId,
                productId,
                systemId);
        ZentaoGateway.CreatedBuild created = gateway.createBuild(
                connection.baseUrl(),
                token,
                new ZentaoGateway.CreateBuild(
                        projectId,
                        executionId,
                        productId,
                        systemId,
                        name,
                        builder,
                        date,
                        downloadUrl));
        return new ZentaoCreatedBuildView(created.id(), created.name());
    }

    public ZentaoBuildPushView pushBuild(
            long ownerId,
            String workspaceId,
            long localBuildId,
            List<Long> localBugIds) {
        ZentaoBuild build = repository
                .findBuilds(ownerId, workspaceId)
                .stream()
                .filter(item ->
                        item.id() != null && item.id() == localBuildId)
                .findFirst()
                .orElseThrow(() -> new DomainException(
                        "构建不存在或无权访问"));
        ZentaoConnection connection = requireConnection(
                ownerId,
                workspaceId);
        if (!connection.projectIds().contains(build.projectId())) {
            throw new DomainException("构建所属项目不在当前同步项目中");
        }
        if (build.remoteId().isBlank()) {
            throw new DomainException("构建缺少禅道版本 ID");
        }
        if (localBugIds == null || localBugIds.isEmpty()) {
            throw new DomainException("请选择需要关联的 Bug");
        }
        List<ZentaoBuild> projectBuilds = repository
                .findBuilds(ownerId, workspaceId)
                .stream()
                .filter(item -> item.projectId().equals(build.projectId()))
                .toList();
        Map<Long, ZentaoBug> bugsById = repository
                .findBugs(ownerId, workspaceId)
                .stream()
                .collect(java.util.stream.Collectors.toMap(
                        ZentaoBug::id,
                        bug -> bug,
                        (left, right) -> left));
        List<ZentaoBug> selectedBugs = localBugIds.stream()
                .distinct()
                .map(bugsById::get)
                .filter(java.util.Objects::nonNull)
                .toList();
        if (selectedBugs.size()
                != localBugIds.stream().distinct().count()) {
            throw new DomainException("部分 Bug 不属于当前构建项目");
        }
        if (selectedBugs.stream().anyMatch(bug ->
                !bug.projectId().equals(build.projectId())
                        || bug.remoteId() == null
                        || bug.remoteId().isBlank())) {
            throw new DomainException("部分 Bug 不属于当前构建项目");
        }
        if (selectedBugs.stream().anyMatch(bug ->
                !ZentaoBugPlatformStatus.VERIFIED_COMPLETED.value()
                        .equals(bug.platformStatus())
                        && !ZentaoBugPlatformStatus.VERIFIED_RESOLVED.value()
                        .equals(bug.platformStatus()))) {
            throw new DomainException("只有平台已完成的 Bug 才能关联构建");
        }
        List<String> remoteBugIds = selectedBugs.stream()
                .map(ZentaoBug::remoteId)
                .distinct()
                .toList();
        if (remoteBugIds.size() != selectedBugs.size()) {
            throw new DomainException("同一禅道 Bug 不能重复选择");
        }
        for (String remoteBugId : remoteBugIds) {
            List<ZentaoBuild> conflicts = projectBuilds.stream()
                    .filter(item -> !Objects.equals(
                            item.id(),
                            build.id()))
                    .filter(item -> item.bugIds().contains(remoteBugId))
                    .toList();
            if (!conflicts.isEmpty()) {
                throw new DomainException(
                        "Bug #" + remoteBugId + " 已关联构建「"
                                + conflicts.get(0).name()
                                + "」，不能重复关联到「"
                                + build.name()
                                + "」。请先保留一个构建并清理冲突");
            }
        }
        String password = credentialCipher.decrypt(
                connection.passwordCiphertext());
        String token = gateway.authenticate(
                connection.baseUrl(),
                connection.username(),
                password);
        gateway.linkBugs(
                connection.baseUrl(),
                token,
                connection.username(),
                password,
                build.remoteId(),
                remoteBugIds);
        for (ZentaoBug bug : selectedBugs) {
            resolveBugForBuild(
                    bug,
                    build,
                    connection,
                    token);
        }
        List<String> linkedBugIds = new ArrayList<>(build.bugIds());
        linkedBugIds.addAll(remoteBugIds);
        repository.saveBuild(new ZentaoBuild(
                build.id(),
                build.ownerId(),
                build.workspaceId(),
                build.remoteId(),
                build.projectId(),
                build.projectName(),
                build.productId(),
                build.productName(),
                build.executionId(),
                build.name(),
                build.status(),
                build.builder(),
                build.buildDate(),
                build.description(),
                build.scmRevision(),
                List.copyOf(new LinkedHashSet<>(linkedBugIds)),
                build.lastSyncedAt(),
                build.createdAt(),
                clock.instant()));
        return new ZentaoBuildPushView(
                build.remoteId(),
                remoteBugIds,
                "构建已关联，Bug 已解决并指派给创建者验证");
    }

    public ZentaoBuildBugConflictView resolveBuildBugConflict(
            long ownerId,
            String workspaceId,
            long targetBuildId,
            long bugId) {
        List<ZentaoBuild> builds = repository.findBuilds(
                ownerId,
                workspaceId);
        ZentaoBuild target = builds.stream()
                .filter(item -> item.id() != null
                        && item.id() == targetBuildId)
                .findFirst()
                .orElseThrow(() -> new DomainException(
                        "目标构建不存在或无权访问"));
        ZentaoBug bug = requireBug(ownerId, workspaceId, bugId);
        if (!bug.projectId().equals(target.projectId())) {
            throw new DomainException("Bug 不属于目标构建项目");
        }
        String remoteBugId = required(
                bug.remoteId(),
                "Bug 缺少禅道编号",
                64);
        List<ZentaoBuild> projectBuilds = builds.stream()
                .filter(item -> item.projectId().equals(target.projectId()))
                .toList();
        List<ZentaoBuild> linkedBuilds = projectBuilds.stream()
                .filter(item -> item.bugIds().contains(remoteBugId))
                .toList();
        List<ZentaoBuild> removedBuilds = linkedBuilds.stream()
                .filter(item -> !Objects.equals(
                        item.id(),
                        target.id()))
                .toList();
        boolean targetLinked = target.bugIds().contains(remoteBugId);
        if (targetLinked && removedBuilds.isEmpty()) {
            return new ZentaoBuildBugConflictView(
                    target.remoteId(),
                    target.name(),
                    remoteBugId,
                    List.of(),
                    List.of(),
                    "该 Bug 已仅关联当前构建");
        }
        ZentaoConnection connection = requireConnection(
                ownerId,
                workspaceId);
        if (!connection.projectIds().contains(target.projectId())) {
            throw new DomainException("构建所属项目不在当前同步项目中");
        }
        String password = credentialCipher.decrypt(
                connection.passwordCiphertext());
        String token = gateway.authenticate(
                connection.baseUrl(),
                connection.username(),
                password);
        if (!targetLinked) {
            if (!ZentaoBugPlatformStatus.VERIFIED_COMPLETED.value()
                            .equals(bug.platformStatus())
                    && !ZentaoBugPlatformStatus.VERIFIED_RESOLVED.value()
                            .equals(bug.platformStatus())) {
                throw new DomainException(
                        "只有平台已完成的 Bug 才能关联或修改归属构建");
            }
            gateway.linkBugs(
                    connection.baseUrl(),
                    token,
                    connection.username(),
                    password,
                    target.remoteId(),
                    List.of(remoteBugId));
            resolveBugForBuild(
                    bug,
                    target,
                    connection,
                    token);
        }
        for (ZentaoBuild build : removedBuilds) {
            gateway.unlinkBugs(
                    connection.baseUrl(),
                    token,
                    connection.username(),
                    password,
                    build.remoteId(),
                    List.of(remoteBugId));
        }
        repository.saveBuild(withBuildBugIds(
                target,
                addBuildBugId(target.bugIds(), remoteBugId)));
        for (ZentaoBuild build : removedBuilds) {
            repository.saveBuild(withBuildBugIds(
                    build,
                    removeBuildBugId(build.bugIds(), remoteBugId)));
        }
        return new ZentaoBuildBugConflictView(
                target.remoteId(),
                target.name(),
                remoteBugId,
                removedBuilds.stream()
                        .map(ZentaoBuild::remoteId)
                        .toList(),
                removedBuilds.stream()
                        .map(ZentaoBuild::name)
                        .toList(),
                removedBuilds.isEmpty()
                        ? "已将 Bug 关联到目标构建"
                        : "已保留目标构建，并从其他构建移除重复关联");
    }

    public List<ZentaoBuildBugManualVerificationView>
            buildBugManualVerifications(
                    long ownerId,
                    String workspaceId,
                    long buildId) {
        ZentaoBuild build = requireBuild(ownerId, workspaceId, buildId);
        return repository.findBuildBugManualVerifications(
                        ownerId,
                        workspaceId,
                        build.remoteId())
                .stream()
                .map(ZentaoBuildBugManualVerificationView::from)
                .toList();
    }

    public ZentaoBuildBugManualVerificationView
            markBuildBugManualVerificationPassed(
                    long ownerId,
                    String workspaceId,
                    long buildId,
                    long bugId) {
        ZentaoBuild build = requireBuild(ownerId, workspaceId, buildId);
        ZentaoBug bug = requireBug(ownerId, workspaceId, bugId);
        if (!bug.projectId().equals(build.projectId())
                || bug.remoteId().isBlank()
                || !build.bugIds().contains(bug.remoteId())) {
            throw new DomainException("Bug 不属于当前构建");
        }
        List<ZentaoBuildBugManualVerification> existing =
                repository.findBuildBugManualVerifications(
                        ownerId,
                        workspaceId,
                        build.remoteId());
        ZentaoBuildBugManualVerification passed = existing.stream()
                .filter(item -> item.remoteBugId()
                        .equals(bug.remoteId()))
                .findFirst()
                .orElseGet(() -> repository.saveBuildBugManualVerification(
                        ownerId,
                        workspaceId,
                        new ZentaoBuildBugManualVerification(
                                build.remoteId(),
                                bug.remoteId(),
                                clock.instant())));
        return ZentaoBuildBugManualVerificationView.from(passed);
    }

    public ZentaoCreatedTestTaskView createTestTask(
            long ownerId,
            String workspaceId,
            long buildId,
            ZentaoTestTaskCreateCommand command) {
        ZentaoBuild build = repository.findBuilds(ownerId, workspaceId)
                .stream()
                .filter(item -> item.id() != null && item.id() == buildId)
                .findFirst()
                .orElseThrow(() -> new DomainException(
                        "构建不存在或无权访问"));
        ZentaoConnection connection = requireConnection(
                ownerId,
                workspaceId);
        if (!connection.projectIds().contains(build.projectId())) {
            throw new DomainException("构建所属项目不在当前同步项目中");
        }
        if (build.productId().isBlank()
                || build.executionId().isBlank()
                || build.remoteId().isBlank()) {
            throw new DomainException(
                    "构建缺少产品、迭代或版本信息，请先重新同步禅道");
        }
        String name = required(
                command.name(),
                "请输入测试单名称",
                500);
        String begin = requiredDate(
                command.begin(),
                "请输入开始日期");
        String end = requiredDate(
                command.end(),
                "请输入结束日期");
        if (end.compareTo(begin) < 0) {
            throw new DomainException("结束日期不能早于开始日期");
        }
        String status = command.status() == null
                || command.status().isBlank()
                ? "wait"
                : command.status().trim().toLowerCase(Locale.ROOT);
        if (!TEST_TASK_STATUSES.contains(status)) {
            throw new DomainException("不支持测试单状态");
        }
        List<String> types = normalizedTestTypes(command.types());
        String owner = optional(command.owner(), 128);
        String members = normalizedMembers(command.members());
        String report = optionalId(
                command.testReport(),
                "测试报告 ID 无效");
        String token = authenticate(connection);
        ZentaoGateway.CreatedTestTask created = gateway.createTestTask(
                connection.baseUrl(),
                token,
                new ZentaoGateway.CreateTestTask(
                        build.projectId(),
                        build.executionId(),
                        build.productId(),
                        build.remoteId(),
                        types,
                        owner,
                        members,
                        status,
                        begin,
                        end,
                        report,
                        name));
        return new ZentaoCreatedTestTaskView(created.id(), created.name());
    }

    public ZentaoSyncResult sync(long ownerId, String workspaceId) {
        ZentaoConnection connection = requireConnection(
                ownerId,
                workspaceId);
        if (connection.projectIds().isEmpty()) {
            throw new DomainException("请先选择需要同步的禅道项目");
        }
        String token = gateway.authenticate(
                connection.baseUrl(),
                connection.username(),
                credentialCipher.decrypt(connection.passwordCiphertext()));
        Map<String, ZentaoGateway.Project> availableProjects =
                new LinkedHashMap<>();
        gateway.listProjects(connection.baseUrl(), token)
                .stream()
                .filter(this::isActiveProject)
                .forEach(project -> availableProjects.put(
                        project.id(),
                        project));
        List<ZentaoGateway.Project> selectedProjects = connection.projectIds()
                .stream()
                .map(availableProjects::get)
                .filter(Objects::nonNull)
                .toList();
        if (selectedProjects.isEmpty()) {
            throw new DomainException("所选禅道项目不存在、已关闭或无权访问");
        }
        Map<String, String> productNames = new LinkedHashMap<>();
        gateway.listProducts(connection.baseUrl(), token)
                .forEach(product -> productNames.put(
                        product.id(),
                        product.name()));
        List<ProjectBugs> loaded = new ArrayList<>();
        Map<String, List<ZentaoGateway.RemoteBuild>> loadedBuilds =
                new LinkedHashMap<>();
        Map<String, List<ZentaoGateway.RemoteStory>> loadedStories =
                new LinkedHashMap<>();
        for (ZentaoGateway.Project project : selectedProjects) {
            loaded.add(new ProjectBugs(
                    project,
                    gateway.listProjectBugs(
                            connection.baseUrl(),
                            token,
                            project.id(),
                            "")));
            loadedBuilds.put(
                    project.id(),
                    gateway.listProjectBuilds(
                            connection.baseUrl(),
                            token,
                            project.id()));
            loadedStories.put(
                    project.id(),
                    gateway.listProjectStories(
                            connection.baseUrl(),
                            token,
                            project.id()));
        }
        Set<String> missingProductIds = new LinkedHashSet<>();
        loaded.stream()
                .flatMap(projectBugs -> projectBugs.bugs().stream())
                .map(ZentaoGateway.RemoteBug::productId)
                .filter(productId -> !productId.isBlank()
                        && !productNames.containsKey(productId))
                .forEach(missingProductIds::add);
        loadedBuilds.values()
                .stream()
                .flatMap(List::stream)
                .map(ZentaoGateway.RemoteBuild::productId)
                .filter(productId -> !productId.isBlank()
                        && !productNames.containsKey(productId))
                .forEach(missingProductIds::add);
        loadedStories.values()
                .stream()
                .flatMap(List::stream)
                .map(ZentaoGateway.RemoteStory::productId)
                .filter(productId -> !productId.isBlank()
                        && !productNames.containsKey(productId))
                .forEach(missingProductIds::add);
        for (String productId : missingProductIds) {
            try {
                ZentaoGateway.Product product = gateway.getProduct(
                        connection.baseUrl(),
                        token,
                        productId);
                productNames.put(product.id(), product.name());
            } catch (DomainException ignored) {
                // Keep the synced record even if a secondary product name is unavailable.
            }
        }

        Instant now = clock.instant();
        repository.markBugsInactive(ownerId, workspaceId);
        repository.deleteBuilds(ownerId, workspaceId);
        repository.deleteStories(ownerId, workspaceId);
        int bugCount = 0;
        int buildCount = 0;
        int storyCount = 0;
        for (ProjectBugs projectBugs : loaded) {
            for (ZentaoGateway.RemoteBug remote : projectBugs.bugs()) {
                ZentaoBug existing = repository.findBugByRemote(
                        ownerId,
                        workspaceId,
                        remote.productId(),
                        remote.id()).orElse(null);
                boolean remotelyResolved =
                        "resolved".equalsIgnoreCase(remote.status())
                                || "closed".equalsIgnoreCase(remote.status());
                String previousStatus = existing == null
                        ? ""
                        : existing.platformStatus();
                if (!ZentaoBugPlatformStatus.isKnown(previousStatus)) {
                    previousStatus = ZentaoBugPlatformStatus
                            .initialForRemoteStatus(remote.status());
                }
                boolean locallyCompletedAwaitingBuild = existing != null
                        && (ZentaoBugPlatformStatus.VERIFIED_COMPLETED.value()
                                .equals(previousStatus)
                        || (ZentaoBugPlatformStatus.VERIFIED_RESOLVED.value()
                                .equals(previousStatus)
                        && !"resolved".equalsIgnoreCase(existing.status())
                        && !"closed".equalsIgnoreCase(existing.status())
                        && "passed".equals(existing.verificationStatus())));
                boolean reopened = existing != null
                        && ZentaoBugPlatformStatus.isTerminal(previousStatus)
                        && !remotelyResolved
                        && !locallyCompletedAwaitingBuild;
                String platformStatus;
                if (existing == null) {
                    platformStatus = ZentaoBugPlatformStatus
                            .initialForRemoteStatus(remote.status());
                } else if (remotelyResolved
                        && (!ZentaoBugPlatformStatus.isTerminal(previousStatus)
                        || ZentaoBugPlatformStatus.VERIFIED_COMPLETED.value()
                                .equals(previousStatus))) {
                    platformStatus = ZentaoBugPlatformStatus
                            .VERIFIED_RESOLVED.value();
                } else if (locallyCompletedAwaitingBuild) {
                    platformStatus = ZentaoBugPlatformStatus
                            .VERIFIED_COMPLETED.value();
                } else if (reopened) {
                    platformStatus = ZentaoBugPlatformStatus
                            .PENDING_FIX.value();
                } else {
                    platformStatus = previousStatus;
                }
                String verificationStatus = existing == null
                        || reopened || remotelyResolved
                        ? remotelyResolved ? "passed" : "none"
                        : existing.verificationStatus();
                String verificationVerdict = existing == null
                        || reopened || remotelyResolved
                        ? remotelyResolved ? "bug" : "unknown"
                        : existing.verificationVerdict();
                Instant verificationCompletedAt = existing == null
                        || reopened
                        ? remotelyResolved ? now : null
                        : remotelyResolved
                        ? existing.verificationCompletedAt() == null
                                ? now
                                : existing.verificationCompletedAt()
                        : existing.verificationCompletedAt();
                repository.saveBug(new ZentaoBug(
                        existing == null ? null : existing.id(),
                        ownerId,
                        workspaceId,
                        remote.id(),
                        projectBugs.project().id(),
                        projectBugs.project().name(),
                        remote.productId(),
                        productNames.getOrDefault(
                                remote.productId(),
                                "产品 " + remote.productId()),
                        remote.title(),
                        remote.severity(),
                        remote.priority(),
                        remote.status(),
                        remote.confirmed(),
                        remote.steps(),
                        remote.openedBy(),
                        remote.openedDate(),
                        remote.assignedTo(),
                        remote.resolvedBy(),
                        "active".equalsIgnoreCase(remote.status()),
                        false,
                        platformStatus,
                        verificationStatus,
                        verificationVerdict,
                        verificationCompletedAt,
                        remotelyResolved
                                ? existing == null
                                || existing.resolution().isBlank()
                                ? "fixed"
                                : existing.resolution()
                                : existing == null
                                ? ""
                                : existing.resolution(),
                        existing == null ? null : existing.solutionText(),
                        existing == null ? null : existing.reasonText(),
                        reopened || existing == null
                                ? null
                                : existing.solutionCommentAt(),
                        reopened || existing == null
                                ? null
                                : existing.verificationCommentAt(),
                        reopened || existing == null
                                ? null
                                : existing.resolutionAt(),
                        now,
                        existing == null ? now : existing.createdAt(),
                        now));
                bugCount++;
            }
            for (ZentaoGateway.RemoteBuild remote : loadedBuilds.getOrDefault(
                    projectBugs.project().id(),
                    List.of())) {
                ZentaoBuild existing = repository.findBuildByRemote(
                        ownerId,
                        workspaceId,
                        projectBugs.project().id(),
                        remote.id()).orElse(null);
                String productName = remote.productId().isBlank()
                        ? ""
                        : productNames.getOrDefault(
                                remote.productId(),
                                remote.productId());
                repository.saveBuild(new ZentaoBuild(
                        existing == null ? null : existing.id(),
                        ownerId,
                        workspaceId,
                        remote.id(),
                        projectBugs.project().id(),
                        projectBugs.project().name(),
                        remote.productId(),
                        productName,
                        remote.executionId(),
                        remote.name(),
                        remote.status(),
                        remote.builder(),
                        remote.buildDate(),
                        remote.description(),
                        remote.scmRevision(),
                        remote.bugIds(),
                        now,
                        existing == null ? now : existing.createdAt(),
                        now));
                buildCount++;
            }
            for (ZentaoGateway.RemoteStory remote
                    : loadedStories.getOrDefault(
                    projectBugs.project().id(),
                    List.of())) {
                ZentaoStory existing = repository.findStoryByRemote(
                        ownerId,
                        workspaceId,
                        projectBugs.project().id(),
                        remote.id()).orElse(null);
                String productName = remote.productId().isBlank()
                        ? ""
                        : productNames.getOrDefault(
                                remote.productId(),
                                remote.productId());
                repository.saveStory(new ZentaoStory(
                        existing == null ? null : existing.id(),
                        ownerId,
                        workspaceId,
                        remote.id(),
                        projectBugs.project().id(),
                        projectBugs.project().name(),
                        remote.productId(),
                        productName,
                        remote.title(),
                        remote.status(),
                        remote.stage(),
                        remote.priority(),
                        remote.category(),
                        remote.type(),
                        remote.estimate(),
                        remote.openedBy(),
                        remote.openedDate(),
                        remote.assignedTo(),
                        remote.changedDate(),
                        now,
                        existing == null ? now : existing.createdAt(),
                        now));
                storyCount++;
            }
        }
        repository.saveConnection(new ZentaoConnection(
                connection.id(),
                connection.ownerId(),
                connection.workspaceId(),
                connection.baseUrl(),
                connection.username(),
                connection.projectIds(),
                connection.passwordCiphertext(),
                now,
                connection.createdAt(),
                now));
        return new ZentaoSyncResult(
                selectedProjects.size(),
                bugCount,
                storyCount,
                buildCount,
                now);
    }

    public ZentaoBugView confirm(
            long ownerId,
            String workspaceId,
            long bugId) {
        ZentaoBug bug = repository.findBug(ownerId, workspaceId, bugId)
                .orElseThrow(() -> new DomainException(
                        "Bug 不存在或无权访问"));
        if (bug.localDeleted()) {
            throw new DomainException("Bug 已从 8小时工作台移除");
        }
        if (bug.confirmed()) {
            return ZentaoBugView.from(bug);
        }
        if (!"active".equalsIgnoreCase(bug.status())) {
            throw new DomainException("只有激活状态的 Bug 可以确认");
        }
        ZentaoConnection connection = requireConnection(
                ownerId,
                workspaceId);
        String token = gateway.authenticate(
                connection.baseUrl(),
                connection.username(),
                credentialCipher.decrypt(connection.passwordCiphertext()));
        String assignedTo = bug.assignedTo().isBlank()
                ? connection.username()
                : bug.assignedTo();
        gateway.confirmBug(
                connection.baseUrl(),
                token,
                bug.remoteId(),
                assignedTo,
                "由 8小时工作台确认。");

        Instant now = clock.instant();
        ZentaoBug updated = repository.saveBug(new ZentaoBug(
                bug.id(),
                bug.ownerId(),
                bug.workspaceId(),
                bug.remoteId(),
                bug.projectId(),
                bug.projectName(),
                bug.productId(),
                bug.productName(),
                bug.title(),
                bug.severity(),
                bug.priority(),
                bug.status(),
                true,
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
                bug.lastSyncedAt(),
                bug.createdAt(),
                now));
        return ZentaoBugView.from(updated);
    }

    public ZentaoBugView markFixing(
            long ownerId,
            String workspaceId,
            long bugId) {
        ZentaoBug bug = requireBug(ownerId, workspaceId, bugId);
        if (ZentaoBugPlatformStatus.isTerminal(bug.platformStatus())) {
            throw new DomainException("已完成的 Bug 不能重新进入修复中");
        }
        if (ZentaoBugPlatformStatus.FIXING.value()
                .equals(bug.platformStatus())) {
            return ZentaoBugView.from(bug);
        }
        Instant now = clock.instant();
        ZentaoBug updated = repository.saveBug(updateWorkflow(
                bug,
                ZentaoBugPlatformStatus.FIXING.value(),
                bug.verificationStatus(),
                bug.verificationVerdict(),
                bug.verificationCompletedAt(),
                bug.status(),
                bug.active(),
                bug.resolution(),
                bug.solutionText(),
                bug.reasonText(),
                bug.solutionCommentAt(),
                bug.verificationCommentAt(),
                bug.resolutionAt(),
                now));
        return ZentaoBugView.from(updated);
    }

    public ZentaoBugView completeFix(
            long ownerId,
            String workspaceId,
            long bugId,
            String rawSolution,
            String rawReason) {
        ZentaoBug bug = requireBug(ownerId, workspaceId, bugId);
        if (ZentaoBugPlatformStatus.isTerminal(bug.platformStatus())) {
            throw new DomainException("已完成的 Bug 不能重复标记为修复完成");
        }
        String solution = required(
                rawSolution,
                "请填写解决方案",
                4000);
        String reason = required(
                rawReason,
                "请填写定位原因",
                4000);
        Instant now = clock.instant();
        ZentaoBug updated = repository.saveBug(updateWorkflow(
                bug,
                ZentaoBugPlatformStatus.FIX_COMPLETED.value(),
                "none",
                "unknown",
                null,
                bug.status(),
                bug.active(),
                "fixed",
                solution,
                reason,
                null,
                null,
                null,
                now));
        return ZentaoBugView.from(updated);
    }

    public ZentaoBugView publishSolutionComment(
            long ownerId,
            String workspaceId,
            long bugId) {
        ZentaoBug bug = requireBug(ownerId, workspaceId, bugId);
        if (ZentaoBugPlatformStatus.isTerminal(bug.platformStatus())) {
            return ZentaoBugView.from(bug);
        }
        if (bug.solutionCommentAt() != null) {
            return ZentaoBugView.from(bug);
        }
        String solution = required(
                bug.solutionText(),
                "请先填写解决方案",
                4000);
        String reason = required(
                bug.reasonText(),
                "请先填写定位原因",
                4000);
        ZentaoConnection connection = requireConnection(
                ownerId,
                workspaceId);
        String token = gateway.authenticate(
                connection.baseUrl(),
                connection.username(),
                credentialCipher.decrypt(connection.passwordCiphertext()));
        String comment = "【修复完成】\n"
                + "解决方案：\n" + solution + "\n\n"
                + "定位原因：\n" + reason + "\n\n"
                + "由 8小时工作台回写，尚未验证，不修改禅道解决状态。";
        String marker = "[WorkCove-Solution:"
                + bug.remoteId()
                + ":"
                + Integer.toUnsignedString(comment.hashCode(), 16)
                + "]";
        gateway.commentBug(
                connection.baseUrl(),
                token,
                bug.remoteId(),
                comment + "\n\n" + marker,
                marker);
        Instant now = clock.instant();
        ZentaoBug updated = repository.saveBug(updateWorkflow(
                bug,
                ZentaoBugPlatformStatus.PENDING_VERIFICATION.value(),
                "none",
                "unknown",
                null,
                bug.status(),
                bug.active(),
                "fixed",
                solution,
                reason,
                now,
                null,
                null,
                now));
        return ZentaoBugView.from(updated);
    }

    public ZentaoBugView recordVerification(
            long ownerId,
            String workspaceId,
            long bugId,
            String rawStatus) {
        ZentaoBug bug = requireBug(ownerId, workspaceId, bugId);
        if (ZentaoBugPlatformStatus.isTerminal(bug.platformStatus())) {
            return ZentaoBugView.from(bug);
        }
        if (!ZentaoBugPlatformStatus.PENDING_VERIFICATION.value()
                .equals(bug.platformStatus())
                && !ZentaoBugPlatformStatus.VERIFICATION_BLOCKED.value()
                .equals(bug.platformStatus())) {
            throw new DomainException(
                    "请先上传解决方案和定位原因，再记录验证结果");
        }
        String verificationStatus = required(
                rawStatus,
                "缺少验证状态",
                16).toLowerCase(Locale.ROOT);
        if (!VERIFICATION_STATUSES.contains(verificationStatus)) {
            throw new DomainException("不支持的验证状态");
        }
        String platformStatus;
        String verdict;
        if ("failed".equals(verificationStatus)) {
            platformStatus = ZentaoBugPlatformStatus
                    .VERIFICATION_FAILED.value();
            verdict = "bug";
        } else if ("blocked".equals(verificationStatus)) {
            platformStatus = ZentaoBugPlatformStatus
                    .VERIFICATION_BLOCKED.value();
            verdict = "unknown";
        } else {
            platformStatus = ZentaoBugPlatformStatus
                    .PENDING_VERIFICATION.value();
            verdict = "bug";
        }
        Instant now = clock.instant();
        ZentaoBug updated = repository.saveBug(updateWorkflow(
                bug,
                platformStatus,
                verificationStatus,
                verdict,
                now,
                bug.status(),
                bug.active(),
                bug.resolution(),
                bug.solutionText(),
                bug.reasonText(),
                bug.solutionCommentAt(),
                bug.verificationCommentAt(),
                bug.resolutionAt(),
                now));
        return ZentaoBugView.from(updated);
    }

    public ZentaoBugView markNotBug(
            long ownerId,
            String workspaceId,
            long bugId,
            String rawResolution,
            String rawReason) {
        ZentaoBug bug = requireBug(ownerId, workspaceId, bugId);
        if (ZentaoBugPlatformStatus.isTerminal(bug.platformStatus())) {
            return ZentaoBugView.from(bug);
        }
        String resolution = required(
                rawResolution,
                "请选择非 Bug 原因",
                32).toLowerCase(Locale.ROOT);
        if (!NOT_BUG_RESOLUTIONS.contains(resolution)) {
            throw new DomainException("不支持的非 Bug 原因");
        }
        String reason = required(
                rawReason,
                "请填写非 Bug 判断依据",
                4000);
        ZentaoConnection connection = requireConnection(
                ownerId,
                workspaceId);
        String token = gateway.authenticate(
                connection.baseUrl(),
                connection.username(),
                credentialCipher.decrypt(connection.passwordCiphertext()));
        String verdict = "【验证结论：非 Bug】\n"
                + "禅道解决原因：" + resolution + "\n"
                + "判断依据：\n" + reason + "\n\n"
                + "由 8小时工作台回写。";
        String marker = "[WorkCove-Not-Bug:"
                + bug.remoteId()
                + ":"
                + Integer.toUnsignedString(verdict.hashCode(), 16)
                + "]";
        gateway.commentBug(
                connection.baseUrl(),
                token,
                bug.remoteId(),
                verdict + "\n\n" + marker,
                marker);
        Instant noteAt = clock.instant();
        repository.saveBug(updateWorkflow(
                bug,
                ZentaoBugPlatformStatus.PENDING_VERIFICATION.value(),
                "passed",
                "not_bug",
                noteAt,
                bug.status(),
                bug.active(),
                resolution,
                null,
                reason,
                bug.solutionCommentAt(),
                noteAt,
                null,
                noteAt));
        gateway.resolveBug(
                connection.baseUrl(),
                token,
                bug.remoteId(),
                resolutionAssignee(bug, connection),
                resolution,
                "验证结论为非 Bug，禅道状态由 8小时工作台回写。");
        Instant now = clock.instant();
        ZentaoBug workflow = updateWorkflow(
                bug,
                ZentaoBugPlatformStatus.NOT_BUG_RESOLVED.value(),
                "passed",
                "not_bug",
                noteAt,
                "resolved",
                false,
                resolution,
                null,
                reason,
                bug.solutionCommentAt(),
                noteAt,
                now,
                now);
        ZentaoBug updated = repository.saveBug(withResolvedAssignment(
                workflow,
                resolutionAssignee(bug, connection),
                connection.username(),
                now));
        return ZentaoBugView.from(updated);
    }

    public ZentaoBugView markManualRequired(
            long ownerId,
            String workspaceId,
            long bugId,
            String rawReason) {
        ZentaoBug bug = requireBug(ownerId, workspaceId, bugId);
        if (ZentaoBugPlatformStatus.isTerminal(bug.platformStatus())) {
            return ZentaoBugView.from(bug);
        }
        String reason = rawReason == null || rawReason.isBlank()
                ? bug.reasonText()
                : rawReason.trim();
        Instant now = clock.instant();
        ZentaoBug updated = repository.saveBug(updateWorkflow(
                bug,
                ZentaoBugPlatformStatus.MANUAL_REQUIRED.value(),
                bug.verificationStatus(),
                "need_human",
                bug.verificationCompletedAt(),
                bug.status(),
                bug.active(),
                bug.resolution(),
                bug.solutionText(),
                reason,
                bug.solutionCommentAt(),
                bug.verificationCommentAt(),
                bug.resolutionAt(),
                now));
        return ZentaoBugView.from(updated);
    }

    public ZentaoTestCommentResult commentTestResult(
            long ownerId,
            String workspaceId,
            long bugId,
            String rawRunId,
            String rawEnvironment,
            String rawProof) {
        return commentTestResult(
                ownerId,
                workspaceId,
                bugId,
                rawRunId,
                rawEnvironment,
                rawProof,
                List.of());
    }

    public ZentaoTestCommentResult commentTestResult(
            long ownerId,
            String workspaceId,
            long bugId,
            String rawRunId,
            String rawEnvironment,
            String rawProof,
            List<ZentaoTestAttachment> screenshots) {
        ZentaoBug bug = repository.findBug(ownerId, workspaceId, bugId)
                .orElseThrow(() -> new DomainException(
                        "Bug 不存在或无权访问"));
        if (bug.localDeleted()) {
            throw new DomainException("Bug 已从 8小时工作台移除");
        }
        boolean verifiedComplete =
                ZentaoBugPlatformStatus.VERIFIED_COMPLETED.value()
                        .equals(bug.platformStatus())
                        || ZentaoBugPlatformStatus.VERIFIED_RESOLVED.value()
                        .equals(bug.platformStatus());
        if (ZentaoBugPlatformStatus.isTerminal(bug.platformStatus())
                && !verifiedComplete) {
            return new ZentaoTestCommentResult(
                    true,
                    false,
                    ZentaoBugView.from(bug));
        }
        if (!ZentaoBugPlatformStatus.PENDING_VERIFICATION.value()
                        .equals(bug.platformStatus())
                && !verifiedComplete) {
            throw new DomainException(
                    "请先上传解决方案和定位原因，再进行验证回写");
        }
        String runId = required(
                rawRunId,
                "缺少 Codex 测试批次",
                128);
        if (!runId.matches("[a-zA-Z0-9._:-]+")) {
            throw new DomainException("Codex 测试批次无效");
        }
        String environment = required(
                rawEnvironment,
                "请填写测试环境",
                2000);
        String proof = required(
                rawProof,
                "请填写测试说明",
                8000);
        List<ZentaoTestAttachment> attachments = screenshots == null
                ? List.of()
                : List.copyOf(screenshots);
        if (attachments.isEmpty()) {
            throw new DomainException(
                    "验证通过必须上传至少一张测试截图");
        }
        if (attachments.size() > MAX_TEST_ATTACHMENTS) {
            throw new DomainException(
                    "一次最多上传 " + MAX_TEST_ATTACHMENTS + " 张测试截图");
        }
        for (ZentaoTestAttachment attachment : attachments) {
            if (attachment.content() == null
                    || attachment.content().length == 0) {
                throw new DomainException("测试截图内容为空");
            }
            if (attachment.content().length > MAX_TEST_ATTACHMENT_BYTES) {
                throw new DomainException("单张测试截图不能超过 10MB");
            }
        }
        String marker = "[WorkCove-Codex-Test:" + runId + "]";
        String screenshotsMarker =
                "[WorkCove-Codex-Test-Images:" + runId + "]";
        String testedAt = DateTimeFormatter
                .ofPattern("yyyy-MM-dd HH:mm:ss")
                .withZone(ZoneId.systemDefault())
                .format(clock.instant());
        ZentaoConnection connection = requireConnection(
                ownerId,
                workspaceId);
        String token = gateway.authenticate(
                connection.baseUrl(),
                connection.username(),
                credentialCipher.decrypt(connection.passwordCiphertext()));
        boolean alreadyExists = gateway.hasBugComment(
                connection.baseUrl(),
                token,
                bug.remoteId(),
                marker);
        boolean screenshotsAlreadyExist = gateway.hasBugComment(
                connection.baseUrl(),
                token,
                bug.remoteId(),
                screenshotsMarker);
        List<ZentaoGateway.UploadedBugFile> uploaded =
                screenshotsAlreadyExist
                        ? List.of()
                        : gateway.uploadBugFiles(
                                connection.baseUrl(),
                                token,
                                bug.remoteId(),
                                attachments.stream()
                                        .map(attachment ->
                                                new ZentaoGateway.UploadFile(
                                                        attachment.filename(),
                                                        attachment.contentType(),
                                                        attachment.content()))
                                        .toList());
        List<String> screenshotImageParts = new ArrayList<>();
        for (ZentaoGateway.UploadedBugFile file : uploaded) {
            if (file.url().isBlank()) continue;
            screenshotImageParts.add(
                    "<p><img src=\""
                            + escapeHtml(file.url())
                            + "\" alt=\"验证截图 "
                            + (screenshotImageParts.size() + 1)
                            + "\"></p>");
        }
        String screenshotImages = String.join(
                "\n",
                screenshotImageParts);
        String screenshotText = screenshotImages.isBlank()
                ? uploaded.isEmpty()
                    ? "验证截图：已存在"
                    : "验证截图：已上传 " + uploaded.size() + " 张"
                : "验证截图：\n" + screenshotImages;
        String safeEnvironment = sanitizeTestEnvironment(environment);
        String safeProof = sanitizeTestProof(proof);
        String comment = "【Codex 自动化测试结果】\n"
                + "Bug：#" + bug.remoteId() + " " + bug.title() + "\n"
                + "测试结论：通过\n"
                + "测试环境：" + safeEnvironment + "\n"
                + "测试时间：" + testedAt + "\n"
                + "测试说明：\n" + safeProof + "\n"
                + screenshotText + "\n"
                + "\n"
                + marker + "\n"
                + screenshotsMarker;
        if (!alreadyExists) {
            gateway.commentBug(
                    connection.baseUrl(),
                    token,
                    bug.remoteId(),
                    comment,
                    marker);
        } else if (!screenshotsAlreadyExist) {
            String screenshotComment =
                    "【Codex 自动化测试补充截图】\n"
                    + "Bug：#" + bug.remoteId() + " " + bug.title() + "\n"
                    + "测试时间：" + testedAt + "\n"
                    + screenshotText + "\n\n"
                    + screenshotsMarker;
            gateway.commentBug(
                    connection.baseUrl(),
                    token,
                    bug.remoteId(),
                    screenshotComment,
                    screenshotsMarker);
        }
        Instant verifiedAt = clock.instant();
        Instant verificationCompletedAt =
                verifiedComplete && bug.verificationCompletedAt() != null
                        ? bug.verificationCompletedAt()
                        : verifiedAt;
        ZentaoBug verified = repository.saveBug(updateWorkflow(
                bug,
                verifiedComplete
                        ? bug.platformStatus()
                        : ZentaoBugPlatformStatus
                                .PENDING_VERIFICATION.value(),
                "passed",
                "bug",
                verificationCompletedAt,
                bug.status(),
                bug.active(),
                verifiedComplete ? bug.resolution() : "fixed",
                bug.solutionText(),
                bug.reasonText(),
                bug.solutionCommentAt(),
                verifiedAt,
                verifiedComplete ? bug.resolutionAt() : null,
                verifiedAt));
        ZentaoBugView verifiedView = ZentaoBugView.from(verified);
        if (!verifiedComplete) {
            verifiedView = markVerifiedResolved(
                    ownerId,
                    workspaceId,
                    bugId);
        }
        return new ZentaoTestCommentResult(
                alreadyExists,
                !uploaded.isEmpty(),
                verifiedView);
    }

    public ZentaoBugView markVerifiedResolved(
            long ownerId,
            String workspaceId,
            long bugId) {
        ZentaoBug bug = requireBug(ownerId, workspaceId, bugId);
        if (ZentaoBugPlatformStatus.isTerminal(bug.platformStatus())) {
            return ZentaoBugView.from(bug);
        }
        if (!ZentaoBugPlatformStatus.PENDING_VERIFICATION.value()
                .equals(bug.platformStatus())
                || !"passed".equals(bug.verificationStatus())
                || bug.verificationCommentAt() == null) {
            throw new DomainException(
                    "只有验证通过且测试截图和说明已上传的 Bug 才能标记为已完成");
        }
        Instant now = clock.instant();
        ZentaoBug resolved = repository.saveBug(updateWorkflow(
                bug,
                ZentaoBugPlatformStatus.VERIFIED_COMPLETED.value(),
                "passed",
                "bug",
                bug.verificationCompletedAt(),
                bug.status(),
                bug.active(),
                "fixed",
                bug.solutionText(),
                bug.reasonText(),
                bug.solutionCommentAt(),
                bug.verificationCommentAt(),
                bug.resolutionAt(),
                now));
        return ZentaoBugView.from(resolved);
    }

    public ZentaoBugView resolve(
            long ownerId,
            String workspaceId,
            long bugId,
            ZentaoResolveCommand command) {
        ZentaoBug bug = repository.findBug(ownerId, workspaceId, bugId)
                .orElseThrow(() -> new DomainException("Bug 不存在或无权访问"));
        ZentaoConnection connection = requireConnection(
                ownerId,
                workspaceId);
        String resolution = command.resolution() == null
                ? "fixed"
                : command.resolution().trim().toLowerCase(Locale.ROOT);
        if (!RESOLUTIONS.contains(resolution)) {
            throw new DomainException("不支持的解决方案");
        }
        String solution = required(
                command.solution(),
                "请填写解决方案",
                4000);
        String reason = required(command.reason(), "请填写原因", 4000);
        String comment = "解决方案：\n" + solution
                + "\n\n原因：\n" + reason
                + "\n\n由 8小时工作台回写。";
        if ("fixed".equals(resolution)
                && (!"passed".equals(bug.verificationStatus())
                || bug.verificationCommentAt() == null)) {
            throw new DomainException(
                    "修复类 Bug 必须先完成验证并上传图文备注，不能提前标记为已解决");
        }
        if ("fixed".equals(resolution)
                && !isLinkedToBuild(ownerId, workspaceId, bug)) {
            throw new DomainException(
                    "请先关联构建，再更新禅道为已解决并指派创建者");
        }

        String token = gateway.authenticate(
                connection.baseUrl(),
                connection.username(),
                credentialCipher.decrypt(connection.passwordCiphertext()));
        gateway.resolveBug(
                connection.baseUrl(),
                token,
                bug.remoteId(),
                resolutionAssignee(bug, connection),
                resolution,
                comment);

        Instant now = clock.instant();
        ZentaoBug workflow = updateWorkflow(
                bug,
                "fixed".equals(resolution)
                        ? ZentaoBugPlatformStatus.VERIFIED_RESOLVED.value()
                        : ZentaoBugPlatformStatus.NOT_BUG_RESOLVED.value(),
                bug.verificationStatus(),
                "fixed".equals(resolution) ? "bug" : "not_bug",
                bug.verificationCompletedAt(),
                "resolved",
                false,
                resolution,
                solution,
                reason,
                bug.solutionCommentAt(),
                bug.verificationCommentAt(),
                now,
                now);
        ZentaoBug updated = repository.saveBug(withResolvedAssignment(
                workflow,
                resolutionAssignee(bug, connection),
                connection.username(),
                now));
        return ZentaoBugView.from(updated);
    }

    public ZentaoBugView resolveLocally(
            long ownerId,
            String workspaceId,
            long bugId,
            String rawSolution,
            String rawReason) {
        return completeFix(
                ownerId,
                workspaceId,
                bugId,
                rawSolution,
                rawReason);
    }

    public ZentaoMediaView media(
            long ownerId,
            String workspaceId,
            long bugId,
            String source) {
        ZentaoBug bug = repository.findBug(ownerId, workspaceId, bugId)
                .orElseThrow(() -> new DomainException(
                        "Bug 不存在或无权访问"));
        if (bug.localDeleted()) {
            throw new DomainException("Bug 已从 8小时工作台移除");
        }
        ZentaoConnection connection = requireConnection(
                ownerId,
                workspaceId);
        String token = gateway.authenticate(
                connection.baseUrl(),
                connection.username(),
                credentialCipher.decrypt(connection.passwordCiphertext()));
        ZentaoGateway.MediaFile media = gateway.fetchMedia(
                connection.baseUrl(),
                token,
                bug.remoteId(),
                source);
        return new ZentaoMediaView(
                media.content(),
                media.contentType());
    }

    public void deleteBug(
            long ownerId,
            String workspaceId,
            long bugId) {
        repository.findBug(ownerId, workspaceId, bugId)
                .orElseThrow(() -> new DomainException("Bug 不存在或无权访问"));
        repository.deleteBugLocally(ownerId, workspaceId, bugId);
    }

    private ZentaoBuild requireBuild(
            long ownerId,
            String workspaceId,
            long buildId) {
        return repository.findBuilds(ownerId, workspaceId)
                .stream()
                .filter(build -> build.id() != null
                        && build.id() == buildId)
                .findFirst()
                .orElseThrow(() -> new DomainException(
                        "构建不存在或无权访问"));
    }

    private ZentaoBug requireBug(
            long ownerId,
            String workspaceId,
            long bugId) {
        ZentaoBug bug = repository.findBug(ownerId, workspaceId, bugId)
                .orElseThrow(() -> new DomainException(
                        "Bug 不存在或无权访问"));
        if (bug.localDeleted()) {
            throw new DomainException("Bug 已从 8小时工作台移除");
        }
        return bug;
    }

    private static ZentaoBug updateWorkflow(
            ZentaoBug bug,
            String platformStatus,
            String verificationStatus,
            String verificationVerdict,
            Instant verificationCompletedAt,
            String remoteStatus,
            boolean active,
            String resolution,
            String solutionText,
            String reasonText,
            Instant solutionCommentAt,
            Instant verificationCommentAt,
            Instant resolutionAt,
            Instant updatedAt) {
        return new ZentaoBug(
                bug.id(),
                bug.ownerId(),
                bug.workspaceId(),
                bug.remoteId(),
                bug.projectId(),
                bug.projectName(),
                bug.productId(),
                bug.productName(),
                bug.title(),
                bug.severity(),
                bug.priority(),
                remoteStatus,
                bug.confirmed(),
                bug.steps(),
                bug.openedBy(),
                bug.openedDate(),
                bug.assignedTo(),
                bug.resolvedBy(),
                active,
                bug.localDeleted(),
                platformStatus,
                verificationStatus,
                verificationVerdict,
                verificationCompletedAt,
                resolution,
                solutionText,
                reasonText,
                solutionCommentAt,
                verificationCommentAt,
                resolutionAt,
                bug.lastSyncedAt(),
                bug.createdAt(),
                updatedAt);
    }

    private static List<String> addBuildBugId(
            List<String> bugIds,
            String remoteBugId) {
        LinkedHashSet<String> merged = new LinkedHashSet<>(bugIds);
        merged.add(remoteBugId);
        return List.copyOf(merged);
    }

    private static List<String> removeBuildBugId(
            List<String> bugIds,
            String remoteBugId) {
        return bugIds.stream()
                .filter(item -> !remoteBugId.equals(item))
                .toList();
    }

    private ZentaoBuild withBuildBugIds(
            ZentaoBuild build,
            List<String> bugIds) {
        return new ZentaoBuild(
                build.id(),
                build.ownerId(),
                build.workspaceId(),
                build.remoteId(),
                build.projectId(),
                build.projectName(),
                build.productId(),
                build.productName(),
                build.executionId(),
                build.name(),
                build.status(),
                build.builder(),
                build.buildDate(),
                build.description(),
                build.scmRevision(),
                bugIds,
                build.lastSyncedAt(),
                build.createdAt(),
                clock.instant());
    }

    private static ZentaoBug withResolvedAssignment(
            ZentaoBug bug,
            String assignedTo,
            String resolvedBy,
            Instant updatedAt) {
        return new ZentaoBug(
                bug.id(),
                bug.ownerId(),
                bug.workspaceId(),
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
                assignedTo,
                resolvedBy,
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
                bug.lastSyncedAt(),
                bug.createdAt(),
                updatedAt);
    }

    private ZentaoConnection requireConnection(long ownerId, String workspaceId) {
        return repository.findConnection(ownerId, workspaceId)
                .orElseThrow(() -> new DomainException("请先配置禅道连接"));
    }

    private static String resolutionAssignee(
            ZentaoBug bug,
            ZentaoConnection connection) {
        String creator = bug.openedBy() == null
                ? ""
                : bug.openedBy().trim();
        return creator.isEmpty()
                ? connection.username()
                : creator;
    }

    private static boolean matchesUser(String username, String candidate) {
        return candidate != null
                && !candidate.isBlank()
                && username.equalsIgnoreCase(candidate.trim());
    }

    private ZentaoBug resolveBugForBuild(
            ZentaoBug bug,
            ZentaoBuild build,
            ZentaoConnection connection,
            String token) {
        String assignedTo = resolutionAssignee(bug, connection);
        gateway.resolveBug(
                connection.baseUrl(),
                token,
                bug.remoteId(),
                assignedTo,
                "fixed",
                "已关联构建「" + build.name()
                        + "」，禅道状态更新为已解决并指派创建者验证。"
                        + "由 8小时工作台回写。");
        Instant resolvedAt = clock.instant();
        ZentaoBug resolved = updateWorkflow(
                bug,
                ZentaoBugPlatformStatus.VERIFIED_RESOLVED.value(),
                "passed",
                "bug",
                bug.verificationCompletedAt(),
                "resolved",
                false,
                "fixed",
                bug.solutionText(),
                bug.reasonText(),
                bug.solutionCommentAt(),
                bug.verificationCommentAt(),
                resolvedAt,
                resolvedAt);
        return repository.saveBug(withResolvedAssignment(
                resolved,
                assignedTo,
                connection.username(),
                resolvedAt));
    }

    private boolean isLinkedToBuild(
            long ownerId,
            String workspaceId,
            ZentaoBug bug) {
        return repository.findBuilds(ownerId, workspaceId).stream()
                .anyMatch(build -> build.projectId().equals(bug.projectId())
                        && build.bugIds().contains(bug.remoteId()));
    }

    private String authenticate(ZentaoConnection connection) {
        return gateway.authenticate(
                connection.baseUrl(),
                connection.username(),
                credentialCipher.decrypt(connection.passwordCiphertext()));
    }

    private void ensureBuildSelection(
            ZentaoConnection connection,
            String token,
            String projectId,
            String executionId,
            String productId,
            String systemId) {
        ZentaoGateway.RemoteExecution selectedExecution =
                gateway.listProjectExecutions(
                        connection.baseUrl(),
                        token,
                        projectId)
                .stream()
                .filter(item -> executionId.equals(item.id()))
                .findFirst()
                .orElse(null);
        if (selectedExecution == null) {
            throw new DomainException("所属迭代不存在或无权访问");
        }
        if (!selectedExecution.productId().isBlank()
                && !productId.equals(selectedExecution.productId())) {
            throw new DomainException("所属产品与迭代不匹配");
        }
        boolean productFound = gateway.getProduct(
                        connection.baseUrl(),
                        token,
                        productId)
                .id()
                .equals(productId);
        if (!productFound) {
            throw new DomainException("所属产品不存在或无权访问");
        }
        boolean systemFound = gateway.listProductSystems(
                        connection.baseUrl(),
                        token,
                        productId)
                .stream()
                .anyMatch(item -> systemId.equals(item.id()));
        if (!systemFound) {
            throw new DomainException("所属应用不存在或与产品不匹配");
        }
    }

    private String normalizeBaseUrl(String rawBaseUrl) {
        return ZentaoBaseUrl.normalize(rawBaseUrl);
    }

    private String resolvePassword(
            ZentaoConnection existing,
            String baseUrl,
            String username,
            String suppliedPassword) {
        String password = suppliedPassword;
        if ((password == null || password.isBlank())
                && existing != null
                && baseUrl.equals(existing.baseUrl())
                && username.equalsIgnoreCase(existing.username())) {
            password = credentialCipher.decrypt(
                    existing.passwordCiphertext());
        }
        if (password == null || password.isBlank()) {
            throw new DomainException("请输入禅道密码");
        }
        if (password.length() > 1024) {
            throw new DomainException("禅道密码过长");
        }
        return password;
    }

    private void ensureProjectsExist(
            String baseUrl,
            String token,
            List<String> projectIds) {
        Set<String> available = gateway.listProjects(baseUrl, token).stream()
                .filter(this::isActiveProject)
                .map(ZentaoGateway.Project::id)
                .collect(java.util.stream.Collectors.toSet());
        if (!available.containsAll(projectIds)) {
            throw new DomainException("所选禅道项目不存在、已关闭或无权访问");
        }
    }

    private boolean isActiveProject(ZentaoGateway.Project project) {
        return project != null
                && !"closed".equalsIgnoreCase(project.status());
    }

    private List<String> normalizedProjectIds(List<String> values) {
        if (values == null || values.isEmpty()) return List.of();
        List<String> projectIds = values.stream()
                .filter(Objects::nonNull)
                .map(String::trim)
                .filter(value -> !value.isEmpty())
                .distinct()
                .map(value -> {
                    if (!value.matches("[a-zA-Z0-9_-]{1,64}")) {
                        throw new DomainException("禅道项目 ID 无效");
                    }
                    return value;
                })
                .toList();
        if (projectIds.size() > 50) {
            throw new DomainException("一次最多选择 50 个禅道项目");
        }
        return projectIds;
    }

    private List<String> normalizedTestTypes(List<String> values) {
        if (values == null || values.isEmpty()) return List.of();
        return values.stream()
                .filter(Objects::nonNull)
                .map(value -> value.trim().toLowerCase(Locale.ROOT))
                .filter(value -> !value.isEmpty())
                .peek(value -> {
                    if (!TEST_TASK_TYPES.contains(value)) {
                        throw new DomainException("不支持测试类型");
                    }
                })
                .distinct()
                .toList();
    }

    private String normalizedMembers(List<String> values) {
        if (values == null || values.isEmpty()) return "";
        return values.stream()
                .filter(Objects::nonNull)
                .map(String::trim)
                .filter(value -> !value.isEmpty())
                .map(value -> {
                    if (!value.matches("[a-zA-Z0-9_.@-]{1,128}")) {
                        throw new DomainException("参与人账号无效");
                    }
                    return value;
                })
                .distinct()
                .collect(java.util.stream.Collectors.joining(","));
    }

    private String requiredDate(String value, String message) {
        String normalized = required(value, message, 10);
        try {
            LocalDate.parse(normalized);
        } catch (DateTimeParseException exception) {
            throw new DomainException("日期格式应为 YYYY-MM-DD");
        }
        return normalized;
    }

    private String requiredId(String value, String message) {
        String normalized = required(value, message, 64);
        if (!normalized.matches("[a-zA-Z0-9_-]{1,64}")) {
            throw new DomainException(message);
        }
        return normalized;
    }

    private String optionalId(String value, String message) {
        String normalized = optional(value, 64);
        if (normalized.isEmpty()) return "";
        if (!normalized.matches("[a-zA-Z0-9_-]{1,64}")) {
            throw new DomainException(message);
        }
        return normalized;
    }

    private String optional(String value, int maxLength) {
        String normalized = value == null ? "" : value.trim();
        if (normalized.length() > maxLength) {
            throw new DomainException("输入内容过长");
        }
        return normalized;
    }

    private String required(String value, String message, int maxLength) {
        String normalized = value == null ? "" : value.trim();
        if (normalized.isEmpty()) throw new DomainException(message);
        if (normalized.length() > maxLength) {
            throw new DomainException("输入内容过长");
        }
        return normalized;
    }

    private static String escapeHtml(String value) {
        return value
                .replace("&", "&amp;")
                .replace("\"", "&quot;")
                .replace("<", "&lt;")
                .replace(">", "&gt;");
    }

    private static String sanitizeTestEnvironment(String value) {
        String normalized = value == null ? "" : value.trim();
        for (String segment : normalized.split("[;；\\n]")) {
            if (!segment.contains("环境")) continue;
            String name = segment.split("[，,；;]")[0].trim();
            name = name.replaceAll(
                    "(?i)(?:访问地址|系统版本|macOS|Chromium|Chrome|WorkCove|"
                            + "Playwright|本地分支|分支|提交).*$",
                    "").trim();
            if (!name.isEmpty()) return truncate(name, 160);
        }
        return "测试环境";
    }

    private static String sanitizeTestProof(String value) {
        String normalized = value == null
                ? ""
                : value.replace("\r\n", "\n")
                        .replace('\r', '\n')
                        .replaceAll("(?s)```[\\s\\S]*?```", "");
        List<String> lines = new ArrayList<>();
        for (String rawLine : normalized.split("\\n", -1)) {
            String line = rawLine.trim();
            if (line.isEmpty()) {
                if (!lines.isEmpty()
                        && !lines.get(lines.size() - 1).isEmpty()) {
                    lines.add("");
                }
                continue;
            }
            if (PRIVATE_LOCAL_DETAIL.matcher(line).find()
                    || INTERNAL_TEST_DETAIL.matcher(line).find()
                    || IMAGE_FILE_DETAIL.matcher(line).find()
                    || COMMAND_DETAIL.matcher(line).find()) {
                continue;
            }
            lines.add(line);
        }
        while (!lines.isEmpty()
                && lines.get(lines.size() - 1).isEmpty()) {
            lines.remove(lines.size() - 1);
        }
        String sanitized = String.join("\n", lines).trim();
        return truncate(
                sanitized.isEmpty()
                        ? "自动化测试验证通过。"
                        : sanitized,
                4_000);
    }

    private static String truncate(String value, int maxLength) {
        return value.length() <= maxLength
                ? value
                : value.substring(0, maxLength);
    }

    private record ProjectBugs(
            ZentaoGateway.Project project,
            List<ZentaoGateway.RemoteBug> bugs
    ) {
    }
}
